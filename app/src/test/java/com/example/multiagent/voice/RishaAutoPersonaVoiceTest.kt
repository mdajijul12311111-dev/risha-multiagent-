package com.example.multiagent.voice

import com.example.multiagent.rules.AdultContentGuard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RishaAutoPersonaVoiceTest {

  @Test
  fun autoSelectUpdatesPersonaAndGenderFromCommandAndBusyMode() {
    val base =
      PersonaVoiceConfig(
        persona = PersonaId.CALM_STRATEGIST,
        isFemaleVoice = true,
        useGeminiCloudVoice = true,
      )

    val villainBoy = AutoPersonaSelector.autoSelect("রিশা ভিলেন হয়ে ছেলে ভয়েসে বলো", base)
    assertEquals(PersonaId.VILLAIN, villainBoy.persona)
    assertFalse(villainBoy.isFemaleVoice)

    val cuteGirl = AutoPersonaSelector.autoSelect("risha cute মিষ্টি মেয়ে ভয়েস", villainBoy)
    assertEquals(PersonaId.CUTE_ROMANTIC, cuteGirl.persona)
    assertTrue(cuteGirl.isFemaleVoice)

    val busyCalm = AutoPersonaSelector.autoSelect("রিশা খেলো", cuteGirl, isBusyMode = true)
    assertEquals(PersonaId.CALM_STRATEGIST, busyCalm.persona)
  }

  @Test
  fun banterBuilderGeneratesPersonaBanterAndBlocksAdultContent() {
    assertEquals(
      AdultContentGuard.safeRefusalMessage(),
      TuiAndBanterLineBuilder.buildTuBanterReply(PersonaId.CUTE_ROMANTIC, "18+ কথা বলো"),
    )

    val missingWake =
      TuiAndBanterLineBuilder.buildTuBanterReply(
        PersonaId.VILLAIN,
        "হোম যাও",
        isBlockedOrMissingWake = true,
      )
    assertTrue(missingWake.contains("রিশা"))

    val repeated =
      TuiAndBanterLineBuilder.buildTuBanterReply(
        PersonaId.ENERGETIC_SCOUT,
        "open youtube",
        isRepeatedOrSlow = true,
      )
    assertTrue(repeated.contains("বারবার"))

    val normal = TuiAndBanterLineBuilder.buildTuBanterReply(PersonaId.CUTE_ROMANTIC, "গান চালাও")
    assertTrue(normal.contains("তোর"))
  }
}
