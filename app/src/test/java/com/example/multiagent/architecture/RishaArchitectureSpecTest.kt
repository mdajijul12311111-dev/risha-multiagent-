package com.example.multiagent.architecture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RishaArchitectureSpecTest {

  @Test
  fun architectureSpec_containsAllFiveLayersWithValidStatuses() {
    val layers = RishaArchitectureSpec.layers
    assertEquals(5, layers.size)
    assertTrue(layers.all { it.layerName.isNotBlank() && it.notesBn.isNotBlank() })
    assertEquals(3, layers.count { it.status == LayerStatus.IMPLEMENTED_ON_ANDROID })
    assertEquals(1, layers.count { it.status == LayerStatus.OPTIONAL_OR_FALLBACK })
    assertEquals(1, layers.count { it.status == LayerStatus.REQUIRES_SEPARATE_LAYER })
  }
}
