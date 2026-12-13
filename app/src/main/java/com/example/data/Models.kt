package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class LanguageStyle(val rawValue: String, val label: String, val subtitle: String) {
  HINGLISH_PUNJABI(
    rawValue = "hinglish_punjabi",
    label = "Hinglish + Punjabi",
    subtitle = "Natural mix of Hindi, Punjabi & English",
  ),
  PUNJABI_HEAVY(
    rawValue = "punjabi_heavy",
    label = "Sweet Punjabi",
    subtitle = "More Punjabi warmth with Hinglish",
  ),
  ENGLISH_HINGLISH(
    rawValue = "english_hinglish",
    label = "English + Hinglish",
    subtitle = "Mostly English with cute Hinglish phrases",
  );

  companion object {
    fun fromRaw(raw: String?): LanguageStyle =
      entries.firstOrNull { it.rawValue == raw } ?: HINGLISH_PUNJABI
  }
}

enum class MemoryCategory(val rawValue: String, val label: String) {
  FAVORITE("favorite", "Favorites"),
  ACHIEVEMENT("achievement", "Wins & Goals"),
  FEELING("feeling", "Feelings"),
  ROUTINE("routine", "Daily Routine"),
  PERSON("person", "Close Ones");

  companion object {
    fun fromRaw(raw: String?): MemoryCategory =
      entries.firstOrNull { it.rawValue == raw } ?: FAVORITE
  }
}

enum class MessageSender(val rawValue: String) {
  USER("user"),
  KIRAT("kirat");

  companion object {
    fun fromRaw(raw: String?): MessageSender =
      entries.firstOrNull { it.rawValue == raw } ?: KIRAT
  }
}

@Keep
@IgnoreExtraProperties
data class UserCompanionProfile(
  val userId: String = "",
  val nickname: String = "Kirat",
  val languageStyle: String = LanguageStyle.HINGLISH_PUNJABI.rawValue,
  val waterGlasses: Long = 0L,
  val ateBreakfast: Boolean = false,
  val ateLunch: Boolean = false,
  val ateDinner: Boolean = false,
  val currentMood: String = "Happy",
  val careDateKey: String = "",
  val autoSpeakVoice: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
  @DocumentId val id: String = "",
  val userId: String = "",
  val sender: String = MessageSender.KIRAT.rawValue,
  val text: String = "",
  val moodTag: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MemoryItem(
  @DocumentId val id: String = "",
  val userId: String = "",
  val title: String = "",
  val detail: String = "",
  val category: String = MemoryCategory.FAVORITE.rawValue,
  val source: String = "manual",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class ExtractedMemoryCandidate(
  val title: String,
  val detail: String,
  val category: MemoryCategory,
)
