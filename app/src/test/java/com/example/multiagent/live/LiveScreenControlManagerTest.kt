package com.example.multiagent.live

import android.content.ContextWrapper
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.AgentActionType
import com.example.multiagent.security.GuardDecision
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveScreenControlManagerTest {

  private fun createManager(screenOn: () -> Boolean): Pair<LiveScreenControlManager, ActionGuard> {
    var now = 1_000L
    val guard = ActionGuard(clockMs = { now })
    val fakeContext =
      object : ContextWrapper(null) {
        override fun getSystemService(name: String): Any? = null
      }
    return LiveScreenControlManager(fakeContext, guard, screenInteractiveProvider = screenOn) to guard
  }

  @Test
  fun screenOffBlocksControlUnlessExplicitlyPermitted() {
    var screenOn = false
    val (manager, _) = createManager { screenOn }

    val blockedWhenOff =
      manager.evaluateLiveTurn(
        rawCommand = "রিশা, youtube খোলো",
        actionType = AgentActionType.OPEN_APP,
        target = "com.google.android.youtube",
        summary = "Open YouTube",
        requiresConfirmation = false,
      )
    assertTrue(blockedWhenOff.canTalkLive)
    assertFalse(blockedWhenOff.canControlScreenNow)
    assertTrue(blockedWhenOff.statusBangla.contains("স্ক্রিন অফ"))

    manager.allowScreenControlWhenScreenOff = true
    val allowedWhenPermitted =
      manager.evaluateLiveTurn(
        rawCommand = "রিশা, youtube খোলো",
        actionType = AgentActionType.OPEN_APP,
        target = "com.google.android.youtube",
        summary = "Open YouTube",
        requiresConfirmation = false,
      )
    assertTrue(allowedWhenPermitted.canControlScreenNow)
    assertTrue(allowedWhenPermitted.guardDecision is GuardDecision.Allow)
  }

  @Test
  fun killSwitchVoiceLockAdultAndWakeRulesEnforced() {
    val (manager, guard) = createManager { true }

    val noWake =
      manager.evaluateLiveTurn(
        rawCommand = "youtube খোলো",
        actionType = AgentActionType.OPEN_APP,
        target = "com.google.android.youtube",
        summary = "Open YouTube",
        requiresConfirmation = false,
      )
    assertFalse(noWake.canTalkLive)
    assertFalse(noWake.canControlScreenNow)

    val unverifiedVoice =
      manager.evaluateLiveTurn(
        rawCommand = "রিশা, youtube খোলো",
        actionType = AgentActionType.OPEN_APP,
        target = "com.google.android.youtube",
        summary = "Open YouTube",
        ownerVoiceVerified = false,
        requiresConfirmation = false,
      )
    assertFalse(unverifiedVoice.canControlScreenNow)

    val adultBlocked =
      manager.evaluateLiveTurn(
        rawCommand = "রিশা, 18+ ভিডিও দেখাও",
        actionType = AgentActionType.OPEN_APP,
        target = "com.google.android.youtube",
        summary = "Open YouTube",
        requiresConfirmation = false,
      )
    assertFalse(adultBlocked.canControlScreenNow)

    val messageRequiresConfirm =
      manager.evaluateLiveTurn(
        rawCommand = "রিশা, মেসেজ পাঠাও",
        actionType = AgentActionType.SEND_MESSAGE,
        target = "01700000000",
        summary = "Hello",
      )
    assertFalse(messageRequiresConfirm.canControlScreenNow)
    assertTrue(messageRequiresConfirm.guardDecision is GuardDecision.RequireConfirmation)

    guard.isKillSwitchEnabled = true
    val killed =
      manager.evaluateLiveTurn(
        rawCommand = "রিশা, youtube খোলো",
        actionType = AgentActionType.OPEN_APP,
        target = "com.google.android.youtube",
        summary = "Open YouTube",
        requiresConfirmation = false,
      )
    assertFalse(killed.canTalkLive)
    assertFalse(killed.canControlScreenNow)
  }
}
