package com.example.multiagent.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandIntentParserTest {

  @Test
  fun parse_killAndResume_haveHighestPriority() {
    assertEquals(ParsedIntentType.KILL_STOP, CommandIntentParser.parse("থামো").intent)
    assertEquals(ParsedIntentType.KILL_STOP, CommandIntentParser.parse("stop all").intent)
    assertEquals(ParsedIntentType.KILL_STOP, CommandIntentParser.parse("kill switch").intent)

    assertEquals(ParsedIntentType.RESUME_SYSTEM, CommandIntentParser.parse("আবার চালু").intent)
    assertEquals(ParsedIntentType.RESUME_SYSTEM, CommandIntentParser.parse("resume").intent)
  }

  @Test
  fun parse_callAndMessage_requireConfirmationAndExtractTargets() {
    val callCmd = CommandIntentParser.parse("মা কে কল দাও")
    assertEquals(ParsedIntentType.CALL_PERSON, callCmd.intent)
    assertTrue(callCmd.requiresConfirmation)
    assertEquals("মা", callCmd.target)

    val msgCmd = CommandIntentParser.parse("রহিমকে মেসেজ পাঠাও আমি আসছি")
    assertEquals(ParsedIntentType.MESSAGE_PERSON, msgCmd.intent)
    assertTrue(msgCmd.requiresConfirmation)
    assertEquals("রহিম", msgCmd.target)
    assertEquals("আমি আসছি", msgCmd.parameter)
  }

  @Test
  fun parse_navigationAndScroll_mapCorrectly() {
    assertEquals(ParsedIntentType.SCROLL_DOWN, CommandIntentParser.parse("নিচে নামো").intent)
    assertEquals(ParsedIntentType.SCROLL_UP, CommandIntentParser.parse("উপরে যাও").intent)
    assertEquals(ParsedIntentType.NAVIGATE_BACK, CommandIntentParser.parse("পেছনে যাও").intent)
    assertEquals(ParsedIntentType.NAVIGATE_HOME, CommandIntentParser.parse("হোমে যাও").intent)
  }

  @Test
  fun parse_typeSearchAndClick_extractCleanTargets() {
    val searchType = CommandIntentParser.parse("সার্চ বক্সে লেখো বাংলা গান")
    assertEquals(ParsedIntentType.TYPE_OR_SEARCH, searchType.intent)
    assertEquals("search_box", searchType.target)
    assertEquals("বাংলা গান", searchType.parameter)
    assertFalse(searchType.requiresConfirmation)

    val clickButton = CommandIntentParser.parse("সাবমিট বাটনে ট্যাপ করো")
    assertEquals(ParsedIntentType.CLICK_TARGET, clickButton.intent)
    assertEquals("সাবমিট", clickButton.target)
  }

  @Test
  fun parse_openApp_resolvesBanglaAndEnglishPackages() {
    val yt = CommandIntentParser.parse("ইউটিউব খোলো")
    assertEquals(ParsedIntentType.OPEN_APP, yt.intent)
    assertEquals("com.google.android.youtube", yt.parameter)

    val wa = CommandIntentParser.parse("হোয়াটসঅ্যাপ চালু করো")
    assertEquals(ParsedIntentType.OPEN_APP, wa.intent)
    assertEquals("com.whatsapp", wa.parameter)

    val cam = CommandIntentParser.parse("open camera")
    assertEquals(ParsedIntentType.OPEN_APP, cam.intent)
    assertEquals("com.android.camera", cam.parameter)
  }

  @Test
  fun parse_emptyOrGeneralChat_returnsUnknown() {
    assertEquals(ParsedIntentType.UNKNOWN, CommandIntentParser.parse("   ").intent)
    assertEquals(ParsedIntentType.UNKNOWN, CommandIntentParser.parse("তুমি কেমন আছো?").intent)
  }
}
