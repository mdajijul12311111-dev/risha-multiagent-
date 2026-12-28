package com.example.multiagent.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SafeVoiceExecutorTest {

  @Test
  fun killSwitch_alwaysBypassesAndClearsPending() {
    val executor = SafeVoiceExecutor()
    assertEquals(
      ExecutionOutcome.PENDING_CONFIRMATION,
      executor.submit("call mom", 0.95f, isLiveSpeech = true, isHangoutMode = false, ActionRisk.HIGH, "c1"),
    )
    assertNotNull(executor.getPendingCommand())

    assertEquals(
      ExecutionOutcome.EXECUTED,
      executor.submit("সব বন্ধ করো!", 0.1f, isLiveSpeech = false, isHangoutMode = true, ActionRisk.HIGH, "c2"),
    )
    assertNull(executor.getPendingCommand())
  }

  @Test
  fun hangoutMode_blocksMediumAndHighRiskButAllowsLow() {
    val executor = SafeVoiceExecutor()
    assertEquals(
      ExecutionOutcome.BLOCKED_BY_MODE,
      executor.submit("save note", 0.99f, isLiveSpeech = true, isHangoutMode = true, ActionRisk.MEDIUM, "c1"),
    )
    assertEquals(
      ExecutionOutcome.BLOCKED_BY_MODE,
      executor.submit("open settings", 0.99f, isLiveSpeech = true, isHangoutMode = true, ActionRisk.HIGH, "c2"),
    )
    assertEquals(
      ExecutionOutcome.EXECUTED,
      executor.submit("kemon acho", 0.90f, isLiveSpeech = true, isHangoutMode = true, ActionRisk.LOW, "c3"),
    )
  }

  @Test
  fun failClosed_blocksNonLiveLowScoreAndNaN() {
    val executor = SafeVoiceExecutor()
    assertEquals(
      ExecutionOutcome.BLOCKED_UNVERIFIED,
      executor.submit("save note", 0.99f, isLiveSpeech = false, isHangoutMode = false, ActionRisk.MEDIUM, "c1"),
    )
    assertEquals(
      ExecutionOutcome.BLOCKED_UNVERIFIED,
      executor.submit("save note", 0.50f, isLiveSpeech = true, isHangoutMode = false, ActionRisk.LOW, "c2"),
    )
    assertEquals(
      ExecutionOutcome.BLOCKED_UNVERIFIED,
      executor.submit("save note", Float.NaN, isLiveSpeech = true, isHangoutMode = false, ActionRisk.LOW, "c3"),
    )
  }

  @Test
  fun confirmationGating_highRiskAndBorderlineMediumRequireConfirm() {
    val executor = SafeVoiceExecutor()
    assertEquals(
      ExecutionOutcome.PENDING_CONFIRMATION,
      executor.submit("Call   Mom!", 0.99f, isLiveSpeech = true, isHangoutMode = false, ActionRisk.HIGH, "h1"),
    )
    assertNull(executor.confirmPending("wrong_id"))
    val confirmed = executor.confirmPending("h1")
    assertNotNull(confirmed)
    assertEquals("call mom", confirmed?.intent)
    assertNull(executor.getPendingCommand())

    assertEquals(
      ExecutionOutcome.PENDING_CONFIRMATION,
      executor.submit("Draft Email", 0.75f, isLiveSpeech = true, isHangoutMode = false, ActionRisk.MEDIUM, "m1"),
    )
    executor.clearPending()
    assertNull(executor.getPendingCommand())

    assertEquals(
      ExecutionOutcome.EXECUTED,
      executor.submit("Draft Email", 0.90f, isLiveSpeech = true, isHangoutMode = false, ActionRisk.MEDIUM, "m2"),
    )
  }
}
