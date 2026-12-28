package com.example.multiagent.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RealisticVoiceEngineTest {

  @Test
  fun httpsEndpointValidation_rejectsBlankAndCleartextHttp() {
    assertFalse(RealisticVoiceProtocol.isValidHttpsEndpoint(""))
    assertFalse(RealisticVoiceProtocol.isValidHttpsEndpoint("   "))
    assertFalse(RealisticVoiceProtocol.isValidHttpsEndpoint("http://example.com/tts"))
    assertFalse(RealisticVoiceProtocol.isValidHttpsEndpoint("not-a-url"))
    assertTrue(RealisticVoiceProtocol.isValidHttpsEndpoint("https://example.com/tts"))
  }

  @Test
  fun buildNeuralPayload_escapesTextAndUsesCharacterVoiceId() {
    val elenaPayload = RealisticVoiceProtocol.buildNeuralPayload("হ্যালো \"বন্ধু\"\nনতুন লাইন", VoicePersona.ELENA)
    assertEquals(
      "{\"text\":\"হ্যালো \\\"বন্ধু\\\"\\nনতুন লাইন\",\"voiceId\":\"elena-neural\"}",
      elenaPayload,
    )

    val ethanPayload = RealisticVoiceProtocol.buildNeuralPayload("Hello Ethan", VoicePersona.ETHAN)
    assertEquals(
      "{\"text\":\"Hello Ethan\",\"voiceId\":\"ethan-neural\"}",
      ethanPayload,
    )
  }

  @Test
  fun dialogueSpeaker_mergeLinesFiltersBlanksAndTrims() {
    assertEquals(
      "হ্যালো আমি এলেনা। কীভাবে সাহায্য করব?",
      DialogueSpeaker.mergeLines(listOf("  হ্যালো ", "", "   ", "আমি এলেনা।", "কীভাবে সাহায্য করব?  ")),
    )
    assertEquals("", DialogueSpeaker.mergeLines(listOf("", "   ")))
  }
}
