package com.example.multiagent.step3

import com.example.multiagent.ui.SystemOverviewState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OutsideSignalBusTest {

  @After
  fun tearDown() {
    OutsideSignalBus.resetForTesting()
  }

  @Test
  fun signalBus_blocksListenWhenKillActiveUntilCleared() {
    OutsideSignalBus.resetForTesting()
    var listenCalls = 0
    var killCalls = 0
    OutsideSignalBus.onTriggerListen = { listenCalls++ }
    OutsideSignalBus.onTriggerKill = { killCalls++ }

    OutsideSignalBus.setRunning(true)
    assertTrue(OutsideSignalBus.state.value.running)

    OutsideSignalBus.setListening(true)
    assertTrue(OutsideSignalBus.state.value.listening)
    assertEquals(1, listenCalls)

    OutsideSignalBus.triggerKill()
    assertFalse(OutsideSignalBus.state.value.listening)
    assertTrue(OutsideSignalBus.state.value.stoppedByKill)
    assertEquals(1, killCalls)

    OutsideSignalBus.setListening(true)
    assertFalse(OutsideSignalBus.state.value.listening)
    assertEquals(1, listenCalls)

    OutsideSignalBus.clearKill()
    assertFalse(OutsideSignalBus.state.value.stoppedByKill)
    OutsideSignalBus.setListening(true)
    assertTrue(OutsideSignalBus.state.value.listening)
    assertEquals(2, listenCalls)
  }

  @Test
  fun systemOverviewState_holdsDefaultsAndSummaryValues() {
    val state =
      SystemOverviewState(
        micCurrentState = "Listening",
        outsideServiceRunning = true,
        outsideTriggersReady = true,
        recentSummary = listOf("রিশা: ইউটিউব খুলে দিয়েছি"),
      )
    assertEquals("Listening", state.micCurrentState)
    assertTrue(state.outsideServiceRunning)
    assertTrue(state.outsideTriggersReady)
    assertEquals(1, state.recentSummary.size)
  }
}
