package com.example.multiagent.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RishaRealCapabilitiesTest {

  @Test
  fun realCapabilities_containsFourClearNonBlankItems() {
    val items = RishaRealCapabilities.items
    assertEquals(4, items.size)
    assertTrue(items.all { it.titleBn.isNotBlank() && it.statusBn.isNotBlank() && it.detailBn.isNotBlank() })
    assertTrue(items.any { it.statusBn.contains("Confirm") })
    assertTrue(items.any { it.statusBn.contains("Accessibility") })
    assertTrue(items.any { it.statusBn.contains("সীমিত") })
  }
}
