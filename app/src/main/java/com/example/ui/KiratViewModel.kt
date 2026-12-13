package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessage
import com.example.data.KiratAiService
import com.example.data.KiratRepository
import com.example.data.LanguageStyle
import com.example.data.MemoryCategory
import com.example.data.MemoryItem
import com.example.data.MessageSender
import com.example.data.UserCompanionProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataState<out T> {
  data object Loading : DataState<Nothing>
  data class Success<T>(val data: T) : DataState<T>
  data class Error(val message: String) : DataState<Nothing>
}

sealed interface ReplyState {
  data object Idle : ReplyState
  data object Thinking : ReplyState
  data class Streaming(val partialText: String) : ReplyState
  data class Error(val message: String) : ReplyState
}

class KiratViewModel(
  private val repository: KiratRepository,
  private val aiService: KiratAiService,
  private val currentUserId: String,
) : ViewModel() {

  val profileState: StateFlow<DataState<UserCompanionProfile>> =
    repository.observeProfile(currentUserId)
      .map<UserCompanionProfile?, DataState<UserCompanionProfile>> { profile ->
        DataState.Success(profile ?: UserCompanionProfile(userId = currentUserId))
      }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing profile", rootError)
        emit(DataState.Error(rootError.message ?: "Failed to load profile"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = DataState.Loading,
      )

  val messagesState: StateFlow<DataState<List<ChatMessage>>> =
    repository.observeMessages(currentUserId)
      .map<List<ChatMessage>, DataState<List<ChatMessage>>> { DataState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing messages", rootError)
        emit(DataState.Error(rootError.message ?: "Failed to load messages"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = DataState.Loading,
      )

  val memoriesState: StateFlow<DataState<List<MemoryItem>>> =
    repository.observeMemories(currentUserId)
      .map<List<MemoryItem>, DataState<List<MemoryItem>>> { DataState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing memories", rootError)
        emit(DataState.Error(rootError.message ?: "Failed to load memories"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = DataState.Loading,
      )

  private val _replyState = MutableStateFlow<ReplyState>(ReplyState.Idle)
  val replyState: StateFlow<ReplyState> = _replyState.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  init {
    viewModelScope.launch {
      val initResult = repository.ensureProfileAndGreeting(currentUserId)
      initResult.onFailure { error ->
        _statusBanner.value = error.localizedMessage ?: "Couldn't initialize companion profile."
      }
    }
  }

  fun sendMessage(
    rawText: String,
    isVoiceConversation: Boolean = false,
    onKiratReplied: ((messageId: String, replyText: String) -> Unit)? = null,
  ) {
    val cleanText = rawText.trim()
    if (cleanText.isEmpty() || _replyState.value is ReplyState.Thinking || _replyState.value is ReplyState.Streaming) {
      return
    }

    val currentProfile = (profileState.value as? DataState.Success)?.data
      ?: UserCompanionProfile(userId = currentUserId)
    val currentMessages = (messagesState.value as? DataState.Success)?.data.orEmpty()
    val currentMemories = (memoriesState.value as? DataState.Success)?.data.orEmpty()

    viewModelScope.launch {
      val saveUserResult = repository.addMessage(
        userId = currentUserId,
        sender = MessageSender.USER.rawValue,
        text = cleanText,
      )
      if (saveUserResult.isFailure) {
        _replyState.value = ReplyState.Error(
          saveUserResult.exceptionOrNull()?.localizedMessage ?: "Couldn't save your message.",
        )
        return@launch
      }

      _replyState.value = ReplyState.Thinking
      try {
        val replyText = aiService.streamReply(
          userMessage = cleanText,
          history = currentMessages,
          profile = currentProfile,
          memories = currentMemories,
          isVoiceConversation = isVoiceConversation,
          onDelta = { partial ->
            _replyState.value = ReplyState.Streaming(partial)
          },
        )
        if (replyText.isBlank()) {
          _replyState.value = ReplyState.Error("Kirat couldn't form a reply right now. Please try again.")
          return@launch
        }

        val saveReplyResult = repository.addMessage(
          userId = currentUserId,
          sender = MessageSender.KIRAT.rawValue,
          text = replyText,
          moodTag = if (isVoiceConversation) "voice" else "chat",
        )
        _replyState.value = ReplyState.Idle

        val savedId = saveReplyResult.getOrNull().orEmpty()
        onKiratReplied?.invoke(savedId, replyText)

        // Opportunistically remember important personal details in the background
        launch {
          extractAndSaveMemory(cleanText, currentMemories)
        }
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Kirat reply timed out", e)
        _replyState.value = ReplyState.Error("Connection timed out while waiting for Kirat. Try sending again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed to get Kirat AI reply", e)
        _replyState.value = ReplyState.Error(e.localizedMessage ?: "Something went wrong with Kirat AI.")
      }
    }
  }

  private suspend fun extractAndSaveMemory(
    userMessage: String,
    existingMemories: List<MemoryItem>,
  ) {
    try {
      val candidate = aiService.extractNewMemory(userMessage, existingMemories) ?: return
      val result = repository.addMemory(
        userId = currentUserId,
        title = candidate.title,
        detail = candidate.detail,
        category = candidate.category,
        source = "auto",
      )
      if (result.isSuccess) {
        _statusBanner.value = "Kirat remembered: ${candidate.title}"
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Background memory extraction skipped: ${e.message}")
    }
  }

  fun dismissReplyError() {
    if (_replyState.value is ReplyState.Error) {
      _replyState.value = ReplyState.Idle
    }
  }

  fun dismissStatusBanner() {
    _statusBanner.value = null
  }

  fun incrementWater() {
    val profile = (profileState.value as? DataState.Success)?.data ?: return
    val next = (profile.waterGlasses.toInt() + 1).coerceAtMost(30)
    updateCare(
      waterGlasses = next,
      ateBreakfast = profile.ateBreakfast,
      ateLunch = profile.ateLunch,
      ateDinner = profile.ateDinner,
      currentMood = profile.currentMood,
    )
    if (next == 8) {
      _statusBanner.value = "Shabash meri jaan! 8 glasses done today! 💧❤️"
    }
  }

  fun decrementWater() {
    val profile = (profileState.value as? DataState.Success)?.data ?: return
    val next = (profile.waterGlasses.toInt() - 1).coerceAtLeast(0)
    updateCare(
      waterGlasses = next,
      ateBreakfast = profile.ateBreakfast,
      ateLunch = profile.ateLunch,
      ateDinner = profile.ateDinner,
      currentMood = profile.currentMood,
    )
  }

  fun toggleMeal(meal: String) {
    val profile = (profileState.value as? DataState.Success)?.data ?: return
    val breakfast = if (meal == "breakfast") !profile.ateBreakfast else profile.ateBreakfast
    val lunch = if (meal == "lunch") !profile.ateLunch else profile.ateLunch
    val dinner = if (meal == "dinner") !profile.ateDinner else profile.ateDinner
    updateCare(
      waterGlasses = profile.waterGlasses.toInt(),
      ateBreakfast = breakfast,
      ateLunch = lunch,
      ateDinner = dinner,
      currentMood = profile.currentMood,
    )
  }

  fun setMood(mood: String) {
    val profile = (profileState.value as? DataState.Success)?.data ?: return
    updateCare(
      waterGlasses = profile.waterGlasses.toInt(),
      ateBreakfast = profile.ateBreakfast,
      ateLunch = profile.ateLunch,
      ateDinner = profile.ateDinner,
      currentMood = mood,
    )
  }

  private fun updateCare(
    waterGlasses: Int,
    ateBreakfast: Boolean,
    ateLunch: Boolean,
    ateDinner: Boolean,
    currentMood: String,
  ) {
    viewModelScope.launch {
      repository.updateCareCheckIn(
        userId = currentUserId,
        waterGlasses = waterGlasses,
        ateBreakfast = ateBreakfast,
        ateLunch = ateLunch,
        ateDinner = ateDinner,
        currentMood = currentMood,
      ).onFailure { error ->
        _statusBanner.value = error.localizedMessage ?: "Couldn't save care check-in."
      }
    }
  }

  fun updatePreferences(
    nickname: String,
    languageStyle: LanguageStyle,
    autoSpeakVoice: Boolean,
  ) {
    viewModelScope.launch {
      repository.updatePreferences(
        userId = currentUserId,
        nickname = nickname,
        languageStyle = languageStyle,
        autoSpeakVoice = autoSpeakVoice,
      ).onSuccess {
        _statusBanner.value = "Saved! Kirat will remember your preference ❤️"
      }.onFailure { error ->
        _statusBanner.value = error.localizedMessage ?: "Couldn't update preferences."
      }
    }
  }

  fun addMemory(title: String, detail: String, category: MemoryCategory) {
    viewModelScope.launch {
      repository.addMemory(
        userId = currentUserId,
        title = title,
        detail = detail,
        category = category,
        source = "manual",
      ).onFailure { error ->
        _statusBanner.value = error.localizedMessage ?: "Couldn't save memory."
      }
    }
  }

  fun updateMemory(memoryId: String, title: String, detail: String, category: MemoryCategory) {
    viewModelScope.launch {
      repository.updateMemory(
        userId = currentUserId,
        memoryId = memoryId,
        title = title,
        detail = detail,
        category = category,
      ).onFailure { error ->
        _statusBanner.value = error.localizedMessage ?: "Couldn't update memory."
      }
    }
  }

  fun deleteMemory(memoryId: String) {
    viewModelScope.launch {
      repository.deleteMemory(currentUserId, memoryId).onFailure { error ->
        _statusBanner.value = error.localizedMessage ?: "Couldn't delete memory."
      }
    }
  }

  fun clearChat() {
    viewModelScope.launch {
      repository.clearMessages(currentUserId).onSuccess {
        _statusBanner.value = "Fresh start ready, Jaan ❤️"
      }.onFailure { error ->
        _statusBanner.value = error.localizedMessage ?: "Couldn't clear chat."
      }
    }
  }

  private companion object {
    const val TAG = "KiratViewModel"
    const val STOP_TIMEOUT_MS = 5000L
  }
}
