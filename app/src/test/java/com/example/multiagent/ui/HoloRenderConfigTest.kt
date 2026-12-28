package com.example.multiagent.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class HoloRenderConfigTest {

  @Test
  fun holoRenderConfig_countsAllSixEffectsCorrectly() {
    val defaultConfig = HoloRenderConfig()
    assertEquals(6, defaultConfig.activeCount())

    val partial =
      defaultConfig.copy(
        bloom = false,
        lightShafts = false,
        colorGrading = false,
      )
    assertEquals(3, partial.activeCount())

    val allOff =
      HoloRenderConfig(
        instancing = false,
        pbrTextures = false,
        reflections = false,
        bloom = false,
        lightShafts = false,
        colorGrading = false,
      )
    assertEquals(0, allOff.activeCount())
  }
}
