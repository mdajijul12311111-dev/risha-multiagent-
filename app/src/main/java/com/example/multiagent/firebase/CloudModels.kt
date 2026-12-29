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
  val voiceLockTtlMinutes: Long = 15L,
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

@Keep
@IgnoreExtraProperties
data class VoiceEnrollmentDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val persona: String = "FEMALE",
  val saltHex: String = "",
  val sampleHashes: List<String> = emptyList(),
  val sampleCount: Long = 0L,
  val linkedToSession: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VoiceVerificationStateDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val schemaVersion: Long = 1L,
  val keyId: String = "",
  val algorithm: String = "AES-256-GCM",
  val ivBase64: String = "",
  val ciphertextBase64: String = "",
  val aadDigestHex: String = "",
  val payloadState: String = "ACTIVE",
  val syncRevision: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toEnvelope(): com.example.multiagent.voice.EncryptedVerificationEnvelope =
    com.example.multiagent.voice.EncryptedVerificationEnvelope(
      userId = userId,
      schemaVersion = schemaVersion,
      keyId = keyId,
      algorithm = algorithm,
      ivBase64 = ivBase64,
      ciphertextBase64 = ciphertextBase64,
      aadDigestHex = aadDigestHex,
      payloadState = payloadState,
    )
}

@Keep
@IgnoreExtraProperties
data class AuditEventDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val riskLevel: String = "HIGH_RISK",
  val gateStatus: String = "BLOCKED",
  val category: String = "",
  val summary: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)


