package com.example.multiagent.step1

import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Step1ControllerTest {

  @Test
  fun parser_handlesKillResumeNavigationAndApps() {
    assertEquals(Step1Intent.KILL_SWITCH, Step1Parser.parse("থামো").intent)
    assertEquals(Step1Intent.RESUME, Step1Parser.parse("আবার চালু করো").intent)
    assertEquals(Step1Intent.SCROLL_DOWN, Step1Parser.parse("নিচে নামো").intent)
    assertEquals(Step1Intent.SCROLL_UP, Step1Parser.parse("উপরে ওঠো").intent)
    assertEquals(Step1Intent.BACK, Step1Parser.parse("পেছনে যাও").intent)
    assertEquals(Step1Intent.HOME, Step1Parser.parse("হোমে যাও").intent)

    val yt = Step1Parser.parse("ইউটিউব খোলো")
    assertEquals(Step1Intent.OPEN_APP, yt.intent)
    assertEquals("ইউটিউব", yt.target)
    assertEquals("com.google.android.youtube", yt.value)

    val click = Step1Parser.parse("সাবমিট বাটনে ক্লিক করো")
    assertEquals(Step1Intent.CLICK_TARGET, click.intent)
    assertEquals("সাবমিট", click.target)

    val typed = Step1Parser.parse("সার্চ বক্সে লেখো বাংলা গান")
    assertEquals(Step1Intent.TYPE_TEXT, typed.intent)
    assertEquals("বাংলা গান", typed.value)
  }

  @Test
  fun guardAndController_enforceKillSwitchAndScrollWindow() {
    val guard = Step1Guard(maxScrollsPerWindow = 2, windowMs = 10_000L)
    assertTrue(guard.allowScroll(now = 1_000L))
    assertTrue(guard.allowScroll(now = 2_000L))
    assertFalse(guard.allowScroll(now = 3_000L))
    assertTrue(guard.allowScroll(now = 12_000L))

    val controller = Step1Controller(ContextWrapper(null), guard)
    val stopReply = controller.runCommand(Step1Command(Step1Intent.KILL_SWITCH))
    assertTrue(guard.isStopped)
    assertTrue(stopReply.contains("Kill Switch"))

    val blockedReply = controller.runCommand(Step1Command(Step1Intent.HOME))
    assertTrue(blockedReply.contains("Stopped") || blockedReply.contains("থামানো"))

    controller.runCommand(Step1Command(Step1Intent.RESUME))
    assertFalse(guard.isStopped)
  }
}
