package com.example.multiagent.voice

import android.content.ContextWrapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveConversationSessionControllerTest {

  @Test
  fun liveSessionTransitions_handleStandbyKillAndTurnCompletion() {
    val history = mutableListOf<LiveTurnUiState>()
    var stoppedCount = 0

    val controller =
      LiveConversationSessionController(
        context = ContextWrapper(null),
        onStateChanged = { history.add(it) },
        onUserTurnFinalized = { _, _ -> },
        onStopAllVoiceAndActions = { stoppedCount++ },
      )

    assertEquals(LiveSessionPhase.STANDBY, controller.currentUiState().phase)

    // Without Android permission/service on JVM, startLiveTurn stops prior audio and enters STANDBY cleanly
    controller.startLiveTurn()
    assertEquals(1, stoppedCount)
    assertEquals(LiveSessionPhase.STANDBY, controller.currentUiState().phase)

    controller.returnToStandby("প্রস্তুত")
    assertEquals(LiveSessionPhase.STANDBY, controller.currentUiState().phase)
    assertEquals("প্রস্তুত", controller.currentUiState().statusNoteBn)

    controller.killLiveImmediately()
    assertEquals(2, stoppedCount)
    assertEquals(LiveSessionPhase.LIVE_STOPPED, controller.currentUiState().phase)
    assertTrue(history.last().statusNoteBn.contains("Kill Switch"))

    // Killed state must stay LIVE_STOPPED until explicitly restarted
    controller.markTurnCompleteToStandby()
    assertEquals(LiveSessionPhase.LIVE_STOPPED, controller.currentUiState().phase)

    controller.destroy()
  }
}
