package com.example.multiagent.voice

import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MicTimeoutControllerTest {

  @Test
  fun lifecycleTransitions_handleStandbyKillAndFinishSafely() {
    val transitions = mutableListOf<Pair<MicSessionState, String>>()
    val controller =
      MicTimeoutController(
        context = ContextWrapper(null),
        onStateChange = { state, msg -> transitions.add(state to msg) },
        onPartialText = {},
        onCommandCaptured = {},
      )

    assertEquals(MicSessionState.STANDBY, controller.currentSessionState())

    // Without Android permission/service on JVM, startSession gracefully returns to STANDBY
    controller.startSession()
    assertEquals(MicSessionState.STANDBY, controller.currentSessionState())

    controller.closeMicToStandby("বন্ধ করা হয়েছে")
    assertEquals(MicSessionState.STANDBY, controller.currentSessionState())

    controller.killImmediately()
    assertEquals(MicSessionState.STOPPED, controller.currentSessionState())
    assertTrue(transitions.last().second.contains("Kill Switch"))

    // Once STOPPED by kill switch, finishCommandCycle does not overwrite STOPPED state
    controller.finishCommandCycle()
    assertEquals(MicSessionState.STOPPED, controller.currentSessionState())

    controller.destroy()
  }
}
