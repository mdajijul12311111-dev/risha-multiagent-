package com.example.multiagent.patch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfPatchPlannerTest {

  private val planner = SelfPatchPlanner()

  @Test
  fun planFromCommand_mapsElenaAndEthanToSafeRuntimeConfig() {
    val elenaPatch = planner.planFromCommand("প্রোফাইল Elena করো", "p1")
    assertEquals(PatchTarget.RUNTIME_CONFIG, elenaPatch.target)
    assertFalse(elenaPatch.requiresHumanApproval)
    assertTrue(elenaPatch.payload.contains("\"ELENA\""))
    assertTrue(elenaPatch.payload.contains("\"VIOLET_GOLD\""))

    val legacyElenaPatch = planner.planFromCommand("রিসা চালু করো", "p2")
    assertEquals(PatchTarget.RUNTIME_CONFIG, legacyElenaPatch.target)
    assertTrue(legacyElenaPatch.payload.contains("\"ELENA\""))

    val ethanPatch = planner.planFromCommand("Switch to Ethan", "p3")
    assertEquals(PatchTarget.RUNTIME_CONFIG, ethanPatch.target)
    assertFalse(ethanPatch.requiresHumanApproval)
    assertTrue(ethanPatch.payload.contains("\"ETHAN\""))
    assertTrue(ethanPatch.payload.contains("\"CYAN_BLUE\""))
  }

  @Test
  fun planFromCommand_createsReviewOnlyCodeProposalWithSanitizedNewlines() {
    val proposal = planner.planFromCommand("Add new screen\n// injected line", "c1")
    assertEquals(PatchTarget.CODE_PROPOSAL, proposal.target)
    assertTrue(proposal.requiresHumanApproval)
    val lines = proposal.payload.lines()
    assertEquals(2, lines.size)
    assertTrue(lines[1].startsWith("// Prompt: Add new screen // injected line"))
  }
}
