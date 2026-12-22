package com.example.multiagent.flow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowStageGuardTest {

  @Test
  fun checkBeforeExecution_blocksWhenKillActive() {
    val result =
      FlowStageGuard.checkBeforeExecution(
        isKillActive = true,
        isRiskyAction = false,
        userConfirmed = true,
      )
    assertFalse(result.allowed)
    assertEquals(ExecutionStage.TRIGGER_STANDBY, result.nextStage)
    assertTrue(result.messageBn.contains("Kill Switch"))
  }

  @Test
  fun checkBeforeExecution_blocksUnconfirmedRiskyAction() {
    val result =
      FlowStageGuard.checkBeforeExecution(
        isKillActive = false,
        isRiskyAction = true,
        userConfirmed = false,
      )
    assertFalse(result.allowed)
    assertEquals(ExecutionStage.GUARD_AND_ROUTE, result.nextStage)
    assertTrue(result.messageBn.contains("Confirm"))
  }

  @Test
  fun checkBeforeExecution_allowsSafeOrConfirmedAction() {
    val safe =
      FlowStageGuard.checkBeforeExecution(
        isKillActive = false,
        isRiskyAction = false,
        userConfirmed = false,
      )
    assertTrue(safe.allowed)
    assertEquals(ExecutionStage.ACTION_OR_REPLY, safe.nextStage)

    val confirmed =
      FlowStageGuard.checkBeforeExecution(
        isKillActive = false,
        isRiskyAction = true,
        userConfirmed = true,
      )
    assertTrue(confirmed.allowed)
    assertEquals(ExecutionStage.ACTION_OR_REPLY, confirmed.nextStage)
  }
}
