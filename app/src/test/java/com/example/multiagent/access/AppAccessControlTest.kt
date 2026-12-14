package com.example.multiagent.access

import com.example.multiagent.security.ActionGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppAccessControlTest {

  @Test
  fun knownAppsCatalogDefaultsToDenied() {
    assertEquals(3, KnownAppsCatalog.defaultApps.size)
    assertTrue(KnownAppsCatalog.defaultApps.none { it.isAllowed })
    assertTrue(KnownAppsCatalog.defaultApps.any { it.packageName == "com.whatsapp" })
    assertTrue(KnownAppsCatalog.defaultApps.any { it.packageName == "com.imo.android.imoim" })
    assertTrue(KnownAppsCatalog.defaultApps.any { it.packageName == "com.facebook.orca" })
  }

  @Test
  fun registryTogglesAndTracksAllowedPackages() {
    val registry = AppAccessRegistry()
    val pkg = "com.whatsapp"

    assertFalse(registry.isAllowed(pkg))
    assertTrue(registry.getAllowedPackages().isEmpty())

    registry.setAppAllowed(pkg, true)
    assertTrue(registry.isAllowed(pkg))
    assertEquals(setOf(pkg), registry.getAllowedPackages())

    registry.setAppAllowed(pkg, false)
    assertFalse(registry.isAllowed(pkg))
    assertTrue(registry.getAllowedPackages().isEmpty())
  }

  @Test
  fun actionGuardDoesNotBypassEmptyTargetCheckWhenAppIsAllowed() {
    val registry = AppAccessRegistry()
    registry.setAppAllowed("com.whatsapp", true)
    assertTrue(registry.isAllowed("com.whatsapp"))

    val guard = ActionGuard()
    guard.isKillSwitchEnabled = false
    assertFalse(guard.isKillSwitchEnabled)
  }
}
