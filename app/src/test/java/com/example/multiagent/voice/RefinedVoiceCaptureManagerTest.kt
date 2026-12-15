package com.example.multiagent.voice

import android.content.ContextWrapper
import android.speech.SpeechRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RefinedVoiceCaptureManagerTest {

  @Test
  fun confidenceFilter_blocksAmbiguousZeroToQuarterConfidence() {
    val manager =
      RefinedVoiceCaptureManager(
        context = ContextWrapper(null),
        onStateChanged = {},
        onFinalCommandReady = {},
      )

    assertTrue(manager.isLowConfidence(0.0f))
    assertTrue(manager.isLowConfidence(0.18f))
    assertTrue(manager.isLowConfidence(0.25f))
    assertFalse(manager.isLowConfidence(0.26f))
    assertFalse(manager.isLowConfidence(0.92f))
    assertFalse(manager.isLowConfidence(null))
  }

  @Test
  fun mapSpeechError_mapsTimeoutNoMatchNetworkAndPermission() {
    val manager =
      RefinedVoiceCaptureManager(
        context = ContextWrapper(null),
        onStateChanged = {},
        onFinalCommandReady = {},
      )

    val (_, noMatchPhase, noMatchRetry) = manager.mapSpeechError(SpeechRecognizer.ERROR_NO_MATCH)
    assertEquals(CapturePhase.IDLE, noMatchPhase)
    assertTrue(noMatchRetry)

    val (_, timeoutPhase, timeoutRetry) =
      manager.mapSpeechError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
    assertEquals(CapturePhase.IDLE, timeoutPhase)
    assertTrue(timeoutRetry)

    val (_, netPhase, netRetry) = manager.mapSpeechError(SpeechRecognizer.ERROR_NETWORK)
    assertEquals(CapturePhase.ERROR, netPhase)
    assertTrue(netRetry)

    val (_, permPhase, permRetry) =
      manager.mapSpeechError(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
    assertEquals(CapturePhase.ERROR, permPhase)
    assertFalse(permRetry)
  }

  @Test
  fun stopAndReadyIdle_updateCaptureStateCleanly() {
    val emitted = mutableListOf<VoiceCaptureState>()
    val manager =
      RefinedVoiceCaptureManager(
        context = ContextWrapper(null),
        onStateChanged = { emitted.add(it) },
        onFinalCommandReady = {},
      )

    assertEquals(CapturePhase.IDLE, manager.currentState().phase)

    manager.stopMicImmediately(messageBn = "থামানো হয়েছে")
    assertEquals(CapturePhase.STOPPED, manager.currentState().phase)
    assertEquals("থামানো হয়েছে", manager.currentState().statusMessageBn)
    assertTrue(manager.currentState().canRetry)

    manager.markReadyIdle("Ready")
    assertEquals(CapturePhase.IDLE, manager.currentState().phase)
    assertEquals("Ready", manager.currentState().statusMessageBn)
    assertEquals(2, emitted.size)
  }
}
