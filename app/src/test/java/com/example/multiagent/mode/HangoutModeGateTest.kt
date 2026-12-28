package com.example.multiagent.mode

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HangoutModeGateTest {

  @Test
  fun policyFor_commandOnly_allowsActionsAndCapsOneSentence() {
    val policy = HangoutModeGate.policyFor(AssistantMode.COMMAND_ONLY)
    assertTrue(policy.allowDeviceActions)
    assertEquals(1, policy.maxReplySentences)
    assertFalse(policy.persistMemory)
  }

  @Test
  fun policyFor_hangoutChat_blocksActionsAndAllowsThreeSentences() {
    val policy = HangoutModeGate.policyFor(AssistantMode.HANGOUT_CHAT)
    assertFalse(policy.allowDeviceActions)
    assertEquals(3, policy.maxReplySentences)
    assertFalse(policy.persistMemory)
  }

  @Test
  fun trimToMaxSentences_respectsBanglaAndEnglishDelimiters() {
    val sample = "একটি বাক্য। দ্বিতীয় বাক্য। তৃতীয় বাক্য। চতুর্থ বাক্য।"
    assertEquals("একটি বাক্য।", HangoutModeGate.trimToMaxSentences(sample, 1))
    assertEquals("একটি বাক্য। দ্বিতীয় বাক্য। তৃতীয় বাক্য।", HangoutModeGate.trimToMaxSentences(sample, 3))

    val en = "First sentence. Second sentence! Third sentence? Fourth sentence."
    assertEquals("First sentence.", HangoutModeGate.trimToMaxSentences(en, 1))
    assertEquals("First sentence. Second sentence! Third sentence?", HangoutModeGate.trimToMaxSentences(en, 3))
  }
}
