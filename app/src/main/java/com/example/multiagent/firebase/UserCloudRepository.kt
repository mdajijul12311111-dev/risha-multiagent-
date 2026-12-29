package com.example.multiagent.firebase

import android.content.Context
import com.example.R
import com.example.multiagent.voice.EncryptedVerificationEnvelope
import com.example.multiagent.voice.VoiceBiometricLinker
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

  private fun voiceEnrollmentDocRef(userId: String) =
    db.collection("users").document(userId).collection("voice_enrollments").document(ENROLLMENT_DOC_ID)

  private fun voiceVerificationDocRef(userId: String) =
    db.collection("users").document(userId).collection("voice_verification_state").document(VERIFICATION_STATE_DOC_ID)

  private fun auditEventsCollectionRef(userId: String) =
    db.collection("users").document(userId).collection("audit_events")

  fun observeSettings(userId: String): Flow<UserSettingsDoc?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
    val path = "users/$uid/settings/$PREFERENCES_DOC_ID"
    emitAll(
      settingsDocRef(uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(
            UserSettingsDoc::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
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

  /**
   * Reads only the newest [pageSize] notes ordered by `createdAt DESC`, avoiding unbounded reads.
   */
  fun observeNotes(
    userId: String,
    pageSize: Long = NOTES_PAGE_SIZE,
  ): Flow<List<UserNoteDoc>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
    val path = "users/$uid/notes"
    val boundedLimit = pageSize.coerceIn(1L, MAX_NOTES_PAGE_SIZE)
    emitAll(
      notesCollectionRef(uid)
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(boundedLimit)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            UserNoteDoc::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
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

  /**
   * Cursor-based pagination for loading older notes strictly after [lastCreatedAt].
   */
  suspend fun loadOlderNotes(
    userId: String,
    lastCreatedAt: Timestamp,
    pageSize: Long = NOTES_PAGE_SIZE,
  ): Result<List<UserNoteDoc>> {
    val path = "users/$userId/notes"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
      val boundedLimit = pageSize.coerceIn(1L, MAX_NOTES_PAGE_SIZE)
      val snap =
        notesCollectionRef(uid)
          .orderBy("createdAt", Query.Direction.DESCENDING)
          .startAfter(lastCreatedAt)
          .limit(boundedLimit)
          .get()
          .await()
      Result.success(
        snap.toObjects(
          UserNoteDoc::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.LIST, path)
      Result.failure(e)
    }
  }

  private fun buildSettingsBaseFields(settings: UserSettingsDoc): MutableMap<String, Any?> {
    val sanitizedPersona = if (settings.persona == "MALE") "MALE" else "FEMALE"
    val clampedSpeed = settings.voiceSpeed.coerceIn(0.9, 1.2)
    val clampedMedium = settings.mediumTrustThreshold.coerceIn(0.50, 0.90)
    val clampedHigh = settings.highTrustThreshold.coerceIn((clampedMedium + 0.05).coerceAtLeast(0.70), 0.98)
    val cleanProxy =
      settings.ttsProxyUrl.trim().take(500).let {
        if (it.startsWith("https://")) it else ""
      }

    return mutableMapOf(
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
      "voiceLockTtlMinutes" to
        if (settings.voiceLockTtlMinutes in ALLOWED_VOICE_LOCK_TTL_LONG) {
          settings.voiceLockTtlMinutes
        } else {
          15L
        },
      "darkTheme" to settings.darkTheme,
      "languageTag" to settings.languageTag.trim().ifBlank { "bn-BD" }.take(16),
      "displayName" to settings.displayName?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
      "birthday" to settings.birthday?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
      "favoriteFood" to settings.favoriteFood?.trim()?.takeIf { it.isNotEmpty() }?.take(80),
      "memoryNote" to settings.memoryNote?.trim()?.takeIf { it.isNotEmpty() }?.take(400),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
  }

  /**
   * Uses [knownExists] (from the active snapshot listener) to skip a redundant `.get()` read on updates.
   */
  suspend fun saveSettings(
    userId: String,
    settings: UserSettingsDoc,
    knownExists: Boolean? = null,
  ): Result<Unit> {
    var docPath = "users/$userId/settings/$PREFERENCES_DOC_ID"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val docRef = settingsDocRef(uid)
      docPath = docRef.path

      val baseFields = buildSettingsBaseFields(settings)
      val exists = knownExists ?: docRef.get().await().exists()
      if (exists) {
        docRef.update(baseFields.filterValues { it != null }).await()
      } else {
        baseFields["userId"] = uid
        baseFields["createdAt"] = FieldValue.serverTimestamp()
        docRef.set(baseFields.filterValues { it != null }).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  /**
   * Atomically updates `settings/preferences` and (when enrolled) keeps the linked persona in
   * `voice_enrollments/primary` in sync inside a single Firestore write batch.
   */
  suspend fun saveSettingsAndPersonaLink(
    userId: String,
    settings: UserSettingsDoc,
    knownSettingsExists: Boolean?,
    existingEnrollment: VoiceEnrollmentDoc?,
  ): Result<Unit> {
    val batchPath = "users/$userId/settings/$PREFERENCES_DOC_ID"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user batch write." }
      val settingsRef = settingsDocRef(uid)
      val baseFields = buildSettingsBaseFields(settings)
      val settingsExists = knownSettingsExists ?: settingsRef.get().await().exists()

      db.runBatch { batch ->
        if (settingsExists) {
          batch.update(settingsRef, baseFields.filterValues { it != null })
        } else {
          baseFields["userId"] = uid
          baseFields["createdAt"] = FieldValue.serverTimestamp()
          batch.set(settingsRef, baseFields.filterValues { it != null })
        }

        if (
          existingEnrollment != null &&
          existingEnrollment.persona != "BOTH" &&
          existingEnrollment.persona != baseFields["persona"]
        ) {
          val enrollRef = voiceEnrollmentDocRef(uid)
          batch.update(
            enrollRef,
            mapOf(
              "persona" to (baseFields["persona"] as String),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, batchPath)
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

  suspend fun batchDeleteNotes(userId: String, noteIds: List<String>): Result<Unit> {
    val path = "users/$userId/notes"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user batch delete." }
      val validIds = noteIds.filter { it.isNotBlank() }.distinct().take(MAX_BATCH_SIZE)
      if (validIds.isEmpty()) return Result.success(Unit)
      db.runBatch { batch ->
        validIds.forEach { noteId ->
          batch.delete(notesCollectionRef(uid).document(noteId))
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  fun observeVoiceEnrollment(userId: String): Flow<VoiceEnrollmentDoc?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
    val path = "users/$uid/voice_enrollments/$ENROLLMENT_DOC_ID"
    emitAll(
      voiceEnrollmentDocRef(uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(
            VoiceEnrollmentDoc::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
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

  /**
   * Reuses [cachedEnrollment] from the active snapshot listener when available to skip a redundant read.
   */
  suspend fun enrollVoiceSample(
    userId: String,
    persona: String,
    samplePhrase: String,
    linkedToSession: Boolean = true,
    cachedEnrollment: VoiceEnrollmentDoc? = null,
    knownExists: Boolean? = null,
  ): Result<VoiceEnrollmentDoc> {
    var docPath = "users/$userId/voice_enrollments/$ENROLLMENT_DOC_ID"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user enrollment." }
      val safePersona = VoiceBiometricLinker.normalizePersona(persona)
      val docRef = voiceEnrollmentDocRef(uid)
      docPath = docRef.path

      val existingDoc =
        if (knownExists == true && cachedEnrollment != null) {
          cachedEnrollment
        } else if (knownExists == false) {
          null
        } else {
          val snap = docRef.get().await()
          if (snap.exists()) {
            snap.toObject(
              VoiceEnrollmentDoc::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          } else {
            null
          }
        }
      val saltHex =
        existingDoc?.saltHex?.takeIf { VoiceBiometricLinker.isValidSaltHex(it) }
          ?: VoiceBiometricLinker.generateSaltHex()
      val newHash =
        VoiceBiometricLinker.computeSampleHash(
          userId = uid,
          persona = safePersona,
          saltHex = saltHex,
          rawSample = samplePhrase,
        )
      val updatedHashes =
        (existingDoc?.sampleHashes.orEmpty() + newHash)
          .distinct()
          .takeLast(VoiceBiometricLinker.MAX_STORED_SAMPLES)
      val nextCount = updatedHashes.size.toLong()

      if (existingDoc != null) {
        docRef.update(
          mapOf(
            "persona" to safePersona,
            "saltHex" to saltHex,
            "sampleHashes" to updatedHashes,
            "sampleCount" to nextCount,
            "linkedToSession" to linkedToSession,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        docRef.set(
          mapOf(
            "userId" to uid,
            "persona" to safePersona,
            "saltHex" to saltHex,
            "sampleHashes" to updatedHashes,
            "sampleCount" to nextCount,
            "linkedToSession" to linkedToSession,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(
        VoiceEnrollmentDoc(
          id = ENROLLMENT_DOC_ID,
          userId = uid,
          persona = safePersona,
          saltHex = saltHex,
          sampleHashes = updatedHashes,
          sampleCount = nextCount,
          linkedToSession = linkedToSession,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  suspend fun clearVoiceEnrollment(userId: String): Result<Unit> {
    var docPath = "users/$userId/voice_enrollments/$ENROLLMENT_DOC_ID"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
      val docRef = voiceEnrollmentDocRef(uid)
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

  /**
   * Real-time listener for the per-user AES-256-GCM encrypted voice enrollment verification state.
   */
  fun observeVoiceVerificationState(userId: String): Flow<VoiceVerificationStateDoc?> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
    val path = "users/$uid/voice_verification_state/$VERIFICATION_STATE_DOC_ID"
    emitAll(
      voiceVerificationDocRef(uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObject(
            VoiceVerificationStateDoc::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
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

  /**
   * Persists an AES-256-GCM encrypted voice verification state envelope with monotonic syncRevision.
   * Uses [knownExists] from the active snapshot listener to skip a redundant `.get()` read.
   */
  suspend fun syncVoiceVerificationState(
    userId: String,
    envelope: EncryptedVerificationEnvelope,
    knownExists: Boolean? = null,
    currentRevision: Long? = null,
  ): Result<VoiceVerificationStateDoc> {
    var docPath = "users/$userId/voice_verification_state/$VERIFICATION_STATE_DOC_ID"
    return try {
      val uid = requireUserId()
      check(uid == userId && envelope.userId == uid) {
        "Signed-in user mismatch; refusing cross-user encrypted verification sync."
      }
      require(envelope.algorithm == "AES-256-GCM") { "Unsupported algorithm: ${envelope.algorithm}" }
      require(envelope.schemaVersion == 1L) { "Unsupported schema version: ${envelope.schemaVersion}" }
      require(envelope.ivBase64.length in 16..24) { "Invalid IV encoding length." }
      require(envelope.ciphertextBase64.length in 16..4096) { "Invalid ciphertext encoding length." }
      require(envelope.aadDigestHex.length == 64) { "Invalid AAD digest length." }
      require(envelope.payloadState in setOf("ACTIVE", "LOCKED", "REVOKED")) {
        "Invalid verification payloadState: ${envelope.payloadState}"
      }

      val docRef = voiceVerificationDocRef(uid)
      docPath = docRef.path
      val exists = knownExists ?: docRef.get().await().exists()
      val nextRevision =
        if (exists) {
          docRef.update(
            mapOf(
              "keyId" to envelope.keyId,
              "ivBase64" to envelope.ivBase64,
              "ciphertextBase64" to envelope.ciphertextBase64,
              "aadDigestHex" to envelope.aadDigestHex,
              "payloadState" to envelope.payloadState,
              "syncRevision" to FieldValue.increment(1L),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
          (currentRevision ?: 0L) + 1L
        } else {
          docRef.set(
            mapOf(
              "userId" to uid,
              "schemaVersion" to envelope.schemaVersion,
              "keyId" to envelope.keyId,
              "algorithm" to envelope.algorithm,
              "ivBase64" to envelope.ivBase64,
              "ciphertextBase64" to envelope.ciphertextBase64,
              "aadDigestHex" to envelope.aadDigestHex,
              "payloadState" to envelope.payloadState,
              "syncRevision" to 1L,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          ).await()
          1L
        }

      Result.success(
        VoiceVerificationStateDoc(
          id = VERIFICATION_STATE_DOC_ID,
          userId = uid,
          schemaVersion = envelope.schemaVersion,
          keyId = envelope.keyId,
          algorithm = envelope.algorithm,
          ivBase64 = envelope.ivBase64,
          ciphertextBase64 = envelope.ciphertextBase64,
          aadDigestHex = envelope.aadDigestHex,
          payloadState = envelope.payloadState,
          syncRevision = nextRevision,
        )
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docPath)
      Result.failure(e)
    }
  }

  /**
   * Atomically removes both voice enrollment hashes and encrypted verification state in one write batch.
   */
  suspend fun clearVoiceEnrollmentAndVerification(userId: String): Result<Unit> {
    val path = "users/$userId/voice_enrollments/$ENROLLMENT_DOC_ID"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user batch delete." }
      db.runBatch { batch ->
        batch.delete(voiceEnrollmentDocRef(uid))
        batch.delete(voiceVerificationDocRef(uid))
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  /**
   * Streams the newest [pageSize] immutable high-risk/security-gate audit events for the signed-in user.
   */
  fun observeAuditEvents(
    userId: String,
    pageSize: Long = AUDIT_EVENTS_PAGE_SIZE,
  ): Flow<List<AuditEventDoc>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "Signed-in user changed; refusing cross-user audit read." }
    val path = "users/$uid/audit_events"
    val bounded = pageSize.coerceIn(1L, MAX_AUDIT_EVENTS_PAGE_SIZE)
    emitAll(
      auditEventsCollectionRef(uid)
        .orderBy("createdAt", Query.Direction.DESCENDING)
        .limit(bounded)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            AuditEventDoc::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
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

  /**
   * Persists a single immutable high-risk or security-gate audit event matching firestore.rules constraints.
   */
  suspend fun recordAuditEvent(
    userId: String,
    riskLevel: String,
    gateStatus: String,
    category: String?,
    summary: String,
  ): Result<String> {
    var docPath = "users/$userId/audit_events"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user audit write." }
      val safeRisk = if (riskLevel == "MEDIUM_RISK") "MEDIUM_RISK" else "HIGH_RISK"
      val safeGate =
        when (gateStatus) {
          "KILL_SWITCH", "LOCKED_VOICE_GATE", "BLOCKED", "AWAITING_CONFIRM", "ALLOWED" -> gateStatus
          else -> "BLOCKED"
        }
      val safeSummary = summary.trim().take(500)
      require(safeSummary.isNotEmpty()) { "Audit event summary must not be empty." }

      val docRef = auditEventsCollectionRef(uid).document()
      docPath = docRef.path
      val payload =
        mutableMapOf<String, Any?>(
          "userId" to uid,
          "riskLevel" to safeRisk,
          "gateStatus" to safeGate,
          "category" to category?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
          "summary" to safeSummary,
          "createdAt" to FieldValue.serverTimestamp(),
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

  companion object {
    const val PREFERENCES_DOC_ID = "preferences"
    const val ENROLLMENT_DOC_ID = "primary"
    const val VERIFICATION_STATE_DOC_ID = "primary"
    const val NOTES_PAGE_SIZE = 30L
    const val MAX_NOTES_PAGE_SIZE = 50L
    const val AUDIT_EVENTS_PAGE_SIZE = 25L
    const val MAX_AUDIT_EVENTS_PAGE_SIZE = 50L
    const val MAX_BATCH_SIZE = 450
    val ALLOWED_VOICE_LOCK_TTL_LONG = setOf(0L, 5L, 15L, 30L)
  }
}
