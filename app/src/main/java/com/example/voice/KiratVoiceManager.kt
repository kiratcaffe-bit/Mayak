package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

enum class VoiceAccent(val locale: Locale, val label: String) {
  INDIAN_ENGLISH(Locale("en", "IN"), "Indian English"),
  HINDI_INDIA(Locale("hi", "IN"), "Hindi / Hinglish"),
}

class KiratVoiceManager(context: Context) {

  private val appContext = context.applicationContext
  private var tts: TextToSpeech? = null
  private var ttsReady = false
  private var speechRecognizer: SpeechRecognizer? = null

  private val _isSpeaking = MutableStateFlow(false)
  val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

  private val _speakingMessageId = MutableStateFlow<String?>(null)
  val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

  private val _isListening = MutableStateFlow(false)
  val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

  private val _partialTranscript = MutableStateFlow("")
  val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

  private val _voiceAccent = MutableStateFlow(VoiceAccent.INDIAN_ENGLISH)
  val voiceAccent: StateFlow<VoiceAccent> = _voiceAccent.asStateFlow()

  private val _voiceError = MutableStateFlow<String?>(null)
  val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

  init {
    tts = TextToSpeech(appContext) { status ->
      if (status == TextToSpeech.SUCCESS) {
        ttsReady = true
        applyVoiceProfile(_voiceAccent.value)
        tts?.setOnUtteranceProgressListener(
          object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
              _isSpeaking.value = true
            }

            override fun onDone(utteranceId: String?) {
              _isSpeaking.value = false
              _speakingMessageId.value = null
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
              _isSpeaking.value = false
              _speakingMessageId.value = null
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
              _isSpeaking.value = false
              _speakingMessageId.value = null
            }
          },
        )
      } else {
        Log.w(TAG, "TextToSpeech initialization failed with status $status")
      }
    }
  }

  fun setVoiceAccent(accent: VoiceAccent) {
    _voiceAccent.value = accent
    if (ttsReady) {
      applyVoiceProfile(accent)
    }
  }

  private fun applyVoiceProfile(accent: VoiceAccent) {
    val engine = tts ?: return
    val result = engine.setLanguage(accent.locale)
    if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
      engine.setLanguage(Locale.US)
    }
    // Prefer a soft feminine local voice when available on the device
    val preferredVoice = engine.voices
      ?.filter { it.locale.language == accent.locale.language }
      ?.sortedByDescending { voice ->
        val name = voice.name.lowercase()
        var score = 0
        if (voice.locale.country.equals("IN", ignoreCase = true)) score += 4
        if ("female" in name || "-f-" in name || "sfg" in name || "iol" in name || "ind" in name) score += 3
        if (!voice.isNetworkConnectionRequired) score += 1
        score
      }
      ?.firstOrNull()
    if (preferredVoice != null) {
      engine.voice = preferredVoice
    }
    engine.setPitch(1.08f)
    engine.setSpeechRate(0.94f)
  }

  fun speak(text: String, messageId: String? = null) {
    val cleanText = sanitizeForSpeech(text)
    if (cleanText.isBlank()) return
    if (!ttsReady) {
      _voiceError.value = "Voice engine is still warming up, Jaan. Try again in a moment."
      return
    }
    _voiceError.value = null
    _speakingMessageId.value = messageId
    _isSpeaking.value = true
    tts?.speak(
      cleanText,
      TextToSpeech.QUEUE_FLUSH,
      null,
      messageId ?: UUID.randomUUID().toString(),
    )
  }

  fun stopSpeaking() {
    tts?.stop()
    _isSpeaking.value = false
    _speakingMessageId.value = null
  }

  fun startListening(onResult: (String) -> Unit) {
    if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
      _voiceError.value = "Speech recognition isn't available on this device. You can type to Kirat anytime!"
      return
    }
    stopSpeaking()
    _voiceError.value = null
    _partialTranscript.value = ""

    speechRecognizer?.destroy()
    val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
    speechRecognizer = recognizer

    recognizer.setRecognitionListener(
      object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
          _isListening.value = true
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {}

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
          _isListening.value = false
        }

        override fun onError(error: Int) {
          _isListening.value = false
          if (error != SpeechRecognizer.ERROR_CLIENT && error != SpeechRecognizer.ERROR_NO_MATCH) {
            _voiceError.value = mapSpeechError(error)
          } else if (error == SpeechRecognizer.ERROR_NO_MATCH) {
            _voiceError.value = "Kuch sunai nahi diya, Jaan — try speaking a little closer."
          }
        }

        override fun onResults(results: Bundle?) {
          _isListening.value = false
          val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
          val spoken = matches?.firstOrNull().orEmpty().trim()
          _partialTranscript.value = ""
          if (spoken.isNotBlank()) {
            onResult(spoken)
          }
        }

        override fun onPartialResults(partialResults: Bundle?) {
          val partial = partialResults
            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
            .orEmpty()
          if (partial.isNotBlank()) {
            _partialTranscript.value = partial
          }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
      },
    )

    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE, _voiceAccent.value.locale.toLanguageTag())
      putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
    }

    try {
      recognizer.startListening(intent)
      _isListening.value = true
    } catch (e: Exception) {
      Log.e(TAG, "Failed to start speech recognizer", e)
      _isListening.value = false
      _voiceError.value = e.localizedMessage ?: "Couldn't start microphone."
    }
  }

  fun stopListening() {
    speechRecognizer?.stopListening()
    _isListening.value = false
  }

  fun clearVoiceError() {
    _voiceError.value = null
  }

  fun release() {
    speechRecognizer?.destroy()
    speechRecognizer = null
    tts?.stop()
    tts?.shutdown()
    tts = null
  }

  private fun sanitizeForSpeech(raw: String): String {
    // Strip surrogate pairs / emoji symbols and decorative asterisks so TTS sounds natural
    val noEmojis = raw.replace(Regex("[\\p{So}\\p{Cs}]+"), " ")
    return noEmojis
      .replace("*", "")
      .replace(Regex("\\s+"), " ")
      .trim()
  }

  private fun mapSpeechError(code: Int): String = when (code) {
    SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue. Check your microphone."
    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed to talk to Kirat."
    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
      "Network is needed for speech recognition."
    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Didn't catch anything — tap the mic when you're ready."
    else -> "Couldn't hear clearly ($code). Please try again."
  }

  private companion object {
    const val TAG = "KiratVoiceManager"
  }
}
