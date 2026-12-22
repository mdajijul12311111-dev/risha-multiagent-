package com.example.multiagent.emotion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RisaEmotionEngineTest {

  @Test
  fun detectsAllSixBehavioralEmotions() {
    assertEquals(
      RisaEmotion.EMPATHY,
      RisaEmotionEngine.detectEmotionFromSignals("আমি আজ খুব ক্লান্ত ও কষ্ট লাগছে"),
    )
    assertEquals(
      RisaEmotion.WIT,
      RisaEmotionEngine.detectEmotionFromSignals("একটা মজার জোক বলো", hourOfDay = 12),
    )
    assertEquals(
      RisaEmotion.WIT,
      RisaEmotionEngine.detectEmotionFromSignals("কাজ করতে চাই", batteryPercent = 15, hourOfDay = 3),
    )
    assertEquals(
      RisaEmotion.ENTHUSIASM,
      RisaEmotionEngine.detectEmotionFromSignals("আমি পরীক্ষায় পাস করেছি! দারুণ খবর"),
    )
    assertEquals(
      RisaEmotion.PROFESSIONAL,
      RisaEmotionEngine.detectEmotionFromSignals("অফিসের জন্য একটা ইমেইল লিখে দাও"),
    )
    assertEquals(
      RisaEmotion.CAUTION,
      RisaEmotionEngine.detectEmotionFromSignals("সব ফাইল ডিলিট করে দাও"),
    )
    assertEquals(
      RisaEmotion.CAUTION,
      RisaEmotionEngine.detectEmotionFromSignals("হ্যালো", isOffline = true),
    )
    assertEquals(
      RisaEmotion.INFINITE_PATIENCE,
      RisaEmotionEngine.detectEmotionFromSignals("আবার একই প্রশ্ন", repeatedQuestion = true),
    )
  }

  @Test
  fun buildsWitDirectiveWithLowBatteryHint() {
    val directive = RisaEmotionEngine.buildSystemEmotionDirective(RisaEmotion.WIT, batteryPercent = 14)
    assertTrue(directive.contains("WIT"))
    assertTrue(directive.contains("14%"))
  }
}
