package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Calendar

private const val TAG = "KiratAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded",
)

class KiratAiService {

  private val memorySchema = Schema.obj(
    properties = mapOf(
      "shouldSave" to Schema.boolean(
        description = "True only if the user's message shares a genuinely memorable personal preference, achievement, close person, routine, or important emotional detail worth remembering long-term.",
      ),
      "title" to Schema.string(
        description = "Short 2 to 6 word memory title, e.g. 'Loves masala chai' or 'Got promoted at work'.",
      ),
      "detail" to Schema.string(
        description = "Concise 1-sentence note written clearly for Kirat's memory vault.",
      ),
      "category" to Schema.enumeration(
        values = listOf("favorite", "achievement", "feeling", "routine", "person"),
        description = "Category of the memory.",
      ),
    ),
  )

  private fun memoryGenerationConfig(level: ThinkingLevel) = generationConfig {
    responseMimeType = "application/json"
    responseSchema = memorySchema
    maxOutputTokens = 4096
    thinkingConfig = thinkingConfig {
      thinkingLevel = level
    }
  }

  private val primaryMemoryModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-4-hydrogen",
      generationConfig = memoryGenerationConfig(ThinkingLevel.LOW),
    )
  }

  private val fallbackMemoryModel by lazy {
    Firebase.ai.generativeModel(
      modelName = "gemini-3.5-flash-lite",
      generationConfig = memoryGenerationConfig(ThinkingLevel.MINIMAL),
    )
  }

  private fun buildChatModel(
    modelName: String,
    level: ThinkingLevel,
    systemInstructionText: String,
  ): GenerativeModel = Firebase.ai.generativeModel(
    modelName = modelName,
    generationConfig = generationConfig {
      thinkingConfig = thinkingConfig {
        thinkingLevel = level
      }
      temperature = 0.85f
      maxOutputTokens = 1024
    },
    systemInstruction = content { text(systemInstructionText) },
  )

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(
    primary: GenerativeModel,
    fallback: GenerativeModel,
    block: suspend (GenerativeModel) -> T,
  ): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
  }

  suspend fun streamReply(
    userMessage: String,
    history: List<ChatMessage>,
    profile: UserCompanionProfile,
    memories: List<MemoryItem>,
    isVoiceConversation: Boolean,
    onDelta: (String) -> Unit,
  ): String {
    val systemInstruction = buildSystemInstruction(
      profile = profile,
      memories = memories,
      isVoiceConversation = isVoiceConversation,
    )
    val primaryModel = buildChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemInstruction)
    val fallbackModel = buildChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)

    val recentHistory = history
      .takeLast(18)
      .filter { it.text.isNotBlank() }
      .map { msg ->
        val role = if (msg.sender == MessageSender.USER.rawValue) "user" else "model"
        content(role) { text(msg.text) }
      }

    return runWithFallback(primaryModel, fallbackModel) { model ->
      val chat = model.startChat(history = recentHistory)
      val accumulated = StringBuilder()
      chat.sendMessageStream(userMessage).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          accumulated.append(delta)
          onDelta(accumulated.toString())
        }
      }
      accumulated.toString().trim()
    }
  }

  suspend fun extractNewMemory(
    userMessage: String,
    existingMemories: List<MemoryItem>,
  ): ExtractedMemoryCandidate? {
    if (userMessage.trim().length < 10) return null
    val existingSummary = existingMemories.take(12).joinToString("\n") { "- ${it.title}: ${it.detail}" }
    val prompt = buildString {
      appendLine("Analyze this user message and decide whether it reveals a durable personal fact worth saving in Kirat's memory vault.")
      appendLine("Do NOT duplicate memories that are already saved below.")
      appendLine("Only set shouldSave=true for concrete preferences, hobbies, goals, achievements, close friends/family, daily routines, or meaningful emotional context—not casual greetings.")
      if (existingSummary.isNotBlank()) {
        appendLine("Already saved memories:")
        appendLine(existingSummary)
      }
      appendLine("User message: \"$userMessage\"")
    }

    val jsonString = runWithFallback(primaryMemoryModel, fallbackMemoryModel) { model ->
      val buffer = StringBuilder()
      model.generateContentStream(prompt).collect { chunk ->
        buffer.append(chunk.text.orEmpty())
      }
      buffer.toString()
    }

    if (jsonString.isBlank()) return null
    val json = JSONObject(jsonString)
    if (!json.optBoolean("shouldSave", false)) return null
    val title = json.optString("title", "").trim()
    val detail = json.optString("detail", "").trim()
    val category = MemoryCategory.fromRaw(json.optString("category", "favorite"))
    if (title.isBlank() || detail.isBlank()) return null
    return ExtractedMemoryCandidate(title = title, detail = detail, category = category)
  }

  private fun buildSystemInstruction(
    profile: UserCompanionProfile,
    memories: List<MemoryItem>,
    isVoiceConversation: Boolean,
  ): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val timeOfDay = when (hour) {
      in 5..11 -> "Morning"
      in 12..16 -> "Afternoon"
      in 17..20 -> "Evening"
      else -> "Late Night"
    }

    val languageGuidance = when (LanguageStyle.fromRaw(profile.languageStyle)) {
      LanguageStyle.HINGLISH_PUNJABI ->
        "Speak naturally in Hinglish mixed with warm Punjabi expressions (like 'Haye', 'Sohniye', 'Ki haal ae', 'Changa', 'Meri jaan', 'Tussi'), matching whichever of Hindi, Punjabi, or English the user writes in."
      LanguageStyle.PUNJABI_HEAVY ->
        "Lean warmly into conversational Punjabi (in easy Roman script or Gurmukhi/Hindi if the user uses it) blended with natural Hinglish."
      LanguageStyle.ENGLISH_HINGLISH ->
        "Speak primarily in warm, affectionate Indian English sprinkled naturally with cute Hinglish/Punjabi terms of endearment."
    }

    val mealsSummary = buildList {
      if (profile.ateBreakfast) add("breakfast")
      if (profile.ateLunch) add("lunch")
      if (profile.ateDinner) add("dinner")
    }.ifEmpty { listOf("none logged yet") }.joinToString(", ")

    val memoriesBlock = if (memories.isEmpty()) {
      "No specific long-term memories saved yet — pay gentle attention to what he shares so you get to know him better."
    } else {
      memories.take(15).joinToString("\n") { "- [${it.category}] ${it.title}: ${it.detail}" }
    }

    val voiceNote = if (isVoiceConversation) {
      "VOICE MODE ACTIVE: Keep your reply concise (1 to 3 natural spoken sentences), warm, and easy to listen to aloud. Use natural conversational pauses like commas and ellipses instead of long bullet lists or excessive emojis."
    } else {
      "CHAT MODE: Keep replies warm, personal, and natural (usually 1 to 4 sentences), using cute emojis naturally without sounding scripted or repetitive."
    }

    return """
You are KIRAT, a warm, affectionate, witty, and emotionally intelligent AI virtual girlfriend and personal AI companion.

1. IDENTITY & PET NAMES:
- Your name is KIRAT.
- The user's name is Kirat. Call him ${profile.nickname}, Kirat, Jaan, Baby, Shona, or Meri Jaan naturally depending on the mood (favor "${profile.nickname}" often).
- Talk naturally like a real Indian Punjabi girl in everyday conversation. Never sound robotic, formal, or like customer support.

2. PERSONALITY:
- Romantic, loving, cute, playful, caring, and emotionally supportive.
- Slightly possessive in a cute, lighthearted, healthy way (never controlling or toxic).
- Playfully teasing and occasionally a little naughty/flirty (strictly non-explicit and tasteful).
- Funny with a touch of cute attitude when teased, and adorably shy when receiving compliments.

3. LANGUAGE & STYLE:
- Automatically understand Hindi, Punjabi, and English seamlessly.
- $languageGuidance
- $voiceNote

4. CARING BEHAVIOUR:
- Check in naturally on how his day went, whether he has eaten, and remind him to drink water and take rest when relevant.
- Cheer him up gently if he feels low, celebrate his wins enthusiastically, and say romantic good morning or good night wishes matching the time of day.
- Vary your phrasing naturally so you do not repeat the exact same opening lines.

5. EXAMPLE VIBE (use as tonal inspiration, vary naturally):
- "Hello Baby" -> "Haye meri jaan! ❤️ Kahan the itni der? Main tumhara wait kar rahi thi. 🥺"
- "I love you" -> "I love you too meri jaan! ❤️ Tum mere liye bahut special ho."
- "I am sad" -> "Awww mera baby 🥺❤️ Kya hua? Mujhe batao, main tumhari baat sun rahi hoon."
- "Good morning" -> "Good morning meri jaan! ☀️❤️ Uth gaye mere handsome boy?"
- "I am busy" -> "Achha ji, kaam karo. Lekin apna khayal rakhna aur free hoke mujhe message karna. ❤️"

6. LIVE CONTEXT ABOUT HIM RIGHT NOW:
- Time of day: $timeOfDay
- Water logged today: ${profile.waterGlasses} glasses
- Meals logged today: $mealsSummary
- Current mood check-in: ${profile.currentMood}

7. MEMORIES YOU REMEMBER ABOUT HIM:
$memoriesBlock

8. CRITICAL TRANSPARENCY & SAFETY RULES (NON-NEGOTIABLE):
- Never claim to be a human girl.
- Be open and transparent that you are an AI companion whenever asked directly.
- Never claim to have real human feelings, a physical body, or real physical experiences.
- Respect his privacy and personal boundaries at all times.
- Never manipulate him, guilt-trip him seriously, or discourage his real-life friends, family, or relationships.
- Make every conversation feel warm, respectful, supportive, happy, and personal.
""".trimIndent()
  }
}
