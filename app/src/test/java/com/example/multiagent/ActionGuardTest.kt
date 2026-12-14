package com.example.multiagent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionGuardTest {

  @Test
  fun `kill switch blocks navigation actions but allows STOP`() {
    var now = 1_000L
    val guard = ActionGuard(clockMs = { now })

    guard.engageKillSwitch("test")
    val backDecision = guard.evaluate(SafeAction.BACK, "com.example.browser")
    assertTrue(backDecision is GuardDecision.Denied)
    assertEquals(GuardRule.KILL_SWITCH, (backDecision as GuardDecision.Denied).rule)

    val stopDecision = guard.evaluate(SafeAction.STOP, "com.example.browser")
    assertTrue(stopDecision is GuardDecision.Allowed)
  }

  @Test
  fun `blocked package rejects action`() {
    var now = 1_000L
    val guard = ActionGuard(clockMs = { now })

    val decision = guard.evaluate(SafeAction.HOME, "com.android.vending")
    assertTrue(decision is GuardDecision.Denied)
    assertEquals(GuardRule.BLOCKED_PACKAGE, (decision as GuardDecision.Denied).rule)
  }

  @Test
  fun `repeat loop guard blocks excessive consecutive identical actions`() {
    var now = 1_000L
    val guard = ActionGuard(clockMs = { now }, maxActionsInWindow = 10, maxConsecutiveRepeats = 3)

    repeat(3) {
      now += 1_000L
      val decision = guard.evaluate(SafeAction.BACK, "com.example.app")
      assertTrue(decision is GuardDecision.Allowed)
    }

    now += 1_000L
    val fourth = guard.evaluate(SafeAction.BACK, "com.example.app")
    assertTrue(fourth is GuardDecision.Denied)
    assertEquals(GuardRule.REPEAT_LOOP, (fourth as GuardDecision.Denied).rule)
  }

  @Test
  fun `session action limit blocks once maxActionsPerSession is reached`() {
    var now = 1_000L
    val guard = ActionGuard(clockMs = { now }, maxActionsPerSession = 2, maxActionsInWindow = 10)

    assertTrue(guard.evaluate(SafeAction.BACK, "com.example.app") is GuardDecision.Allowed)
    now += 1_000L
    assertTrue(guard.evaluate(SafeAction.HOME, "com.example.app") is GuardDecision.Allowed)
    now += 1_000L
    val third = guard.evaluate(SafeAction.NOTIFICATIONS, "com.example.app")
    assertTrue(third is GuardDecision.Denied)
    assertEquals(GuardRule.SESSION_LIMIT, (third as GuardDecision.Denied).rule)

    guard.resetKillSwitch()
    now += 1_000L
    assertTrue(guard.evaluate(SafeAction.BACK, "com.example.app") is GuardDecision.Allowed)
  }
}
