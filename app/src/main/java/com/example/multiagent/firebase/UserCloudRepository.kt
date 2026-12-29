package com.example.multiagent.firebase

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UserCloudRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  private fun settingsDocRef(userId: String) =
    db.collection("users").document(userId).collection("settings").document(PREFERENCES_DOC_ID)

  private fun notesCollectionRef(userId: String) =
    db.collection("users").document(userId).collection("notes")

  fun observeSettings(userId: String): Flow<UserSettingsDoc?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
    val path = "users/$uid/settings/$PREFERENCES_DOC_ID"
    emitAll(
      settingsDocRef(uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(UserSettingsDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.GET, path)
          }
          throw error
        }
    )
  }

  fun observeNotes(userId: String): Flow<List<UserNoteDoc>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
    val path = "users/$uid/notes"
    emitAll(
      notesCollectionRef(uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(UserNoteDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          val firestoreError =
            generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun saveSettings(userId: String, settings: UserSettingsDoc): Result<Unit> {
    var docPath = "users/$userId/settings/$PREFERENCES_DOC_ID"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val docRef = settingsDocRef(uid)
      docPath = docRef.path

      val sanitizedPersona = if (settings.persona == "MALE") "MALE" else "FEMALE"
      val clampedSpeed = settings.voiceSpeed.coerceIn(0.9, 1.2)
      val clampedMedium = settings.mediumTrustThreshold.coerceIn(0.50, 0.90)
      val clampedHigh = settings.highTrustThreshold.coerceIn((clampedMedium + 0.05).coerceAtLeast(0.70), 0.98)
      val cleanProxy = settings.ttsProxyUrl.trim().take(500).let {
        if (it.startsWith("https://")) it else ""
      }

      val baseFields =
        mutableMapOf<String, Any?>(
          "persona" to sanitizedPersona,
          "voiceSpeed" to clampedSpeed,
          "ambienceMode" to settings.ambienceMode.trim().ifBlank { "OFF" }.take(32),
          "assistantMode" to settings.assistantMode.trim().ifBlank { "COMMAND_ONLY" }.take(32),
          "ttsProxyUrl" to cleanProxy,
          "commandTimeoutSec" to settings.commandTimeoutSec.coerceIn(3L, 30L),
          "hangoutTimeoutSec" to settings.hangoutTimeoutSec.coerceIn(30L, 600L),
          "liveCallTimeoutSec" to settings.liveCallTimeoutSec.coerceIn(60L, 1800L),
          "mediumTrustThreshold" to clampedMedium,
          "highTrustThreshold" to clampedHigh,
          "darkTheme" to settings.darkTheme,
          "languageTag" to settings.languageTag.trim().ifBlank { "bn-BD" }.take(16),
          "displayName" to settings.displayName?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
          "birthday" to settings.birthday?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
          "favoriteFood" to settings.favoriteFood?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
          "memoryNote" to settings.memoryNote?.trim()?.takeIf { it.isNotEmpty() }?.take(400),
          "updatedAt" to FieldValue.serverTimestamp(),
        )

      val existingSnap = docRef.get().await()
      if (existingSnap.exists()) {
        val updatePayload = baseFields.filterValues { it != null }
        docRef.update(updatePayload).await()
      } else {
        baseFields["userId"] = uid
        baseFields["createdAt"] = FieldValue.serverTimestamp()
        val createPayload = baseFields.filterValues { it != null }
        docRef.set(createPayload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun addNote(userId: String, content: String): Result<String> {
    var docPath = "users/$userId/notes"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val trimmed = content.trim()
      require(trimmed.isNotEmpty() && trimmed.length <= 1000) {
        "Note content must be between 1 and 1000 characters."
      }
      val docRef = notesCollectionRef(uid).document()
      docPath = docRef.path
      val payload =
        mapOf(
          "userId" to uid,
          "content" to trimmed,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteNote(userId: String, noteId: String): Result<Unit> {
    var docPath = "users/$userId/notes/$noteId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
      require(noteId.isNotBlank()) { "Note ID must not be blank." }
      val docRef = notesCollectionRef(uid).document(noteId)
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

  companion object {
    const val PREFERENCES_DOC_ID = "preferences"
  }
}
