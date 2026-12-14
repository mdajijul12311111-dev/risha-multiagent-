package com.example.multiagent.character

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HumanoidCharacterStageTest {

  @Test
  fun appearanceForGenderDiffersBetweenMaleAndFemale() {
    val male = appearanceForGender(VoiceGender.MALE)
    val female = appearanceForGender(VoiceGender.FEMALE)

    assertFalse(male.hasLongHairOrStyle)
    assertTrue(female.hasLongHairOrStyle)
    assertNotEquals(male.shirtColor, female.shirtColor)
    assertNotEquals(male.hairColor, female.hairColor)
  }

  @Test
  fun renderTierSpeedAndStrokeScaleMonotonically() {
    assertTrue(RenderTier.ULTRA_4K.detailStroke > RenderTier.HIGH_2K.detailStroke)
    assertTrue(RenderTier.HIGH_2K.detailStroke > RenderTier.LITE.detailStroke)
    assertTrue(RenderTier.ULTRA_4K.animSpeedMs < RenderTier.HIGH_2K.animSpeedMs)
    assertTrue(RenderTier.HIGH_2K.animSpeedMs < RenderTier.LITE.animSpeedMs)
    assertEquals("4K", RenderTier.ULTRA_4K.label)
    assertEquals("2K", RenderTier.HIGH_2K.label)
    assertEquals("Lite", RenderTier.LITE.label)
  }
}
