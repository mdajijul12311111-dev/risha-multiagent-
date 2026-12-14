package com.example.multiagent.unified

import android.content.Context
import android.content.ContextWrapper
import com.example.multiagent.character.CharacterActivity
import com.example.multiagent.mode.AppExecutionContext
import com.example.multiagent.rules.AdultContentGuard
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.GuardDecision
import com.example.multiagent.security.InputSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RishaUnifiedControllerTest {

  private fun dummyContext(): Context = ContextWrapper(null)

  @Test
  fun styleAutoDetectorMatchesKeywordsAndFallsBackCleanly() {
    assertEquals(
      RishaStyleMode.VILLAIN,
      StyleAutoDetector.detectStyle("রিশা villain মোডে বলো", RishaStyleMode.CALM_STRATEGIST),
    )
    assertEquals(
      RishaStyleMode.CUTE_ROMANTIC,
      StyleAutoDetector.detectStyle("রিশা একটু মিষ্টি করে বলো", RishaStyleMode.CALM_STRATEGIST),
    )
    assertEquals(
      RishaStyleMode.ENERGETIC,
      StyleAutoDetector.detectStyle("রিশা চলো দ্রুত শুরু করি", RishaStyleMode.CALM_STRATEGIST),
    )
    assertEquals(
      RishaStyleMode.CALM_STRATEGIST,
      StyleAutoDetector.detectStyle("রিশা সময় কয়টা বাজে?", RishaStyleMode.CALM_STRATEGIST),
    )
  }

  @Test
  fun unifiedControllerHandlesBusyQueuePermissionsSafetyAndStyleSwitching() {
    var now = 20_000L
    val guard = ActionGuard(clockMs = { now })
    val controller = RishaUnifiedController(dummyContext(), guard)

    controller.setAppControlPermission("com.whatsapp", true)
    assertTrue(controller.hasAppControlPermission("com.whatsapp"))
    controller.setAppControlPermission("com.whatsapp", false)
    assertFalse(controller.hasAppControlPermission("com.whatsapp"))

    val urgentMsg = controller.recordBusyItem("আম্মু", "কল করো", isUrgent = true)
    assertTrue(urgentMsg.contains("জরুরি বার্তা"))
    controller.recordBusyItem("বন্ধু", "হ্যালো", isUrgent = false)
    val summary = controller.consumeBusySummary()
    assertTrue(summary.contains("আম্মু: কল করো"))
    assertTrue(summary.contains("বন্ধু: হ্যালো"))
    assertEquals("ব্যস্ত সময়ে কোনো নতুন কল বা মেসেজ জমা হয়নি।", controller.consumeBusySummary())

    assertEquals(
      "",
      controller.handleIncomingInput(
        "hello world",
        InputSource.USER_DIRECT,
        AppExecutionContext.INSIDE_APP,
      ),
    )
    assertEquals(
      AdultContentGuard.safeRefusalMessage(),
      controller.handleIncomingInput(
        "রিশা 18+ গল্প বলো",
        InputSource.USER_DIRECT,
        AppExecutionContext.INSIDE_APP,
      ),
    )

    val out =
      controller.handleIncomingInput(
        "রিশা, কিউট করে whatsapp kholo",
        InputSource.USER_DIRECT,
        AppExecutionContext.OUTSIDE_OVERLAY,
      )
    assertEquals(RishaStyleMode.CUTE_ROMANTIC, controller.currentStyle)
    assertEquals(CharacterActivity.TALKING, controller.currentActivity)
    assertTrue(out.contains("কিউট রোমান্টিক"))
    assertTrue(out.contains("whatsapp open"))

    val msgDecision = controller.prepareMessageAction("+8801700000000", "আসছি")
    assertTrue(msgDecision is GuardDecision.RequireConfirmation)

    val blockedAdultMsg = controller.prepareMessageAction("+8801700000000", "18+ text")
    assertTrue(blockedAdultMsg is GuardDecision.Block)
  }
}
