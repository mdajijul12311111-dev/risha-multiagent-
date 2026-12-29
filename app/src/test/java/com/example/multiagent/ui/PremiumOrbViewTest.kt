package com.example.multiagent.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumOrbViewTest {

  @Test
  fun resolveOrbVisualState_prioritizesThreatThenSpeakingThenListeningThenIdle() {
    assertEquals(
      OrbVisualState.THREAT_DETECTED,
      resolveOrbVisualState(isSpeaking = true, isListening = true, isThreatDetected = true),
    )
    assertEquals(
      OrbVisualState.SPEAKING,
      resolveOrbVisualState(isSpeaking = true, isListening = true, isThreatDetected = false),
    )
    assertEquals(
      OrbVisualState.LISTENING,
      resolveOrbVisualState(isSpeaking = false, isListening = true, isThreatDetected = false),
    )
    assertEquals(
      OrbVisualState.IDLE,
      resolveOrbVisualState(isSpeaking = false, isListening = false, isThreatDetected = false),
    )
  }

  @Test
  fun resolveOrbColorPalette_switchesDistinctlyForListeningAndThreat() {
    val ethanIdle = resolveOrbColorPalette(isEthanProfile = true, OrbVisualState.IDLE)
    val ethanListening = resolveOrbColorPalette(isEthanProfile = true, OrbVisualState.LISTENING)
    val elenaIdle = resolveOrbColorPalette(isEthanProfile = false, OrbVisualState.IDLE)
    val elenaListening = resolveOrbColorPalette(isEthanProfile = false, OrbVisualState.LISTENING)
    val threat = resolveOrbColorPalette(isEthanProfile = true, OrbVisualState.THREAT_DETECTED)

    assertNotEquals(ethanIdle.primary, ethanListening.primary)
    assertNotEquals(elenaIdle.primary, elenaListening.primary)
    assertNotEquals(ethanIdle.primary, elenaIdle.primary)
    assertEquals(Color(0xFFFF1744), threat.primary)
    assertEquals(threat, resolveOrbColorPalette(isEthanProfile = false, OrbVisualState.THREAT_DETECTED))
  }

  @Test
  fun resolveOrbMotionSpec_configuresPulseRipplesAndThreatArcs() {
    val idle = resolveOrbMotionSpec(OrbVisualState.IDLE)
    val listening = resolveOrbMotionSpec(OrbVisualState.LISTENING)
    val speaking = resolveOrbMotionSpec(OrbVisualState.SPEAKING)
    val threat = resolveOrbMotionSpec(OrbVisualState.THREAT_DETECTED)

    assertEquals(0, idle.rippleCount)
    assertFalse(idle.showThreatArcs)

    assertTrue(listening.rippleCount >= 2)
    assertTrue(listening.pulseDurationMs < idle.pulseDurationMs)
    assertFalse(listening.showThreatArcs)

    assertTrue(speaking.pulseDurationMs < listening.pulseDurationMs)
    assertFalse(speaking.showThreatArcs)

    assertTrue(threat.showThreatArcs)
    assertTrue(threat.rippleCount >= 3)
    assertTrue(threat.pulseDurationMs < speaking.pulseDurationMs)
    assertTrue(threat.bloomAlpha > speaking.bloomAlpha)
  }
}
