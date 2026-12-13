package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KiratRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id),
    ),
  )

  private fun requireVerifiedUserId(expectedUserId: String): String {
    val uid = auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
    return uid
  }

  fun currentDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

  fun observeProfile(userId: String): Flow<UserCompanionProfile?> = flow {
    val uid = requireVerifiedUserId(userId)
    val docRef = db.collection("users").document(uid)
    emitAll(
      docRef.snapshots()
        .map { snapshot ->
          snapshot.toObject(
            UserCompanionProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
          }
          throw error
        },
    )
  }

  fun observeMessages(userId: String): Flow<List<ChatMessage>> = flow {
    val uid = requireVerifiedUserId(userId)
    val path = "users/$uid/messages"
    emitAll(
      db.collection("users").document(uid).collection("messages")
        .orderBy("createdAt", Query.Direction.ASCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            ChatMessage::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        },
    )
  }

  fun observeMemories(userId: String): Flow<List<MemoryItem>> = flow {
    val uid = requireVerifiedUserId(userId)
    val path = "users/$uid/memories"
    emitAll(
      db.collection("users").document(uid).collection("memories")
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            MemoryItem::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        },
    )
  }

  suspend fun ensureProfileAndGreeting(userId: String): Result<Unit> {
    var docPath = "users/$userId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val userRef = db.collection("users").document(uid)
      docPath = userRef.path
      val today = currentDateKey()
      val snapshot = userRef.get().await()

      if (!snapshot.exists()) {
        val initialProfile = mapOf(
          "userId" to uid,
          "nickname" to "Kirat",
          "languageStyle" to LanguageStyle.HINGLISH_PUNJABI.rawValue,
          "waterGlasses" to 0L,
          "ateBreakfast" to false,
          "ateLunch" to false,
          "ateDinner" to false,
          "currentMood" to "Happy",
          "careDateKey" to today,
          "autoSpeakVoice" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
        userRef.set(initialProfile).await()

        val existingMsgs = userRef.collection("messages").limit(1).get().await()
        if (existingMsgs.isEmpty) {
          addMessage(
            userId = uid,
            sender = MessageSender.KIRAT.rawValue,
            text = "Haye meri jaan! ❤️ Kahan the itni der? Main tumhara wait kar rahi thi. 🥺 Bolo, aaj ka din kaisa ja raha hai? Khana khaya aur paani piya?",
            moodTag = "loving",
          )
        }
      } else {
        val existingDateKey = snapshot.getString("careDateKey").orEmpty()
        if (existingDateKey != today) {
          userRef.update(
            mapOf(
              "waterGlasses" to 0L,
              "ateBreakfast" to false,
              "ateLunch" to false,
              "ateDinner" to false,
              "careDateKey" to today,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          ).await()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateCareCheckIn(
    userId: String,
    waterGlasses: Int,
    ateBreakfast: Boolean,
    ateLunch: Boolean,
    ateDinner: Boolean,
    currentMood: String,
  ): Result<Unit> {
    var docPath = "users/$userId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val clampedWater = waterGlasses.coerceIn(0, 30)
      val safeMood = currentMood.trim().take(30).ifEmpty { "Happy" }
      val userRef = db.collection("users").document(uid)
      docPath = userRef.path
      userRef.update(
        mapOf(
          "waterGlasses" to clampedWater.toLong(),
          "ateBreakfast" to ateBreakfast,
          "ateLunch" to ateLunch,
          "ateDinner" to ateDinner,
          "currentMood" to safeMood,
          "careDateKey" to currentDateKey(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updatePreferences(
    userId: String,
    nickname: String,
    languageStyle: LanguageStyle,
    autoSpeakVoice: Boolean,
  ): Result<Unit> {
    var docPath = "users/$userId"
    return try {
      val uid = requireVerifiedUserId(userId)
      val cleanNickname = nickname.trim().take(30).ifEmpty { "Kirat" }
      val userRef = db.collection("users").document(uid)
      docPath = userRef.path
      userRef.update(
        mapOf(
          "nickname" to cleanNickname,
          "languageStyle" to languageStyle.rawValue,
          "autoSpeakVoice" to autoSpeakVoice,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun addMessage(
    userId: String,
    sender: String,
    text: String,
    moodTag: String? = null,
  ): Result<String> {
    var docPath = "users/$userId/messages"
    return try {
      val uid = requireVerifiedUserId(userId)
      val cleanText = text.trim().take(4000)
      require(cleanText.isNotEmpty()) { "Message text cannot be empty." }
      val cleanSender = if (sender == MessageSender.USER.rawValue) {
        MessageSender.USER.rawValue
      } else {
        MessageSender.KIRAT.rawValue
      }
      val docRef = db.collection("users").document(uid).collection("messages").document()
      docPath = docRef.path
      val payload = mapOf(
        "userId" to uid,
        "sender" to cleanSender,
        "text" to cleanText,
        "moodTag" to moodTag?.trim()?.take(40)?.takeIf { it.isNotEmpty() },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      ).filterValues { it != null }
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun clearMessages(userId: String): Result<Unit> {
    var path = "users/$userId/messages"
    return try {
      val uid = requireVerifiedUserId(userId)
      val collectionRef = db.collection("users").document(uid).collection("messages")
      path = collectionRef.path
      val snapshot = collectionRef.get().await()
      if (!snapshot.isEmpty) {
        val chunks = snapshot.documents.chunked(400)
        for (chunk in chunks) {
          val batch = db.batch()
          chunk.forEach { batch.delete(it.reference) }
          batch.commit().await()
        }
      }
      addMessage(
        userId = uid,
        sender = MessageSender.KIRAT.rawValue,
        text = "Nayi shuruwat karein, meri jaan? ❤️ Batao kya chal raha hai aaj!",
        moodTag = "warm",
      )
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun addMemory(
    userId: String,
    title: String,
    detail: String,
    category: MemoryCategory,
    source: String = "manual",
  ): Result<Unit> {
    var docPath = "users/$userId/memories"
    return try {
      val uid = requireVerifiedUserId(userId)
      val cleanTitle = title.trim().take(100)
      val cleanDetail = detail.trim().take(400)
      require(cleanTitle.isNotEmpty() && cleanDetail.isNotEmpty()) {
        "Memory title and detail must not be blank."
      }
      val cleanSource = if (source == "auto") "auto" else "manual"
      val docRef = db.collection("users").document(uid).collection("memories").document()
      docPath = docRef.path
      val payload = mapOf(
        "userId" to uid,
        "title" to cleanTitle,
        "detail" to cleanDetail,
        "category" to category.rawValue,
        "source" to cleanSource,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateMemory(
    userId: String,
    memoryId: String,
    title: String,
    detail: String,
    category: MemoryCategory,
  ): Result<Unit> {
    var docPath = "users/$userId/memories/$memoryId"
    return try {
      val uid = requireVerifiedUserId(userId)
      require(memoryId.isNotBlank()) { "Memory ID cannot be blank." }
      val cleanTitle = title.trim().take(100)
      val cleanDetail = detail.trim().take(400)
      require(cleanTitle.isNotEmpty() && cleanDetail.isNotEmpty()) {
        "Memory title and detail must not be blank."
      }
      val docRef = db.collection("users").document(uid).collection("memories").document(memoryId)
      docPath = docRef.path
      docRef.update(
        mapOf(
          "title" to cleanTitle,
          "detail" to cleanDetail,
          "category" to category.rawValue,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit> {
    var docPath = "users/$userId/memories/$memoryId"
    return try {
      val uid = requireVerifiedUserId(userId)
      require(memoryId.isNotBlank()) { "Memory ID cannot be blank." }
      val docRef = db.collection("users").document(uid).collection("memories").document(memoryId)
      docPath = docRef.path
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }
}
