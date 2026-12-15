package com.example.multiagent.step1

import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StepOneActionRunnerTest {

  @Test
  fun parser_identifiesKillResumeAndRecents() {
    assertEquals(StepIntent.KILL_STOP, StepOneCommandParser.parse("থামো").intent)
    assertEquals(StepIntent.KILL_STOP, StepOneCommandParser.parse("cancel all").intent)
    assertEquals(StepIntent.RESUME, StepOneCommandParser.parse("আবার চালু করো").intent)
    assertEquals(StepIntent.RESUME, StepOneCommandParser.parse("resume").intent)
    assertEquals(StepIntent.GLOBAL_RECENTS, StepOneCommandParser.parse("সাম্প্রতিক অ্যাপ").intent)
    assertEquals(StepIntent.GLOBAL_RECENTS, StepOneCommandParser.parse("recents").intent)
  }

  @Test
  fun parser_stripsBengaliVerbsCleanlyForAppClickAndType() {
    val openYt = StepOneCommandParser.parse("ইউটিউব খোলো")
    assertEquals(StepIntent.OPEN_APP, openYt.intent)
    assertEquals("ইউটিউব", openYt.target)

    val openWa = StepOneCommandParser.parse("হোয়াটসঅ্যাপ চালু করো")
    assertEquals(StepIntent.OPEN_APP, openWa.intent)
    assertEquals("হোয়াটসঅ্যাপ", openWa.target)

    val clickBtn = StepOneCommandParser.parse("সাবমিট বাটনে ক্লিক করো")
    assertEquals(StepIntent.CLICK_LABEL, clickBtn.intent)
    assertEquals("সাবমিট", clickBtn.target)

    val typeText = StepOneCommandParser.parse("লিখো শুভ সকাল")
    assertEquals(StepIntent.TYPE_TEXT, typeText.intent)
    assertEquals("শুভ সকাল", typeText.parameter)
  }

  @Test
  fun parser_flagsCallAndMessageWithConfirmation() {
    val callCmd = StepOneCommandParser.parse("01711223344 নম্বরে কল দাও")
    assertEquals(StepIntent.DIAL_CALL, callCmd.intent)
    assertTrue(callCmd.needsConfirmation)
    assertEquals("01711223344", callCmd.target)

    val msgCmd = StepOneCommandParser.parse("রহিম মেসেজ পাঠাও আমি আসছি")
    assertEquals(StepIntent.PREPARE_MESSAGE, msgCmd.intent)
    assertTrue(msgCmd.needsConfirmation)
    assertEquals("রহিম", msgCmd.target)
    assertEquals("আমি আসছি", msgCmd.parameter)
  }

  @Test
  fun guard_enforcesKillSwitchRateLimitAndScrollWindow() {
    val guard = StepOneGuard(maxCommandsPerMinute = 5, maxScrollSteps = 2, scrollWindowMs = 10_000L)
    val scrollCmd = ParsedStepCommand(StepIntent.SCROLL_FORWARD, rawText = "নিচে যাও")

    assertNull(guard.checkAllowance(scrollCmd, nowMs = 1_000L))
    assertNull(guard.checkAllowance(scrollCmd, nowMs = 2_000L))
    assertNotNull(guard.checkAllowance(scrollCmd, nowMs = 3_000L))

    guard.tripKillSwitch()
    assertTrue(guard.isKilled)
    assertNotNull(guard.checkAllowance(ParsedStepCommand(StepIntent.GLOBAL_HOME, rawText = "home"), nowMs = 4_000L))
    assertNull(guard.checkAllowance(ParsedStepCommand(StepIntent.RESUME, rawText = "resume"), nowMs = 4_500L))

    guard.resumeSystem()
    assertFalse(guard.isKilled)
    assertNull(guard.checkAllowance(scrollCmd, nowMs = 15_000L))
  }

  @Test
  fun runner_tripsKillSwitchReturnsConfirmationAndBlocksUnconnectedAccessibility() {
    val guard = StepOneGuard()
    val runner = StepOneActionRunner(ContextWrapper(null), guard) { null }

    val callRes = runner.handleVoiceCommand("01711223344 কল দাও")
    assertTrue(callRes is StepExecutionResult.AwaitingConfirmation)

    val killRes = runner.handleVoiceCommand("সব বন্ধ")
    assertTrue(killRes is StepExecutionResult.Executed)
    assertTrue(guard.isKilled)

    val blockedRes = runner.handleVoiceCommand("recents")
    assertTrue(blockedRes is StepExecutionResult.Blocked)

    val confirmWhileKilled = runner.confirmAndExecute((callRes as StepExecutionResult.AwaitingConfirmation).command)
    assertTrue(confirmWhileKilled is StepExecutionResult.Blocked)

    val resumeRes = runner.handleVoiceCommand("resume")
    assertTrue(resumeRes is StepExecutionResult.Executed)
    assertFalse(guard.isKilled)

    val noServiceRes = runner.handleVoiceCommand("recents")
    assertTrue(noServiceRes is StepExecutionResult.Blocked)
  }
}
