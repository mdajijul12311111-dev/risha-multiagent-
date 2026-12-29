package com.example.multiagent.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OptionConsolidatorTest {

  @Test
  fun resolve_mapsCoreActionsAndElenaEthanAliases() {
    assertEquals(CanonicalOption.KILL_SWITCH, OptionConsolidator.resolve(" STOP "))
    assertEquals(CanonicalOption.KILL_SWITCH, OptionConsolidator.resolve("সব বন্ধ"))
    assertEquals(CanonicalOption.LISTEN, OptionConsolidator.resolve("mic"))
    assertEquals(CanonicalOption.CONFIRM_ACTION, OptionConsolidator.resolve("কনফার্ম"))
    assertEquals(CanonicalOption.VOICE_VERIFY_STATUS, OptionConsolidator.resolve("enroll"))
    assertEquals(CanonicalOption.SCAN_DEVICE, OptionConsolidator.resolve("স্ক্যান"))

    assertEquals(CanonicalOption.PERSONA_ELENA, OptionConsolidator.resolve("Elena"))
    assertEquals(CanonicalOption.PERSONA_ELENA, OptionConsolidator.resolve("এলেনা"))
    assertEquals(CanonicalOption.PERSONA_ELENA, OptionConsolidator.resolve("risha"))
    assertEquals(CanonicalOption.PERSONA_ETHAN, OptionConsolidator.resolve("ETHAN"))
    assertEquals(CanonicalOption.PERSONA_ETHAN, OptionConsolidator.resolve("ইথান"))
    assertEquals(CanonicalOption.PERSONA_ETHAN, OptionConsolidator.resolve("রিহাদ"))

    assertNull(OptionConsolidator.resolve("unknown_option"))
  }

  @Test
  fun labelBn_returnsElenaAndEthanDisplayNames() {
    assertEquals("Elena", OptionConsolidator.labelBn(CanonicalOption.PERSONA_ELENA))
    assertEquals("Ethan", OptionConsolidator.labelBn(CanonicalOption.PERSONA_ETHAN))
    assertEquals("Kill Switch", OptionConsolidator.labelBn(CanonicalOption.KILL_SWITCH))
    assertEquals("gemini-live-female-natural", AssistantPersona.ELENA.voiceModelId)
    assertEquals("gemini-live-male-natural", AssistantPersona.ETHAN.voiceModelId)
  }
}
