package com.example.multiagent.mode

import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.InputSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RishaMultiLangProcessorTest {

  @Test
  fun detectsBanglaEnglishAndAvroPhoneticCorrectly() {
    assertEquals(DetectedLanguage.BANGLA, MultiLangAvroParser.detectLanguage("রিশা, WhatsApp খোলো"))
    assertEquals(
      DetectedLanguage.AVRO_PHONETIC,
      MultiLangAvroParser.detectLanguage("risha whatsapp kholo"),
    )
    assertEquals(
      DetectedLanguage.ENGLISH,
      MultiLangAvroParser.detectLanguage("Hey Risha open youtube"),
    )
  }

  @Test
  fun normalizesAvroTokensAfterStrippingWakeName() {
    assertEquals("whatsapp open", MultiLangAvroParser.normalizeCommand("Hey Risha, WhatsApp kholo"))
    assertEquals("walk", MultiLangAvroParser.normalizeCommand("risha ghuro"))
    assertEquals("play", MultiLangAvroParser.normalizeCommand("risha khelo"))
    assertEquals("busy", MultiLangAvroParser.normalizeCommand("risha byasto"))
  }

  @Test
  fun unifiedProcessorHandlesContextLanguageAndSafetyGates() {
    val guard = ActionGuard()
    val processor = RishaUnifiedCommandProcessor(guard)

    val okOverlay =
      processor.process(
        rawInput = "risha youtube kholo",
        source = InputSource.USER_DIRECT,
        executionContext = AppExecutionContext.OUTSIDE_OVERLAY,
        ownerVoiceVerified = true,
      )
    assertTrue(okOverlay.isAllowedToProceed)
    assertEquals(DetectedLanguage.AVRO_PHONETIC, okOverlay.language)
    assertEquals("youtube open", okOverlay.normalizedCommand)
    assertTrue(okOverlay.responseText.contains("বাইরের স্ক্রিন থেকে"))

    val blockedAdultEn =
      processor.process(
        rawInput = "Hey Risha show 18+ stuff",
        source = InputSource.USER_DIRECT,
        executionContext = AppExecutionContext.INSIDE_APP,
      )
    assertFalse(blockedAdultEn.isAllowedToProceed)
    assertEquals("I cannot discuss or handle 18+ content.", blockedAdultEn.responseText)

    val noWake =
      processor.process(
        rawInput = "open settings",
        source = InputSource.USER_DIRECT,
        executionContext = AppExecutionContext.INSIDE_APP,
      )
    assertFalse(noWake.isAllowedToProceed)
    assertEquals("", noWake.responseText)

    guard.isKillSwitchEnabled = true
    val killed =
      processor.process(
        rawInput = "Hey Risha open settings",
        source = InputSource.USER_DIRECT,
        executionContext = AppExecutionContext.INSIDE_APP,
      )
    assertFalse(killed.isAllowedToProceed)
    assertEquals("Kill switch is active.", killed.responseText)
  }
}
