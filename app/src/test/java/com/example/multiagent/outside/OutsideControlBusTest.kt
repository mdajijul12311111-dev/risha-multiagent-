package com.example.multiagent.outside

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class OutsideControlBusTest {

  @Before
  fun setUp() {
    OutsideControlBus.resetForTesting()
  }

  @After
  fun tearDown() {
    OutsideControlBus.resetForTesting()
  }

  @Test
  fun setServiceRunning_updatesRunningAndStatus() {
    OutsideControlBus.setServiceRunning(true)
    assertTrue(OutsideControlBus.state.value.isServiceRunning)
    assertEquals("Outside Control Active", OutsideControlBus.state.value.statusText)

    OutsideControlBus.setServiceRunning(false)
    assertFalse(OutsideControlBus.state.value.isServiceRunning)
    assertEquals("Stopped", OutsideControlBus.state.value.statusText)
  }

  @Test
  fun triggerKillSwitch_blocksListeningUntilCleared() {
    var listenCount = 0
    var killCount = 0
    OutsideControlBus.onListenRequested = { listenCount++ }
    OutsideControlBus.onKillSwitchTriggered = { killCount++ }

    OutsideControlBus.setListening(true)
    assertTrue(OutsideControlBus.state.value.isListening)
    assertEquals(1, listenCount)

    OutsideControlBus.triggerKillSwitch()
    assertFalse(OutsideControlBus.state.value.isListening)
    assertTrue(OutsideControlBus.state.value.isKillSwitchTripped)
    assertEquals(1, killCount)

    // Subsequent listen attempts are ignored while kill switch is active
    OutsideControlBus.setListening(true)
    assertFalse(OutsideControlBus.state.value.isListening)
    assertEquals(1, listenCount)

    // Clearing kill switch re-enables listening
    OutsideControlBus.clearKillSwitch()
    assertFalse(OutsideControlBus.state.value.isKillSwitchTripped)
    OutsideControlBus.setListening(true)
    assertTrue(OutsideControlBus.state.value.isListening)
    assertEquals(2, listenCount)
  }
}
