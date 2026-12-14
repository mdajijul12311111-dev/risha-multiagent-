package com.example.multiagent.control

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandControllerTest {

  @Test
  fun loopAndKillGuard_enforcesScrollCapWithinWindowAndResetsAfterWindow() {
    val guard = LoopAndKillGuard(maxScrollSteps = 3, windowMillis = 10_000L)

    assertTrue(guard.canScrollNow(nowMs = 1_000L))
    assertTrue(guard.canScrollNow(nowMs = 2_000L))
    assertTrue(guard.canScrollNow(nowMs = 3_000L))
    assertFalse(guard.canScrollNow(nowMs = 4_000L))

    // After 10s window expires for first timestamp
    assertTrue(guard.canScrollNow(nowMs = 12_000L))
  }

  @Test
  fun loopAndKillGuard_blocksScrollWhenKillSwitchTrippedUntilReset() {
    val guard = LoopAndKillGuard(maxScrollSteps = 5, windowMillis = 15_000L)
    assertTrue(guard.canScrollNow(nowMs = 1_000L))

    guard.tripKillSwitch()
    assertTrue(guard.isStopped)
    assertFalse(guard.canScrollNow(nowMs = 2_000L))

    guard.resetKillSwitch()
    assertFalse(guard.isStopped)
    assertTrue(guard.canScrollNow(nowMs = 3_000L))
  }
}
