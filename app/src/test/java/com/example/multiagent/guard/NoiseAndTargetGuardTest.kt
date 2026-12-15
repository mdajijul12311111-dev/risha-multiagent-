package com.example.multiagent.guard

import com.example.multiagent.step1.Step1Command
import com.example.multiagent.step1.Step1Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoiseAndTargetGuardTest {

  @Test
  fun verify_handlesKillSwitchLowConfidenceAndKilledState() {
    val kill = NoiseAndTargetGuard.verify(Step1Command(Step1Intent.KILL_SWITCH), isSystemKilled = true)
    assertTrue(kill is CommandSafetyVerdict.KilledImmediately)

    val blocked =
      NoiseAndTargetGuard.verify(
        Step1Command(Step1Intent.OPEN_APP, target = "YouTube"),
        isSystemKilled = true,
      )
    assertTrue(blocked is CommandSafetyVerdict.RejectedNoiseOrIncomplete)

    val resume =
      NoiseAndTargetGuard.verify(Step1Command(Step1Intent.RESUME), isSystemKilled = true)
    assertTrue(resume is CommandSafetyVerdict.SafeToRun)

    val lowConf =
      NoiseAndTargetGuard.verify(
        Step1Command(Step1Intent.OPEN_APP, target = "YouTube"),
        confidenceScore = 0.22f,
      )
    assertTrue(lowConf is CommandSafetyVerdict.RejectedNoiseOrIncomplete)
  }

  @Test
  fun verify_rejectsIncompleteTargetsAndAllowsValidCommands() {
    assertTrue(
      NoiseAndTargetGuard.verify(Step1Command(Step1Intent.OPEN_APP, target = "x"))
        is CommandSafetyVerdict.RejectedNoiseOrIncomplete
    )
    assertTrue(
      NoiseAndTargetGuard.verify(Step1Command(Step1Intent.CLICK_TARGET, target = ""))
        is CommandSafetyVerdict.RejectedNoiseOrIncomplete
    )
    assertTrue(
      NoiseAndTargetGuard.verify(Step1Command(Step1Intent.TYPE_TEXT, value = "   "))
        is CommandSafetyVerdict.RejectedNoiseOrIncomplete
    )

    val ok = NoiseAndTargetGuard.verify(Step1Command(Step1Intent.OPEN_APP, target = "YouTube"))
    assertTrue(ok is CommandSafetyVerdict.SafeToRun)
    assertEquals("YouTube", (ok as CommandSafetyVerdict.SafeToRun).command.target)
  }

  @Test
  fun wrapRiskyCallOrMessage_requiresValidRecipientAndReturnsConfirmation() {
    val invalid = NoiseAndTargetGuard.wrapRiskyCallOrMessage(isCall = true, recipient = "a")
    assertTrue(invalid is CommandSafetyVerdict.RejectedNoiseOrIncomplete)

    val callConfirm = NoiseAndTargetGuard.wrapRiskyCallOrMessage(isCall = true, recipient = "আম্মু")
    assertTrue(callConfirm is CommandSafetyVerdict.NeedsConfirmation)
    assertTrue((callConfirm as CommandSafetyVerdict.NeedsConfirmation).summaryBn.contains("আম্মু"))

    val msgConfirm =
      NoiseAndTargetGuard.wrapRiskyCallOrMessage(
        isCall = false,
        recipient = "রহিম",
        messageBody = "আমি আসছি",
      )
    assertTrue(msgConfirm is CommandSafetyVerdict.NeedsConfirmation)
    assertTrue((msgConfirm as CommandSafetyVerdict.NeedsConfirmation).summaryBn.contains("আমি আসছি"))
  }
}
