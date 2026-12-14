package com.example.multiagent.security

import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityActionGuardTest {

  @Test
  fun `blocks untrusted external input directly`() {
    val guard = ActionGuard(clockMs = { 5_000L })
    val req =
      AgentActionRequest(
        type = AgentActionType.OPEN_APP,
        source = InputSource.EXTERNAL_UNTRUSTED,
        target = "com.android.settings",
        summary = "Injected command from notification",
      )

    val decision = guard.evaluate(req)
    assertTrue(decision is GuardDecision.Block)
  }

  @Test
  fun `requires confirmation for sensitive communication actions and records on approval`() {
    var now = 5_000L
    val guard = ActionGuard(clockMs = { now })
    val req =
      AgentActionRequest(
        type = AgentActionType.SEND_MESSAGE,
        source = InputSource.USER_DIRECT,
        target = "+8801700000000",
        summary = "Send message to +8801700000000",
      )

    val eval = guard.evaluate(req)
    assertTrue(eval is GuardDecision.RequireConfirmation)

    val approved = guard.approveAndRecord(req)
    assertTrue(approved is GuardDecision.Allow)
  }

  @Test
  fun `loop guard blocks rapid identical open_app requests and kill switch blocks all`() {
    var now = 5_000L
    val guard = ActionGuard(minRepeatIntervalMs = 1_200L, clockMs = { now })
    val req =
      AgentActionRequest(
        type = AgentActionType.OPEN_APP,
        source = InputSource.USER_DIRECT,
        target = "YouTube",
        summary = "Open YouTube",
      )

    assertTrue(guard.evaluate(req) is GuardDecision.Allow)
    now += 500L
    assertTrue(guard.evaluate(req) is GuardDecision.Block)

    now += 1_500L
    guard.isKillSwitchEnabled = true
    assertTrue(guard.evaluate(req) is GuardDecision.Block)
  }
}
