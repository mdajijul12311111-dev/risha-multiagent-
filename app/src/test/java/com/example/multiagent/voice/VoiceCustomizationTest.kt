package com.example.multiagent.voice

import com.example.multiagent.step2.MoodState
import com.example.multiagent.step2.Step2TtsManager
import com.example.multiagent.step2.VoiceMoodConfig
import com.example.multiagent.step2.VoiceProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class VoiceCustomizationTest {

  @Test
  fun ambienceMode_fromKey_mapsSafely() {
    assertEquals(AmbienceMode.OFF, AmbienceMode.fromKey(null))
    assertEquals(AmbienceMode.OFF, AmbienceMode.fromKey("UNKNOWN"))
    assertEquals(AmbienceMode.OFFICE, AmbienceMode.fromKey("office"))
    assertEquals(AmbienceMode.SCIFI, AmbienceMode.fromKey("SCIFI"))
  }

  @Test
  fun step2Tts_computePitchAndRate_honorsPersonaAndSpeedBounds() {
    val context = RuntimeEnvironment.getApplication()
    val manager = Step2TtsManager(context)

    val (femalePitch, slowRate) =
      manager.computePitchAndRate(
        VoiceMoodConfig(
          voiceProfile = VoiceProfile.FEMALE,
          mood = MoodState.FRIENDLY_CLEAR,
          speechRateMultiplier = 0.7f, // clamps to 0.9f
        )
      )
    val (malePitch, fastRate) =
      manager.computePitchAndRate(
        VoiceMoodConfig(
          voiceProfile = VoiceProfile.MALE,
          mood = MoodState.FRIENDLY_CLEAR,
          speechRateMultiplier = 1.8f, // clamps to 1.2f
        )
      )

    assertTrue("Female pitch should be higher than male pitch", femalePitch > malePitch)
    assertEquals(0.98f * 0.90f, slowRate, 0.01f)
    assertEquals(0.98f * 1.20f, fastRate, 0.01f)

    manager.release()
  }
}
