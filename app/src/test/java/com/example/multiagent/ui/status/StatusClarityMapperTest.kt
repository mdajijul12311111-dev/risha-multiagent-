package com.example.multiagent.ui.status

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusClarityMapperTest {

  @Test
  fun resolve_prioritizesMissingMicThenKillSwitchThenListening() {
    val noMic =
      StatusClarityMapper.resolve(
        hasMicPermission = false,
        hasAccessibility = true,
        outsideServiceRunning = true,
        isListening = true,
        isKilledBySwitch = true,
      )
    assertEquals(SystemHealthState.PERMISSION_OR_SERVICE_MISSING, noMic.state)
    assertFalse(noMic.outsideTriggerReady)
    assertNotNull(noMic.missingIssueText)

    val killed =
      StatusClarityMapper.resolve(
        hasMicPermission = true,
        hasAccessibility = false,
        outsideServiceRunning = true,
        isListening = true,
        isKilledBySwitch = true,
      )
    assertEquals(SystemHealthState.KILLED_STOPPED, killed.state)
    assertTrue(killed.outsideTriggerReady)
    assertNull(killed.missingIssueText)

    val listening =
      StatusClarityMapper.resolve(
        hasMicPermission = true,
        hasAccessibility = true,
        outsideServiceRunning = false,
        isListening = true,
        isKilledBySwitch = false,
      )
    assertEquals(SystemHealthState.LISTENING_ACTIVE, listening.state)
    assertFalse(listening.outsideTriggerReady)
  }

  @Test
  fun resolve_standbyIncludesSoftAccessibilityWarningOnlyWhenDisconnected() {
    val standbyNoAcc =
      StatusClarityMapper.resolve(
        hasMicPermission = true,
        hasAccessibility = false,
        outsideServiceRunning = false,
        isListening = false,
        isKilledBySwitch = false,
      )
    assertEquals(SystemHealthState.STANDBY_READY, standbyNoAcc.state)
    assertNotNull(standbyNoAcc.missingIssueText)

    val standbyReady =
      StatusClarityMapper.resolve(
        hasMicPermission = true,
        hasAccessibility = true,
        outsideServiceRunning = true,
        isListening = false,
        isKilledBySwitch = false,
      )
    assertEquals(SystemHealthState.STANDBY_READY, standbyReady.state)
    assertTrue(standbyReady.outsideTriggerReady)
    assertNull(standbyReady.missingIssueText)
  }
}
