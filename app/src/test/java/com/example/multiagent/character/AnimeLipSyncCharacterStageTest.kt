package com.example.multiagent.character

import kotlin.math.PI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimeLipSyncCharacterStageTest {

  @Test
  fun computeLipSyncMouthOpennessAnimatesOnlyWhileSpeaking() {
    assertEquals(0f, computeLipSyncMouthOpenness(isSpeaking = false, waveRadians = 1.2f), 0.0001f)
    assertEquals(
      0.15f,
      computeLipSyncMouthOpenness(isSpeaking = true, waveRadians = 0f),
      0.0001f,
    )
    val peak = computeLipSyncMouthOpenness(isSpeaking = true, waveRadians = (PI / 2.0).toFloat())
    assertTrue(peak > 0.99f && peak <= 1.0f)
  }
}
