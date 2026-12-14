package com.example.multiagent.flow

import com.example.multiagent.character.CharacterActivity
import com.example.multiagent.character.RenderTier
import com.example.multiagent.character.VoiceGender
import org.junit.Assert.assertEquals
import org.junit.Test

class RishaCleanCoreFlowTest {

  @Test
  fun defaultCoreStateStartsInCalibratingStageWithRishaDefaults() {
    val state = RishaCoreState()
    assertEquals("রিশা", state.assistantName)
    assertEquals("আপনি", state.userCallName)
    assertEquals(RishaStage.CALIBRATING, state.stage)
    assertEquals(VoiceGender.FEMALE, state.gender)
    assertEquals(CharacterActivity.IDLE, state.activity)
    assertEquals(RenderTier.HIGH_2K, state.tier)
  }

  @Test
  fun stageTransitionsFromCalibratingToReadyMain() {
    val initial = RishaCoreState(stage = RishaStage.CALIBRATING)
    val ready = initial.copy(stage = RishaStage.READY_MAIN, statusText = "রিশা প্রস্তুত")
    assertEquals(RishaStage.READY_MAIN, ready.stage)
    assertEquals("রিশা প্রস্তুত", ready.statusText)
  }
}
