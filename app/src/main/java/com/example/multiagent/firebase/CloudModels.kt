package com.example.multiagent.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserSettingsDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val persona: String = "FEMALE",
  val voiceSpeed: Double = 1.0,
  val ambienceMode: String = "OFF",
  val assistantMode: String = "COMMAND_ONLY",
  val ttsProxyUrl: String = "",
  val commandTimeoutSec: Long = 6L,
  val hangoutTimeoutSec: Long = 180L,
  val liveCallTimeoutSec: Long = 600L,
  val mediumTrustThreshold: Double = 0.68,
  val highTrustThreshold: Double = 0.85,
  val darkTheme: Boolean = true,
  val languageTag: String = "bn-BD",
  val displayName: String? = null,
  val birthday: String? = null,
  val favoriteFood: String? = null,
  val memoryNote: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserNoteDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val content: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)
