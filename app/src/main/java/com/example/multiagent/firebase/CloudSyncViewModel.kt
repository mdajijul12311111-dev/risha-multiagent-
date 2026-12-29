package com.example.multiagent.firebase

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.multiagent.settings.AppPreferences
import com.example.multiagent.voice.AndroidKeystoreKeyProvider
import com.example.multiagent.voice.VerificationDecryptResult
import com.example.multiagent.voice.VoiceVerificationCrypto
import com.example.multiagent.voice.VoiceVerificationPayload
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudUiState<out T> {
  data object Loading : CloudUiState<Nothing>
  data class Success<T>(val data: T) : CloudUiState<T>
  data class Error(val message: String) : CloudUiState<Nothing>
}

sealed interface VerificationSyncStatus {
  data object NotSynced : VerificationSyncStatus
  data class Synced(
    val payload: VoiceVerificationPayload,
    val revision: Long,
    val payloadState: String,
    val keyId: String,
  ) : VerificationSyncStatus
  data class KeyUnavailable(
    val keyId: String,
    val revision: Long,
    val payloadState: String,
  ) : VerificationSyncStatus
  data class IntegrityError(val reason: String) : VerificationSyncStatus
}

class CloudSyncViewModel(
  private val repository: UserCloudRepository,
  val currentUserId: String,
  private val verificationCrypto: VoiceVerificationCrypto =
    VoiceVerificationCrypto(AndroidKeystoreKeyProvider()),
) : ViewModel() {

  private val _syncMessage = MutableStateFlow("Cloud Sync চালু আছে")
  val syncMessage: StateFlow<String> = _syncMessage.asStateFlow()

  private val _isSyncing = MutableStateFlow(false)
  val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

  val settingsState: StateFlow<CloudUiState<UserSettingsDoc?>> =
    repository
      .observeSettings(currentUserId)
      .map<UserSettingsDoc?, CloudUiState<UserSettingsDoc?>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing user settings", rootError)
        emit(CloudUiState.Error(rootError.message ?: "Failed to load cloud settings"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudUiState.Loading,
      )

  val notesState: StateFlow<CloudUiState<List<UserNoteDoc>>> =
    repository
      .observeNotes(currentUserId)
      .map<List<UserNoteDoc>, CloudUiState<List<UserNoteDoc>>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing user notes", rootError)
        emit(CloudUiState.Error(rootError.message ?: "Failed to load cloud notes"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudUiState.Loading,
      )

  fun pushSettings(doc: UserSettingsDoc) {
    val currentSettingsState = settingsState.value
    val knownExists =
      when (currentSettingsState) {
        is CloudUiState.Success -> currentSettingsState.data != null
        else -> null
      }
    val existingEnrollment = (voiceEnrollmentState.value as? CloudUiState.Success)?.data
    viewModelScope.launch {
      _isSyncing.value = true
      val result =
        repository.saveSettingsAndPersonaLink(
          userId = currentUserId,
          settings = doc,
          knownSettingsExists = knownExists,
          existingEnrollment = existingEnrollment,
        )
      _isSyncing.value = false
      result
        .onSuccess { _syncMessage.value = "সেটিংস ক্লাউডে সিঙ্ক হয়েছে" }
        .onFailure { e -> _syncMessage.value = "সিঙ্ক ব্যর্থ: ${e.localizedMessage ?: "Permission/network error"}" }
    }
  }

  fun pushPreferencesSnapshot(appPrefs: AppPreferences, isDarkTheme: Boolean) {
    pushSettings(
      UserSettingsDoc(
        userId = currentUserId,
        persona = appPrefs.getVoiceProfileName(),
        voiceSpeed = appPrefs.getVoiceSpeed().toDouble(),
        ambienceMode = appPrefs.getAmbienceMode(),
        assistantMode = appPrefs.getAssistantModeName(),
        ttsProxyUrl = appPrefs.getTtsProxyUrl(),
        commandTimeoutSec = appPrefs.getCommandTimeoutSec().toLong(),
        hangoutTimeoutSec = appPrefs.getHangoutTimeoutSec().toLong(),
        liveCallTimeoutSec = appPrefs.getLiveCallTimeoutSec().toLong(),
        mediumTrustThreshold = appPrefs.getMediumTrustThreshold().toDouble(),
        highTrustThreshold = appPrefs.getHighTrustThreshold().toDouble(),
        voiceLockTtlMinutes = appPrefs.getVoiceLockTtlMinutes().toLong(),
        darkTheme = isDarkTheme,
        languageTag = appPrefs.getLanguageTag(),
        displayName = appPrefs.getUserName().takeIf { it.isNotBlank() },
        birthday = appPrefs.getUserBirthday().takeIf { it.isNotBlank() },
        favoriteFood = appPrefs.getFavoriteFood().takeIf { it.isNotBlank() },
        memoryNote = appPrefs.getMemoryNote().takeIf { it.isNotBlank() },
      )
    )
  }

  fun addNote(content: String) {
    viewModelScope.launch {
      _isSyncing.value = true
      val result = repository.addNote(currentUserId, content)
      _isSyncing.value = false
      result
        .onSuccess { _syncMessage.value = "নোট ক্লাউডে সেভ হয়েছে" }
        .onFailure { e -> _syncMessage.value = "নোট সিঙ্ক ব্যর্থ: ${e.localizedMessage ?: "Error"}" }
    }
  }

  fun deleteNoteByContent(content: String) {
    val currentNotes = (notesState.value as? CloudUiState.Success)?.data.orEmpty()
    val matchingIds =
      (currentNotes + _olderNotes.value)
        .filter { it.content.trim() == content.trim() && it.id.isNotBlank() }
        .map { it.id }
        .distinct()
    if (matchingIds.isEmpty()) return
    val idSet = matchingIds.toSet()
    viewModelScope.launch {
      _isSyncing.value = true
      val result =
        if (matchingIds.size == 1) repository.deleteNote(currentUserId, matchingIds.first())
        else repository.batchDeleteNotes(currentUserId, matchingIds)
      _isSyncing.value = false
      result
        .onSuccess {
          _olderNotes.value = _olderNotes.value.filterNot { it.id in idSet }
          _syncMessage.value = "নোট ক্লাউড থেকে মুছে ফেলা হয়েছে"
        }
        .onFailure { e -> _syncMessage.value = "নোট ডিলিট ব্যর্থ: ${e.localizedMessage ?: "Error"}" }
    }
  }

  private val _biometricStatus = MutableStateFlow<String?>(null)
  val biometricStatus: StateFlow<String?> = _biometricStatus.asStateFlow()

  val voiceEnrollmentState: StateFlow<CloudUiState<VoiceEnrollmentDoc?>> =
    repository
      .observeVoiceEnrollment(currentUserId)
      .map<VoiceEnrollmentDoc?, CloudUiState<VoiceEnrollmentDoc?>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing voice enrollment", rootError)
        emit(CloudUiState.Error(rootError.message ?: "Failed to load voice enrollment"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudUiState.Loading,
      )

  val voiceVerificationDocState: StateFlow<CloudUiState<VoiceVerificationStateDoc?>> =
    repository
      .observeVoiceVerificationState(currentUserId)
      .map<VoiceVerificationStateDoc?, CloudUiState<VoiceVerificationStateDoc?>> {
        CloudUiState.Success(it)
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing voice verification state", rootError)
        emit(CloudUiState.Error(rootError.message ?: "Failed to load verification state"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudUiState.Loading,
      )

  val verificationSyncStatus: StateFlow<VerificationSyncStatus> =
    voiceVerificationDocState
      .map { state ->
        when (state) {
          CloudUiState.Loading -> VerificationSyncStatus.NotSynced
          is CloudUiState.Error -> VerificationSyncStatus.IntegrityError(state.message)
          is CloudUiState.Success -> {
            val doc = state.data ?: return@map VerificationSyncStatus.NotSynced
            when (val decrypted = verificationCrypto.decrypt(doc.toEnvelope(), currentUserId)) {
              is VerificationDecryptResult.Success ->
                VerificationSyncStatus.Synced(
                  payload = decrypted.payload,
                  revision = doc.syncRevision,
                  payloadState = doc.payloadState,
                  keyId = doc.keyId,
                )
              is VerificationDecryptResult.KeyUnavailable ->
                VerificationSyncStatus.KeyUnavailable(
                  keyId = decrypted.keyId,
                  revision = doc.syncRevision,
                  payloadState = doc.payloadState,
                )
              is VerificationDecryptResult.TamperedOrCorrupted ->
                VerificationSyncStatus.IntegrityError(decrypted.reason)
            }
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = VerificationSyncStatus.NotSynced,
      )

  private suspend fun pushEncryptedVerificationPayload(payload: VoiceVerificationPayload): Result<VoiceVerificationStateDoc> {
    return try {
      val envelope = verificationCrypto.encrypt(currentUserId, payload)
      val currentDocState = voiceVerificationDocState.value
      val knownExists =
        when (currentDocState) {
          is CloudUiState.Success -> currentDocState.data != null
          else -> null
        }
      val currentRev = (currentDocState as? CloudUiState.Success)?.data?.syncRevision
      repository.syncVoiceVerificationState(
        userId = currentUserId,
        envelope = envelope,
        knownExists = knownExists,
        currentRevision = currentRev,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Failed to encrypt voice verification state", e)
      Result.failure(e)
    }
  }

  fun syncEncryptedVerificationStateNow(activePersona: String) {
    val enrollment = (voiceEnrollmentState.value as? CloudUiState.Success)?.data
    val currentDecrypted = (verificationSyncStatus.value as? VerificationSyncStatus.Synced)?.payload
    val payload =
      currentDecrypted?.copy(
        persona = enrollment?.persona ?: activePersona,
        sampleCountSnapshot = enrollment?.sampleCount?.toInt() ?: currentDecrypted.sampleCountSnapshot,
      )
        ?: VoiceVerificationPayload(
          verified = false,
          persona = enrollment?.persona ?: activePersona,
          sampleCountSnapshot = enrollment?.sampleCount?.toInt() ?: 0,
        )
    viewModelScope.launch {
      _isSyncing.value = true
      val res = pushEncryptedVerificationPayload(payload)
      _isSyncing.value = false
      res
        .onSuccess { doc ->
          _biometricStatus.value = "এনক্রিপ্টেড ভেরিফিকেশন স্টেট সিঙ্ক হয়েছে (AES-256-GCM • rev #${doc.syncRevision})।"
        }
        .onFailure { e ->
          _biometricStatus.value = "এনক্রিপ্টেড স্টেট সিঙ্ক ব্যর্থ: ${e.localizedMessage ?: "Error"}"
        }
    }
  }

  fun enrollVoiceSample(
    persona: String,
    samplePhrase: String,
    onEnrolled: (sampleCount: Int) -> Unit = {},
  ) {
    if (samplePhrase.trim().length < 3) {
      _biometricStatus.value = "কমপক্ষে ৩ অক্ষরের একটি ভয়েস ফ্রেজ লিখুন।"
      return
    }
    val currentEnrollState = voiceEnrollmentState.value
    val cachedEnrollment = (currentEnrollState as? CloudUiState.Success)?.data
    val knownExists =
      when (currentEnrollState) {
        is CloudUiState.Success -> currentEnrollState.data != null
        else -> null
      }
    viewModelScope.launch {
      _isSyncing.value = true
      val result =
        repository.enrollVoiceSample(
          userId = currentUserId,
          persona = persona,
          samplePhrase = samplePhrase,
          linkedToSession = true,
          cachedEnrollment = cachedEnrollment,
          knownExists = knownExists,
        )
      result
        .onSuccess { doc ->
          val syncPayload =
            VoiceVerificationPayload(
              verified = false,
              persona = doc.persona,
              sampleCountSnapshot = doc.sampleCount.toInt(),
              lastVerifiedAtMs = 0L,
              consecutiveFailures = 0,
              lockoutUntilMs = 0L,
            )
          val syncRes = pushEncryptedVerificationPayload(syncPayload)
          val revSuffix = syncRes.getOrNull()?.let { " • rev #${it.syncRevision}" }.orEmpty()
          _biometricStatus.value =
            "ভয়েস স্যাম্পল হ্যাশ করে এনক্রিপ্টেড সেশনে যুক্ত হয়েছে (${doc.sampleCount}/${com.example.multiagent.voice.VoiceBiometricLinker.MIN_REQUIRED_SAMPLES}+$revSuffix)।"
          _syncMessage.value = "ভয়েস বায়োমেট্রিক এনরোলমেন্ট আপডেট হয়েছে"
          onEnrolled(doc.sampleCount.toInt())
        }
        .onFailure { e ->
          _biometricStatus.value = "এনরোলমেন্ট ব্যর্থ: ${e.localizedMessage ?: "Error"}"
        }
      _isSyncing.value = false
    }
  }

  fun verifyVoiceSample(
    persona: String,
    samplePhrase: String,
    onVerified: () -> Unit = {},
    onFailed: (String) -> Unit = {},
  ) {
    val enrollment = (voiceEnrollmentState.value as? CloudUiState.Success)?.data
    if (enrollment == null || enrollment.sampleHashes.isEmpty()) {
      val msg = "আগে কমপক্ষে ১টি ভয়েস স্যাম্পল এনরোল করুন।"
      _biometricStatus.value = msg
      onFailed(msg)
      return
    }
    val nowMs = System.currentTimeMillis()
    val previousPayload = (verificationSyncStatus.value as? VerificationSyncStatus.Synced)?.payload
    if (previousPayload != null && previousPayload.lockoutUntilMs > nowMs) {
      val remainingSec = ((previousPayload.lockoutUntilMs - nowMs) / 1000L).coerceAtLeast(1L)
      val msg = "অতিরিক্ত ভুল চেষ্টার কারণে ভয়েস যাচাই সাময়িকভাবে লকড (${remainingSec}s বাকি)।"
      _biometricStatus.value = msg
      onFailed(msg)
      return
    }

    val matched =
      com.example.multiagent.voice.VoiceBiometricLinker.verifySampleMatch(
        userId = currentUserId,
        persona = persona,
        saltHex = enrollment.saltHex,
        rawSample = samplePhrase,
        storedHashes = enrollment.sampleHashes,
      )
    val nextPayload =
      VoiceVerificationCrypto.nextPayloadAfterAttempt(
        previous = previousPayload,
        persona = persona,
        sampleCount = enrollment.sampleCount.toInt(),
        matched = matched,
        nowMs = nowMs,
      )

    viewModelScope.launch {
      _isSyncing.value = true
      val syncRes = pushEncryptedVerificationPayload(nextPayload)
      _isSyncing.value = false
      val revLabel = syncRes.getOrNull()?.let { " (rev #${it.syncRevision})" }.orEmpty()
      val msg =
        when {
          matched -> "যাচাই সফল: এনক্রিপ্টেড ভেরিফিকেশন স্টেট Firestore-এ সিঙ্ক হয়েছে$revLabel।"
          nextPayload.lockoutUntilMs > nowMs ->
            "যাচাই ব্যর্থ (${nextPayload.consecutiveFailures} বার): নিরাপত্তা লকড চালু হয়েছে$revLabel।"
          else ->
            "যাচাই ব্যর্থ (${nextPayload.consecutiveFailures}/${VoiceVerificationCrypto.MAX_FAILURES_BEFORE_LOCKOUT}): এনরোল করা ফ্রেজ বা পার্সোনার সাথে মেলেনি$revLabel।"
        }
      _biometricStatus.value = msg
      if (matched) onVerified() else onFailed(msg)
    }
  }

  /**
   * Guided recovery for a second device whose Android Keystore does not hold the previous device's
   * encryption key. Verifies the user's phrase against the synced salted SHA-256 hashes, then
   * rotates the encrypted verification state envelope onto this device's Keystore key.
   */
  fun rotateKeyAndVerify(
    persona: String,
    samplePhrase: String,
    onSuccess: () -> Unit = {},
    onFailure: (String) -> Unit = {},
  ) {
    val enrollment = (voiceEnrollmentState.value as? CloudUiState.Success)?.data
    if (enrollment == null || enrollment.sampleHashes.isEmpty()) {
      val msg = "Key Rotation-এর আগে সিঙ্ক করা ভয়েস এনরোলমেন্ট পাওয়া যায়নি।"
      _biometricStatus.value = msg
      onFailure(msg)
      return
    }
    if (samplePhrase.trim().length < 3) {
      val msg = "কমপক্ষে ৩ অক্ষরের এনরোল করা ফ্রেজ বলুন বা লিখুন।"
      _biometricStatus.value = msg
      onFailure(msg)
      return
    }

    val matched =
      com.example.multiagent.voice.VoiceBiometricLinker.verifySampleMatch(
        userId = currentUserId,
        persona = persona,
        saltHex = enrollment.saltHex,
        rawSample = samplePhrase,
        storedHashes = enrollment.sampleHashes,
      )
    if (!matched) {
      val msg = "ফ্রেজ মেলেনি — Key Rotation করা হয়নি। সঠিক ভয়েস ফ্রেজ দিয়ে আবার চেষ্টা করুন।"
      _biometricStatus.value = msg
      onFailure(msg)
      return
    }

    val rotatedPayload =
      VoiceVerificationPayload(
        verified = true,
        persona = persona,
        sampleCountSnapshot = enrollment.sampleCount.toInt(),
        lastVerifiedAtMs = System.currentTimeMillis(),
        consecutiveFailures = 0,
        lockoutUntilMs = 0L,
      )
    viewModelScope.launch {
      _isSyncing.value = true
      val syncRes = pushEncryptedVerificationPayload(rotatedPayload)
      _isSyncing.value = false
      syncRes
        .onSuccess { doc ->
          _biometricStatus.value =
            "Key Rotation ও যাচাই সফল: নতুন ডিভাইসের কী দিয়ে AES-256-GCM স্টেট আপডেট হয়েছে (rev #${doc.syncRevision})।"
          _syncMessage.value = "ভয়েস এনক্রিপশন কী রোটেট হয়েছে"
          onSuccess()
        }
        .onFailure { e ->
          val msg = "Key Rotation ব্যর্থ: ${e.localizedMessage ?: "Error"}"
          _biometricStatus.value = msg
          onFailure(msg)
        }
    }
  }

  fun revokeVoiceEnrollment(onCleared: () -> Unit = {}) {
    viewModelScope.launch {
      _isSyncing.value = true
      val result = repository.clearVoiceEnrollmentAndVerification(currentUserId)
      _isSyncing.value = false
      result
        .onSuccess {
          _biometricStatus.value = "ভয়েস বায়োমেট্রিক ও এনক্রিপ্টেড ভেরিফিকেশন স্টেট মুছে ফেলা হয়েছে।"
          _syncMessage.value = "ভয়েস লক রিসেট হয়েছে"
          onCleared()
        }
        .onFailure { e ->
          _biometricStatus.value = "রিসেট ব্যর্থ: ${e.localizedMessage ?: "Error"}"
        }
    }
  }

  private val _olderNotes = MutableStateFlow<List<UserNoteDoc>>(emptyList())
  val olderNotes: StateFlow<List<UserNoteDoc>> = _olderNotes.asStateFlow()

  private val _isLoadingOlderNotes = MutableStateFlow(false)
  val isLoadingOlderNotes: StateFlow<Boolean> = _isLoadingOlderNotes.asStateFlow()

  private val _hasMoreNotes = MutableStateFlow(true)
  val hasMoreNotes: StateFlow<Boolean> = _hasMoreNotes.asStateFlow()

  fun loadOlderNotes() {
    if (_isLoadingOlderNotes.value) return
    val currentLive = (notesState.value as? CloudUiState.Success)?.data.orEmpty()
    val combined = currentLive + _olderNotes.value
    val oldestTimestamp = combined.mapNotNull { it.createdAt }.minByOrNull { it.toDate().time }
    if (oldestTimestamp == null) {
      _hasMoreNotes.value = false
      return
    }
    viewModelScope.launch {
      _isLoadingOlderNotes.value = true
      val res = repository.loadOlderNotes(currentUserId, oldestTimestamp, UserCloudRepository.NOTES_PAGE_SIZE)
      _isLoadingOlderNotes.value = false
      res
        .onSuccess { page ->
          if (page.isEmpty()) {
            _hasMoreNotes.value = false
          } else {
            val existingIds = combined.map { it.id }.toSet()
            val fresh = page.filter { it.id.isNotBlank() && it.id !in existingIds }
            _olderNotes.value = _olderNotes.value + fresh
            _hasMoreNotes.value = page.size >= UserCloudRepository.NOTES_PAGE_SIZE
          }
        }
        .onFailure { e ->
          _syncMessage.value = "পুরোনো নোট লোড ব্যর্থ: ${e.localizedMessage ?: "Error"}"
        }
    }
  }

  val auditEventsState: StateFlow<CloudUiState<List<AuditEventDoc>>> =
    repository
      .observeAuditEvents(currentUserId)
      .map<List<AuditEventDoc>, CloudUiState<List<AuditEventDoc>>> { CloudUiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing audit events", rootError)
        emit(CloudUiState.Error(rootError.message ?: "Failed to load audit history"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudUiState.Loading,
      )

  /**
   * Persists only high-risk or security-gate events to Firestore (never noisy info chat logs).
   */
  fun recordHighRiskAuditEvent(
    rawLine: String,
  ) {
    val classified = com.example.multiagent.ui.LiveAuditClassifier.classify(rawLine)
    val shouldPersist =
      classified.riskLevel == com.example.multiagent.ui.AuditRiskLevel.HIGH_RISK ||
        classified.gateStatus != com.example.multiagent.ui.SecurityGateStatus.INFO
    if (!shouldPersist) return
    val riskWire =
      if (classified.riskLevel == com.example.multiagent.ui.AuditRiskLevel.MEDIUM_RISK) "MEDIUM_RISK"
      else "HIGH_RISK"
    val gateWire =
      when (classified.gateStatus) {
        com.example.multiagent.ui.SecurityGateStatus.INFO -> "ALLOWED"
        else -> classified.gateStatus.name
      }
    viewModelScope.launch {
      repository.recordAuditEvent(
        userId = currentUserId,
        riskLevel = riskWire,
        gateStatus = gateWire,
        category = classified.categoryLabel,
        summary = classified.rawText,
      )
    }
  }

  private companion object {
    const val TAG = "CloudSyncVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
