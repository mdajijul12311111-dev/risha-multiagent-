package com.example.multiagent.outside

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutsideActionHubTest {

  @After
  fun tearDown() {
    OutsideActionHub.resetForTesting()
  }

  @Test
  fun actionHub_tracksOverlayStateAndBlocksListenWhileKilled() {
    OutsideActionHub.resetForTesting()
    var listenTriggered = 0
    var killTriggered = 0
    OutsideActionHub.onListenTriggered = { listenTriggered++ }
    OutsideActionHub.onKillTriggered = { killTriggered++ }

    OutsideActionHub.markServiceRunning(running = true, overlayShown = true)
    assertTrue(OutsideActionHub.state.value.isServiceRunning)
    assertTrue(OutsideActionHub.state.value.overlayVisible)

    OutsideActionHub.setListeningState(true)
    assertTrue(OutsideActionHub.state.value.isListening)
    assertEquals(1, listenTriggered)

    OutsideActionHub.tripKillSwitch()
    assertTrue(OutsideActionHub.state.value.isKilled)
    assertFalse(OutsideActionHub.state.value.isListening)
    assertEquals(1, killTriggered)

    OutsideActionHub.setListeningState(true)
    assertFalse(OutsideActionHub.state.value.isListening)
    assertEquals(1, listenTriggered)

    OutsideActionHub.clearKillForListen()
    OutsideActionHub.setListeningState(true)
    assertTrue(OutsideActionHub.state.value.isListening)
    assertEquals(2, listenTriggered)

    OutsideActionHub.setListeningState(false, notifyListener = false)
    assertFalse(OutsideActionHub.state.value.isListening)
    OutsideActionHub.setListeningState(true, notifyListener = false)
    assertTrue(OutsideActionHub.state.value.isListening)
    assertEquals(2, listenTriggered)
  }
}
