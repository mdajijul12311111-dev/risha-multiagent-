package com.example.multiagent.ui

import com.example.multiagent.voice.ActionRisk
import com.example.multiagent.voice.ExecutionOutcome
import org.junit.Assert.assertEquals
import org.junit.Test

class ThresholdBoundarySimulatorTest {

  @Test
  fun belowMediumTrust_blocksAllRiskLevels() {
    val outcomes =
      ThresholdBoundarySimulator.evaluateAll(
        similarityScore = 0.60f,
        mediumTrust = 0.68f,
        highTrust = 0.85f,
      ).associate { it.risk to it.outcome }

    assertEquals(ExecutionOutcome.BLOCKED_UNVERIFIED, outcomes[ActionRisk.LOW])
    assertEquals(ExecutionOutcome.BLOCKED_UNVERIFIED, outcomes[ActionRisk.MEDIUM])
    assertEquals(ExecutionOutcome.BLOCKED_UNVERIFIED, outcomes[ActionRisk.HIGH])
  }

  @Test
  fun betweenMediumAndHigh_executesLowAndConfirmsMediumAndHigh() {
    val outcomes =
      ThresholdBoundarySimulator.evaluateAll(
        similarityScore = 0.75f,
        mediumTrust = 0.68f,
        highTrust = 0.85f,
      ).associate { it.risk to it.outcome }

    assertEquals(ExecutionOutcome.EXECUTED, outcomes[ActionRisk.LOW])
    assertEquals(ExecutionOutcome.PENDING_CONFIRMATION, outcomes[ActionRisk.MEDIUM])
    assertEquals(ExecutionOutcome.PENDING_CONFIRMATION, outcomes[ActionRisk.HIGH])
  }

  @Test
  fun atOrAboveHigh_executesLowAndMediumButStillConfirmsHigh() {
    val outcomes =
      ThresholdBoundarySimulator.evaluateAll(
        similarityScore = 0.90f,
        mediumTrust = 0.68f,
        highTrust = 0.85f,
      ).associate { it.risk to it.outcome }

    assertEquals(ExecutionOutcome.EXECUTED, outcomes[ActionRisk.LOW])
    assertEquals(ExecutionOutcome.EXECUTED, outcomes[ActionRisk.MEDIUM])
    assertEquals(ExecutionOutcome.PENDING_CONFIRMATION, outcomes[ActionRisk.HIGH])
  }

  @Test
  fun nonFiniteSimilarityScore_failsClosed() {
    assertEquals(
      ExecutionOutcome.BLOCKED_UNVERIFIED,
      ThresholdBoundarySimulator.evaluateRiskOutcome(Float.NaN, ActionRisk.LOW, 0.68f, 0.85f),
    )
    assertEquals(
      ExecutionOutcome.BLOCKED_UNVERIFIED,
      ThresholdBoundarySimulator.evaluateRiskOutcome(Float.POSITIVE_INFINITY, ActionRisk.LOW, 0.68f, 0.85f),
    )
  }

  @Test
  fun snapPercent_clampsAndRoundsToOnePercentSteps() {
    assertEquals(0.73f, ThresholdBoundarySimulator.snapPercent(0.734f, 0.50f, 0.90f), 0.0001f)
    assertEquals(0.50f, ThresholdBoundarySimulator.snapPercent(0.20f, 0.50f, 0.90f), 0.0001f)
    assertEquals(0.90f, ThresholdBoundarySimulator.snapPercent(0.99f, 0.50f, 0.90f), 0.0001f)
  }
}
