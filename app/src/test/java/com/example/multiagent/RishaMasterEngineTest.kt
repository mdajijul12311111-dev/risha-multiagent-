package com.example.multiagent

import android.content.ContextWrapper
import android.content.pm.PackageManager
import com.example.multiagent.scan.SafeRishaScanner
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.AgentActionRequest
import com.example.multiagent.security.AgentActionType
import com.example.multiagent.security.InputSource
import com.example.multiagent.security.VoiceLockGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RishaMasterEngineTest {

  private fun createEngine(): RishaMasterEngine {
    var now = 1_000L
    val guard = ActionGuard(clockMs = { now })
    val voiceLock = VoiceLockGuard()
    val fakeContext =
      object : ContextWrapper(null) {
        override fun getPackageManager(): PackageManager? = null
      }
    val scanner = SafeRishaScanner(fakeContext, guard)
    return RishaMasterEngine(fakeContext, guard, voiceLock, tts = null, scanner = scanner)
  }

  @Test
  fun recordAndConsumeBusySummaryTracksAndClearsQueue() {
    val engine = createEngine()

    val emptyMsg = engine.consumeBusySummary()
    assertTrue(emptyMsg.contains("জমা হয়নি"))

    val urgentMsg = engine.recordBusyEvent("রহিম", "মিটিং", isUrgent = true)
    assertTrue(urgentMsg.contains("জরুরি বার্তা"))
    engine.recordBusyEvent("করিম", "হ্যালো", isUrgent = false)

    val summary = engine.consumeBusySummary()
    assertTrue(summary.contains("রহিম: মিটিং"))
    assertTrue(summary.contains("করিম: হ্যালো"))
    assertTrue(engine.consumeBusySummary().contains("জমা হয়নি"))
  }

  @Test
  fun executeApprovedRespectsAllowedAppsAndAccessibilityConnection() {
    val engine = createEngine()

    assertFalse(engine.allowedApps["com.whatsapp"] == true)
    val openDenied =
      engine.executeApproved(
        AgentActionRequest(
          type = AgentActionType.OPEN_APP,
          source = InputSource.USER_DIRECT,
          target = "com.whatsapp",
          summary = "Open WhatsApp",
        ),
        accessibilityService = null,
      )
    assertTrue(openDenied.contains("অনুমোদিত নয়"))

    engine.setAppAllowed("com.whatsapp", true)
    assertEquals(true, engine.allowedApps["com.whatsapp"])

    val typeNeedsService =
      engine.executeApproved(
        AgentActionRequest(
          type = AgentActionType.TYPE_TEXT,
          source = InputSource.USER_DIRECT,
          target = "com.whatsapp",
          summary = "TYPE:Salam",
        ),
        accessibilityService = null,
      )
    assertTrue(typeNeedsService.contains("AccessibilityService"))

    val msgApproved =
      engine.executeApproved(
        AgentActionRequest(
          type = AgentActionType.SEND_MESSAGE,
          source = InputSource.USER_DIRECT,
          target = "01700000000",
          summary = "হ্যালো",
        ),
        accessibilityService = null,
      )
    assertTrue(msgApproved.contains("হ্যালো"))
  }
}
