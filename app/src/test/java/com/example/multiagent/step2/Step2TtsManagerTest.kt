package com.example.multiagent.step2

import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Test

class Step2TtsManagerTest {

  @Test
  fun inferMood_detectsUrgentTiredEnergeticAndRespectsLock() {
    val manager = Step2TtsManager(ContextWrapper(null))

    assertEquals(
      MoodState.FOCUSED_URGENT,
      manager.inferMood("দ্রুত ইউটিউব খোলো", MoodState.FRIENDLY_CLEAR, locked = false),
    )
    assertEquals(
      MoodState.TIRED_STRESSED,
      manager.inferMood("আজ খুব ক্লান্ত লাগছে", MoodState.FRIENDLY_CLEAR, locked = false),
    )
    assertEquals(
      MoodState.ENERGETIC,
      manager.inferMood("দারুণ কাজ হয়েছে!", MoodState.FRIENDLY_CLEAR, locked = false),
    )
    assertEquals(
      MoodState.FRIENDLY_CLEAR,
      manager.inferMood("হ্যালো রিশা", MoodState.ENERGETIC, locked = false),
    )
    assertEquals(
      MoodState.TIRED_STRESSED,
      manager.inferMood("দ্রুত stop করো", MoodState.TIRED_STRESSED, locked = true),
    )
  }

  @Test
  fun computePitchAndRate_adjustsForVoiceProfileAndMood() {
    val manager = Step2TtsManager(ContextWrapper(null))

    val (femalePitch, urgentRate) =
      manager.computePitchAndRate(
        VoiceMoodConfig(voiceProfile = VoiceProfile.FEMALE, mood = MoodState.FOCUSED_URGENT)
      )
    assertEquals(1.08f, femalePitch, 0.001f)
    assertEquals(1.06f, urgentRate, 0.001f)

    val (malePitch, tiredRate) =
      manager.computePitchAndRate(
        VoiceMoodConfig(voiceProfile = VoiceProfile.MALE, mood = MoodState.TIRED_STRESSED)
      )
    assertEquals(0.88f, malePitch, 0.001f)
    assertEquals(0.90f, tiredRate, 0.001f)
  }
}
