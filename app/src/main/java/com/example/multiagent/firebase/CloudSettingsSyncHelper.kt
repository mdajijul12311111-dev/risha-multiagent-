package com.example.multiagent.firebase

import com.example.multiagent.settings.AppPreferences
import com.example.multiagent.voice.VoiceLockTtlOption

/**
 * Pure snapshot representing synced user preferences applied locally and reversible on Undo.
 */
data class SettingsSnapshot(
  val persona: String,
  val voiceSpeed: Float,
  val ambienceMode: String,
  val assistantMode: String,
  val ttsProxyUrl: String,
  val commandTimeoutSec: Int,
  val hangoutTimeoutSec: Int,
  val liveCallTimeoutSec: Int,
  val mediumTrustThreshold: Float,
  val highTrustThreshold: Float,
  val voiceLockTtlMinutes: Int,
  val darkTheme: Boolean,
  val languageTag: String,
  val displayName: String,
  val birthday: String,
  val favoriteFood: String,
  val memoryNote: String,
) {
  fun toUserSettingsDoc(userId: String): UserSettingsDoc =
    UserSettingsDoc(
      userId = userId,
      persona = persona,
      voiceSpeed = voiceSpeed.toDouble(),
      ambienceMode = ambienceMode,
      assistantMode = assistantMode,
      ttsProxyUrl = ttsProxyUrl,
      commandTimeoutSec = commandTimeoutSec.toLong(),
      hangoutTimeoutSec = hangoutTimeoutSec.toLong(),
      liveCallTimeoutSec = liveCallTimeoutSec.toLong(),
      mediumTrustThreshold = mediumTrustThreshold.toDouble(),
      highTrustThreshold = highTrustThreshold.toDouble(),
      voiceLockTtlMinutes = voiceLockTtlMinutes.toLong(),
      darkTheme = darkTheme,
      languageTag = languageTag,
      displayName = displayName.takeIf { it.isNotBlank() },
      birthday = birthday.takeIf { it.isNotBlank() },
      favoriteFood = favoriteFood.takeIf { it.isNotBlank() },
      memoryNote = memoryNote.takeIf { it.isNotBlank() },
    )
}

data class SettingsRestoreResult(
  val previous: SettingsSnapshot,
  val restored: SettingsSnapshot,
  val changedLabelsBn: List<String>,
)

/**
 * Pure helper for safely normalizing, diffing, and describing cross-device settings restoration.
 */
object CloudSettingsSyncHelper {

  fun sanitizeRemoteDoc(doc: UserSettingsDoc): SettingsSnapshot {
    val persona = if (doc.persona == "MALE") "MALE" else "FEMALE"
    val voiceSpeed = doc.voiceSpeed.toFloat().coerceIn(0.9f, 1.2f)
    val ambienceMode = doc.ambienceMode.trim().ifBlank { "OFF" }.take(32)
    val assistantMode = doc.assistantMode.trim().ifBlank { "COMMAND_ONLY" }.take(32)
    val ttsProxyUrl =
      doc.ttsProxyUrl.trim().take(500).let { if (it.startsWith("https://")) it else "" }
    val commandTimeout = doc.commandTimeoutSec.toInt().coerceIn(3, 30)
    val hangoutTimeout = doc.hangoutTimeoutSec.toInt().coerceIn(30, 600)
    val liveCallTimeout = doc.liveCallTimeoutSec.toInt().coerceIn(60, 1800)
    val mediumTrust = doc.mediumTrustThreshold.toFloat().coerceIn(0.50f, 0.90f)
    val highTrust =
      doc.highTrustThreshold
        .toFloat()
        .coerceIn((mediumTrust + 0.05f).coerceAtLeast(0.70f), 0.98f)
    val voiceLockTtl =
      if (doc.voiceLockTtlMinutes.toInt() in AppPreferences.ALLOWED_VOICE_LOCK_TTL_MINUTES) {
        doc.voiceLockTtlMinutes.toInt()
      } else {
        AppPreferences.DEFAULT_VOICE_LOCK_TTL_MIN
      }
    val languageTag = doc.languageTag.trim().ifBlank { "bn-BD" }.take(16)

    return SettingsSnapshot(
      persona = persona,
      voiceSpeed = voiceSpeed,
      ambienceMode = ambienceMode,
      assistantMode = assistantMode,
      ttsProxyUrl = ttsProxyUrl,
      commandTimeoutSec = commandTimeout,
      hangoutTimeoutSec = hangoutTimeout,
      liveCallTimeoutSec = liveCallTimeout,
      mediumTrustThreshold = mediumTrust,
      highTrustThreshold = highTrust,
      voiceLockTtlMinutes = voiceLockTtl,
      darkTheme = doc.darkTheme,
      languageTag = languageTag,
      displayName = doc.displayName.orEmpty().trim().take(80),
      birthday = doc.birthday.orEmpty().trim().take(40),
      favoriteFood = doc.favoriteFood.orEmpty().trim().take(80),
      memoryNote = doc.memoryNote.orEmpty().trim().take(400),
    )
  }

