package com.example.multiagent.character

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RihadOrRishaCharacterTest {

  @Test
  fun identityMapsFromGenderCorrectly() {
    assertEquals(CharacterIdentity.RISHA, CharacterIdentity.fromGender(VoiceGender.FEMALE))
    assertEquals(CharacterIdentity.RIHAD, CharacterIdentity.fromGender(VoiceGender.MALE))
    assertEquals("রিশা", CharacterIdentity.RISHA.banglaName)
    assertEquals("রিহাদ", CharacterIdentity.RIHAD.banglaName)
  }

  @Test
  fun wakeMatcherDetectsAndStripsRishaAndRihad() {
    assertEquals(
      CharacterIdentity.RIHAD,
      RihadRishaWakeMatcher.detectCalledIdentity("রিহাদ, ইউটিউব খোলো"),
    )
    assertEquals(
      "ইউটিউব খোলো",
      RihadRishaWakeMatcher.stripCharacterName("রিহাদ, ইউটিউব খোলো"),
    )

    assertEquals(
      CharacterIdentity.RISHA,
      RihadRishaWakeMatcher.detectCalledIdentity("Hey Risha, open settings"),
    )
    assertEquals(
      "open settings",
      RihadRishaWakeMatcher.stripCharacterName("Hey Risha, open settings"),
    )

    assertTrue(RihadRishaWakeMatcher.isCallingEither("রিশাকে ডাকো"))
    assertEquals("ডাকো", RihadRishaWakeMatcher.stripCharacterName("রিশাকে ডাকো"))
    assertFalse(RihadRishaWakeMatcher.isCallingEither("কেমন আছো"))
    assertNull(RihadRishaWakeMatcher.detectCalledIdentity("   "))
  }

  @Test
  fun stageHeightScalesWithRenderTier() {
    assertEquals(250.dp, stageHeightForTier(RenderTier.ULTRA_4K))
    assertEquals(225.dp, stageHeightForTier(RenderTier.HIGH_2K))
    assertEquals(195.dp, stageHeightForTier(RenderTier.LITE))
  }
}
