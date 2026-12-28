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
}
