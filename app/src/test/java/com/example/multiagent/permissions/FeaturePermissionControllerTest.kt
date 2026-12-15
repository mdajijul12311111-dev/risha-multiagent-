package com.example.multiagent.permissions

import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeaturePermissionControllerTest {

  @Test
  fun getAllStatuses_returnsExpectedCategoriesAndCallDialerPolicyCompliance() {
    val items = FeaturePermissionController.getAllStatuses(ContextWrapper(null))
    assertEquals(7, items.size)

    val ids = items.map { it.id }
    assertEquals(
      listOf("mic", "accessibility", "notifications", "overlay", "battery", "call", "contacts"),
      ids,
    )

    val mic = items.first { it.id == "mic" }
    assertEquals(PermissionCategory.CORE_VOICE, mic.category)
    assertFalse(mic.requiresManualSettings)

    val acc = items.first { it.id == "accessibility" }
    assertEquals(PermissionCategory.CORE_SCREEN, acc.category)
    assertTrue(acc.requiresManualSettings)

    val call = items.first { it.id == "call" }
    assertEquals(PermissionCategory.RISKY_COMMUNICATION, call.category)
    assertTrue(call.granted)
    assertFalse(call.requiresManualSettings)
  }
}
