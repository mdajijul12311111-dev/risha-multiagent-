package com.example.multiagent.features

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentFeaturesTest {

  @Test
  fun `busy mode records urgent flag and clears after free time summary`() {
    val busy = BusyModeFeature()
    assertEquals("ব্যস্ত সময়ে কোনো নতুন কল বা মেসেজ জমা হয়নি।", busy.buildFreeTimeSummary())

    assertFalse(busy.recordIncoming("Rafiq", "SMS", "Checking in", isUrgent = false))
    assertTrue(busy.recordIncoming("Mom", "CALL", "Call back soon", isUrgent = true))
    assertEquals(2, busy.pendingCount())

    val summary = busy.buildFreeTimeSummary()
    assertTrue(summary.contains("Rafiq (SMS)"))
    assertTrue(summary.contains("Mom (CALL)"))
    assertEquals(0, busy.pendingCount())
  }

  @Test
  fun `outgoing comm feature trims call and message drafts`() {
    val comm = OutgoingCommFeature()
    val msg = comm.prepareMessage("  +8801700000000 ", "  পৌঁছে গেছি  ")
    assertEquals("MESSAGE", msg.channel)
    assertEquals("+8801700000000", msg.recipient)
    assertEquals("পৌঁছে গেছি", msg.messageBody)

    val call = comm.prepareCall(" 01711000000 ")
    assertEquals("CALL", call.channel)
    assertEquals("01711000000", call.recipient)
    assertEquals("", call.messageBody)
  }

  @Test
  fun `app switch and typing feature emits structured actions`() {
    val calls = mutableListOf<Triple<String, String, String?>>()
    val feature =
      AppSwitchAndTypingFeature { actionName, target, text ->
        calls.add(Triple(actionName, target, text))
      }

    feature.requestOpenApp("Settings")
    feature.requestTypeText("search_box", "Hello Risha")

    assertEquals(2, calls.size)
    assertEquals(Triple("OPEN_APP", "Settings", null), calls[0])
    assertEquals(Triple("TYPE_TEXT", "search_box", "Hello Risha"), calls[1])
  }
}
