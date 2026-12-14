package com.example.multiagent.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhaseOneActionExecutorTest {

  @Test
  fun coreSafetyGuard_blocksActionsWhenKillSwitchActiveUntilDeactivated() {
    val guard = CoreSafetyGuard(maxActionsPerMinute = 5, maxScrollPerWindow = 3)
    val req = PhaseActionRequest(PhaseActionType.OPEN_APP, target = "android.settings", summaryBn = "Settings")

    assertTrue(guard.check(req, nowMs = 1_000L) is ActionOutcome.Success)

    guard.activateKillSwitch()
    assertTrue(guard.isKillSwitchActive)
    assertTrue(guard.check(req, nowMs = 2_000L) is ActionOutcome.Rejected)

    guard.deactivateKillSwitch()
    assertFalse(guard.isKillSwitchActive)
    assertTrue(guard.check(req, nowMs = 3_000L) is ActionOutcome.Success)
  }

  @Test
  fun coreSafetyGuard_enforcesScrollLoopCapAndConfirmationRequirement() {
    val guard = CoreSafetyGuard(maxActionsPerMinute = 10, maxScrollPerWindow = 2, scrollWindowMs = 10_000L)
    val scrollReq = PhaseActionRequest(PhaseActionType.SCROLL_UP, summaryBn = "Scroll up")

    assertTrue(guard.check(scrollReq, nowMs = 1_000L) is ActionOutcome.Success)
    assertTrue(guard.check(scrollReq, nowMs = 2_000L) is ActionOutcome.Success)
    assertTrue(guard.check(scrollReq, nowMs = 3_000L) is ActionOutcome.Rejected)

    val dialReq =
      PhaseActionRequest(
        type = PhaseActionType.DIAL_CALL,
        target = "+8801711223344",
        requiresConfirmation = true,
        summaryBn = "কল",
      )
    assertTrue(guard.check(dialReq, alreadyConfirmed = false, nowMs = 4_000L) is ActionOutcome.NeedsConfirmation)
    assertTrue(guard.check(dialReq, alreadyConfirmed = true, nowMs = 5_000L) is ActionOutcome.Success)
  }
}
