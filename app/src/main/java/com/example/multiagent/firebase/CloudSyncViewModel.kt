package com.example.multiagent.firebase

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.multiagent.settings.AppPreferences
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

class CloudSyncViewModel(
  private val repository: UserCloudRepository,
  val currentUserId: String,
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
    viewModelScope.launch {
      _isSyncing.value = true
      val result = repository.saveSettings(currentUserId, doc)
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
    val matched = currentNotes.firstOrNull { it.content.trim() == content.trim() } ?: return
    viewModelScope.launch {
      _isSyncing.value = true
      val result = repository.deleteNote(currentUserId, matched.id)
      _isSyncing.value = false
      result
        .onSuccess { _syncMessage.value = "নোট ক্লাউড থেকে মুছে ফেলা হয়েছে" }
        .onFailure { e -> _syncMessage.value = "নোট ডিলিট ব্যর্থ: ${e.localizedMessage ?: "Error"}" }
    }
  }

  private companion object {
    const val TAG = "CloudSyncVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
