package com.example.multiagent.risha

import com.example.multiagent.character.CharacterActivity
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.AgentActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RishaJarvisProcessorTest {

  @Test
  fun enforcesKillSwitchVoiceLockAdultFilterAndWakeWord() {
    var now = 10_000L
    val guard = ActionGuard(clockMs = { now })
    val base = RishaUiState(isInitialized = true, ownerVoiceVerified = true)

    val noWake = processRishaJarvisCommand(base, "YouTube খোলো", guard)
    assertEquals("WAKE_MISS", noWake.updatedState.logs.last().tag)
    assertNull(noWake.approvedActionToExecute)

    val adult = processRishaJarvisCommand(base, "রিশা 18+ দেখাও", guard)
    assertEquals("SAFE_FILTER", adult.updatedState.logs.last().tag)
    assertNull(adult.approvedActionToExecute)

    val unverified =
      processRishaJarvisCommand(base.copy(ownerVoiceVerified = false), "রিশা খেলো", guard)
    assertEquals("VOICE_LOCK", unverified.updatedState.logs.last().tag)

    guard.isKillSwitchEnabled = true
    val killed = processRishaJarvisCommand(base, "রিশা খেলো", guard)
    assertEquals("BLOCKED", killed.updatedState.logs.last().tag)
  }

  @Test
  fun updatesActivitiesBusyModeAndApprovesYoutubeLaunchIncludingAvro() {
    var now = 10_000L
    val guard = ActionGuard(clockMs = { now })
    val base = RishaUiState(isInitialized = true, ownerVoiceVerified = true)

    val play = processRishaJarvisCommand(base, "রিশা খেলো", guard)
    assertEquals(CharacterActivity.PLAYING, play.updatedState.activity)
    assertEquals("MOTION", play.updatedState.logs.last().tag)

    val avroWalk = processRishaJarvisCommand(base, "risha ghuro", guard)
    assertEquals(CharacterActivity.WALKING, avroWalk.updatedState.activity)

    val eat = processRishaJarvisCommand(base, "রিশা খাও", guard)
    assertEquals(CharacterActivity.EATING, eat.updatedState.activity)

    val funMode = processRishaJarvisCommand(base, "risha moja", guard)
    assertEquals(CharacterActivity.FUN, funMode.updatedState.activity)

    val busy = processRishaJarvisCommand(base, "risha byasto", guard)
    assertTrue(busy.updatedState.busyMode)
    assertEquals("BUSY_MODE", busy.updatedState.logs.last().tag)

    val youtube = processRishaJarvisCommand(base, "risha youtube kholo", guard)
    assertNotNull(youtube.approvedActionToExecute)
    assertEquals(AgentActionType.OPEN_APP, youtube.approvedActionToExecute?.type)
    assertEquals("com.google.android.youtube", youtube.approvedActionToExecute?.target)
  }
}
