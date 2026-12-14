package com.example.multiagent.rules

import android.content.Context
import android.content.pm.PackageManager
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.GuardDecision
import com.example.multiagent.security.InputSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RishaRulesTest {

  @Test
  fun wakeMatcherDetectsAndStripsBengaliAndEnglishWakeAliases() {
    assertTrue(RishaWakeMatcher.isCallingRisha("রিশা বলো হোম যাও"))
    assertEquals("হোম যাও", RishaWakeMatcher.stripWakeName("রিশা বলো, হোম যাও"))

    assertTrue(RishaWakeMatcher.isCallingRisha("Hey Risha, open settings"))
    assertEquals("open settings", RishaWakeMatcher.stripWakeName("Hey Risha, open settings"))

    assertFalse(RishaWakeMatcher.isCallingRisha("হ্যালো বন্ধুরা"))
  }

  @Test
  fun adultContentGuardBlocksAdultKeywordsAndAllowsNormalPrompts() {
    assertTrue(AdultContentGuard.containsAdultOr18Plus("show me 18+ content"))
    assertTrue(AdultContentGuard.containsAdultOr18Plus("১৮+ ভিডিও"))
    assertTrue(AdultContentGuard.containsAdultOr18Plus("অশ্লীল গল্প"))
    assertFalse(AdultContentGuard.containsAdultOr18Plus("রিশা আজকের আবহাওয়া বলো"))
  }

  @Test
  fun commandGateEnforcesKillSwitchSourceAdultFilterAndWakeWord() {
    val guard = ActionGuard()
    val gate = RishaCommandGate(guard)

    val external = gate.processUserInput("রিশা হোম যাও", InputSource.EXTERNAL_UNTRUSTED)
    assertFalse(external.shouldSpeak)
    assertNull(external.cleanCommand)

    val noWake = gate.processUserInput("হোম যাও", InputSource.USER_DIRECT)
    assertFalse(noWake.shouldSpeak)
    assertNull(noWake.cleanCommand)

    val adult = gate.processUserInput("রিশা 18+ দেখাও", InputSource.USER_DIRECT)
    assertTrue(adult.shouldSpeak)
    assertNull(adult.cleanCommand)
    assertEquals(AdultContentGuard.safeRefusalMessage(), adult.replyOrBlockReason)

    val valid = gate.processUserInput("রিশা আজকের খবর বলো", InputSource.USER_DIRECT)
    assertTrue(valid.shouldSpeak)
    assertEquals("আজকের খবর বলো", valid.cleanCommand)

    val wakeOnly = gate.processUserInput("Hey Risha", InputSource.USER_DIRECT)
    assertTrue(wakeOnly.shouldSpeak)
    assertEquals("হ্যাঁ, আমি রিশা। কী করতে হবে বলুন?", wakeOnly.cleanCommand)

    guard.isKillSwitchEnabled = true
    val killed = gate.processUserInput("রিশা হোম যাও", InputSource.USER_DIRECT)
    assertFalse(killed.shouldSpeak)
    assertNull(killed.cleanCommand)
  }

  @Test
  fun universalAppAccessManagerBlocksUnpermittedPackages() {
    val guard = ActionGuard()
    val fakeContext =
      object : android.content.ContextWrapper(null) {
        override fun getPackageManager(): PackageManager? = null
      }
    val manager = UniversalAppAccessManager(fakeContext as Context, guard)

    assertFalse(manager.isPermitted("com.example.demo"))
    val blocked = manager.openAnyPermittedApp("com.example.demo")
    assertTrue(blocked is GuardDecision.Block)

    manager.grantApp("com.example.demo")
    assertTrue(manager.isPermitted("com.example.demo"))

    manager.revokeApp("com.example.demo")
    assertFalse(manager.isPermitted("com.example.demo"))
  }
}
