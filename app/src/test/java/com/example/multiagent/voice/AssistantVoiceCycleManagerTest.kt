package com.example.multiagent.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistantVoiceCycleManagerTest {

  @Test
  fun assistantTurnUi_defaultsAreIdle() {
    val state = AssistantTurnUi()
    assertFalse(state.isListening)
    assertFalse(state.isThinking)
    assertFalse(state.isSpeaking)
    assertEquals("", state.heardText)
    assertEquals("", state.replyText)
    assertNull(state.errorText)
  }

  @Test
  fun assistantTurnUi_stateTransitionsForTurnLifecycle() {
    val listening = AssistantTurnUi(isListening = true, heardText = "রিশা ইউটিউব খোলো")
    assertTrue(listening.isListening)
    assertFalse(listening.isThinking)

    val thinking = listening.copy(isListening = false, isThinking = true)
    assertFalse(thinking.isListening)
    assertTrue(thinking.isThinking)

    val speaking = thinking.copy(isThinking = false, isSpeaking = true, replyText = "খুলে দিচ্ছি")
    assertFalse(speaking.isThinking)
    assertTrue(speaking.isSpeaking)
    assertEquals("খুলে দিচ্ছি", speaking.replyText)
  }
}
