package com.example.multiagent.voice

import android.speech.SpeechRecognizer
import org.junit.Assert.assertTrue
import org.junit.Test

class BanglaVoiceCommandListenerTest {

  @Test
  fun mapErrorCodeToBanglaCoversCommonRecognizerErrors() {
    assertTrue(
      BanglaVoiceCommandListener.mapErrorCodeToBangla(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)
        .contains("RECORD_AUDIO")
    )
    assertTrue(
      BanglaVoiceCommandListener.mapErrorCodeToBangla(SpeechRecognizer.ERROR_NO_MATCH)
        .contains("বাংলা")
    )
    assertTrue(
      BanglaVoiceCommandListener.mapErrorCodeToBangla(SpeechRecognizer.ERROR_NETWORK)
        .contains("নেটওয়ার্ক")
    )
    assertTrue(
      BanglaVoiceCommandListener.mapErrorCodeToBangla(999).contains("999")
    )
  }
}
