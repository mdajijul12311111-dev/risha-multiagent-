package com.example.multiagent.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TalkSessionPolicyTest {

  @Test
  fun timingFor_returnsExpectedValuesForAllModes() {
    assertEquals(TalkTiming(6, 2, 5), TalkSessionPolicy.timingFor(TalkMode.COMMAND_ONLY))
    assertEquals(TalkTiming(180, 20, 150), TalkSessionPolicy.timingFor(TalkMode.HANGOUT_CHAT))
    assertEquals(TalkTiming(600, 40, 540), TalkSessionPolicy.timingFor(TalkMode.LIVE_CALL))

    TalkMode.entries.forEach { mode ->
      val timing = TalkSessionPolicy.timingFor(mode)
      assertTrue(timing.silencePauseSeconds < timing.maxSessionSeconds)
      assertTrue(timing.softWarningSeconds < timing.maxSessionSeconds)
    }
  }

  @Test
  fun timingWithOverride_scalesProportionallyAndMaintainsBounds() {
    val customCmd = TalkSessionPolicy.timingWithOverride(TalkMode.COMMAND_ONLY, 12)
    assertEquals(12, customCmd.maxSessionSeconds)
    assertTrue(customCmd.silencePauseSeconds in 1 until 12)
    assertTrue(customCmd.softWarningSeconds in 1 until 12)

    val tiny = TalkSessionPolicy.timingWithOverride(TalkMode.LIVE_CALL, 1)
    assertEquals(3, tiny.maxSessionSeconds)
    assertTrue(tiny.silencePauseSeconds < tiny.maxSessionSeconds)
    assertTrue(tiny.softWarningSeconds < tiny.maxSessionSeconds)
  }

  @Test
  fun securityThresholds_normalizeHandlesOrderAndNaN() {
    val ordered = SecurityThresholds.normalize(medium = 0.95f, high = 0.80f)
    assertEquals(0.80f, ordered.highTrust, 0.001f)
    assertEquals(0.75f, ordered.mediumTrust, 0.001f)

    val nanSafe = SecurityThresholds.normalize(medium = Float.NaN, high = Float.POSITIVE_INFINITY)
    assertEquals(0.85f, nanSafe.highTrust, 0.001f)
    assertEquals(0.68f, nanSafe.mediumTrust, 0.001f)
  }
}
