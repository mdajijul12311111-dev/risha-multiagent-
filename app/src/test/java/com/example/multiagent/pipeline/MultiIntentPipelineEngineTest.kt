package com.example.multiagent.pipeline

import com.example.multiagent.emotion.RisaEmotion
import com.example.multiagent.messaging.MessagePlatform
import com.example.multiagent.step1.SystemUtilityRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiIntentPipelineEngineTest {

  @Test
  fun compoundMoodMusicAndMessageCommandRunsFullSevenStepPlan() {
    val input =
      "Risa, আমার মনটা ভালো নেই, ইউটিউবে একটা মন ভালো করার মতো গান চালিয়ে দাও আর আম্মুকে মেসেজ দাও যে আমি বাসায় আছি।"
    val plan = MultiIntentPipelineEngine.buildActionPlan(context = null, rawText = input)

    assertEquals(RisaEmotion.EMPATHY, plan.emotion)
    assertTrue(plan.hasAnyToolAction)
    assertTrue(plan.utilityRequests.any { it is SystemUtilityRequest.Search && it.onYoutube })

    val msg = plan.messageRequest
    assertNotNull(msg)
    assertEquals(MessagePlatform.SMS, msg?.platform)
    assertEquals("আম্মু", msg?.rawTarget)
    assertEquals("আমি বাসায় আছি", msg?.bodyText)

    assertEquals(7, plan.trace.size)
    assertTrue(plan.toolCallJsonSummary.contains("EMPATHY"))
    assertTrue(plan.toolCallJsonSummary.contains("youtube_search"))
    assertTrue(plan.toolCallJsonSummary.contains("send_message_draft"))
    assertTrue(plan.ttsPitch < 1.0f)
    assertTrue(plan.ttsRate < 1.0f)
    assertTrue(plan.empatheticReplyBn.contains("মন খারাপ করবেন না"))
  }
}
