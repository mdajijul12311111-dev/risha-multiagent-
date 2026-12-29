package com.example.multiagent.firebase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSettingsSyncHelperTest {

  private fun baseSnapshot(): SettingsSnapshot =
    SettingsSnapshot(
      persona = "FEMALE",
      voiceSpeed = 1.0f,
      ambienceMode = "OFF",
      assistantMode = "COMMAND_ONLY",
      ttsProxyUrl = "",
      commandTimeoutSec = 6,
      hangoutTimeoutSec = 180,
      liveCallTimeoutSec = 600,
      mediumTrustThreshold = 0.68f,
      highTrustThreshold = 0.85f,
      voiceLockTtlMinutes = 15,
      darkTheme = true,
      languageTag = "bn-BD",
      displayName = "",
      birthday = "",
      favoriteFood = "",
      memoryNote = "",
    )

  @Test
  fun sanitizeRemoteDoc_rejectsHttpProxyClampsBoundsAndFixesInvalidTtl() {
    val doc =
      UserSettingsDoc(
        persona = "INVALID",
        voiceSpeed = 2.5,
        ttsProxyUrl = "http://insecure.example.com/tts",
        commandTimeoutSec = 1L,
        hangoutTimeoutSec = 9999L,
        liveCallTimeoutSec = 5L,
        mediumTrustThreshold = 0.88,
        highTrustThreshold = 0.89,
        voiceLockTtlMinutes = 12L,
        languageTag = "  ",
      )

    val clean = CloudSettingsSyncHelper.sanitizeRemoteDoc(doc)
    assertEquals("FEMALE", clean.persona)
    assertEquals(1.2f, clean.voiceSpeed, 0.001f)
    assertEquals("", clean.ttsProxyUrl)
    assertEquals(3, clean.commandTimeoutSec)
    assertEquals(600, clean.hangoutTimeoutSec)
    assertEquals(60, clean.liveCallTimeoutSec)
    assertTrue(clean.highTrustThreshold - clean.mediumTrustThreshold >= 0.049f)
    assertEquals(15, clean.voiceLockTtlMinutes)
    assertEquals("bn-BD", clean.languageTag)
  }

  @Test
  fun evaluateRestore_returnsNullWhenLocalMatchesRemote() {
    val local = baseSnapshot()
    val remote = local.toUserSettingsDoc("uid_1")
    assertNull(CloudSettingsSyncHelper.evaluateRestore(local, remote))
  }

  @Test
  fun evaluateRestore_capturesPreviousAndReportsChangedFieldsIncludingVoiceLockTtl() {
    val local = baseSnapshot()
    val remote =
      local
        .copy(
          persona = "MALE",
          voiceLockTtlMinutes = 0,
          darkTheme = false,
          displayName = "Aziz",
        )
        .toUserSettingsDoc("uid_1")

    val result = CloudSettingsSyncHelper.evaluateRestore(local, remote)
    assertNotNull(result)
    assertEquals("FEMALE", result?.previous?.persona)
    assertEquals(15, result?.previous?.voiceLockTtlMinutes)
    assertEquals("MALE", result?.restored?.persona)
    assertEquals(0, result?.restored?.voiceLockTtlMinutes)
    val labels = result?.changedLabelsBn.orEmpty()
    assertTrue(labels.contains("Persona"))
    assertTrue(labels.contains("Voice Lock (প্রতিবার)"))
    assertTrue(labels.contains("Theme"))
    assertTrue(labels.contains("Memory"))
    assertTrue(CloudSettingsSyncHelper.formatSummaryText(labels).contains("ক্লাউড সেটিংস"))
  }
}