  fun changedFieldLabels(local: SettingsSnapshot, remote: SettingsSnapshot): List<String> =
    buildList {
      if (local.persona != remote.persona) add("Persona")
      if (kotlin.math.abs(local.voiceSpeed - remote.voiceSpeed) >= 0.01f) add("Speed")
      if (local.ambienceMode != remote.ambienceMode) add("Ambience")
      if (local.assistantMode != remote.assistantMode) add("Mode")
      if (local.ttsProxyUrl != remote.ttsProxyUrl) add("HTTPS Proxy")
      if (
        local.commandTimeoutSec != remote.commandTimeoutSec ||
          local.hangoutTimeoutSec != remote.hangoutTimeoutSec ||
          local.liveCallTimeoutSec != remote.liveCallTimeoutSec
      ) {
        add("Timeouts")
      }
      if (
        kotlin.math.abs(local.mediumTrustThreshold - remote.mediumTrustThreshold) >= 0.01f ||
          kotlin.math.abs(local.highTrustThreshold - remote.highTrustThreshold) >= 0.01f
      ) {
        add("Thresholds")
      }
      if (local.voiceLockTtlMinutes != remote.voiceLockTtlMinutes) {
        val label =
          if (remote.voiceLockTtlMinutes == 0) "প্রতিবার" else "${remote.voiceLockTtlMinutes}m"
        add("Voice Lock ($label)")
      }
      if (local.darkTheme != remote.darkTheme) add("Theme")
      if (local.languageTag != remote.languageTag) add("Language")
      if (
        local.displayName != remote.displayName ||
          local.birthday != remote.birthday ||
          local.favoriteFood != remote.favoriteFood ||
          local.memoryNote != remote.memoryNote
      ) {
        add("Memory")
      }
    }

  fun evaluateRestore(
    local: SettingsSnapshot,
    remoteDoc: UserSettingsDoc,
  ): SettingsRestoreResult? {
    val sanitized = sanitizeRemoteDoc(remoteDoc)
    val diffs = changedFieldLabels(local, sanitized)
    if (diffs.isEmpty()) return null
    return SettingsRestoreResult(
      previous = local,
      restored = sanitized,
      changedLabelsBn = diffs,
    )
  }

  fun formatSummaryText(changedLabels: List<String>): String {
    val preview = changedLabels.take(4).joinToString(", ")
    val extra = if (changedLabels.size > 4) " +${changedLabels.size - 4}" else ""
    return "ক্লাউড সেটিংস স্বয়ংক্রিয়ভাবে রিস্টোর হয়েছে: $preview$extra"
  }

  fun formatTtlLabel(minutes: Int): String = VoiceLockTtlOption.fromMinutes(minutes).labelBn
}
