package com.example.multiagent.master

import com.example.multiagent.service.ContinuousVoiceForegroundService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RishaMasterEngineUnitTest {

  @Test
  fun masterActionGuard_blocksRemoteAndKillSwitch() {
    val guard = MasterActionGuard(maxPerMinute = 3)
    val remoteReq =
      MasterAgentActionRequest(
        type = MasterAgentActionType.OPEN_URL,
        source = MasterInputSource.REMOTE_UNVERIFIED,
        target = "https://example.com",
        summary = "Open site",
      )
    assertTrue(guard.evaluate(remoteReq, nowMs = 1_000L) is MasterGuardDecision.Block)

    val directReq =
      MasterAgentActionRequest(
        type = MasterAgentActionType.OPEN_URL,
        source = MasterInputSource.USER_DIRECT,
        target = "https://example.com",
        summary = "Open site",
      )
    assertEquals(MasterGuardDecision.Allow, guard.evaluate(directReq, nowMs = 1_000L))

    guard.isKillSwitchEnabled = true
    assertTrue(guard.evaluate(directReq, nowMs = 2_000L) is MasterGuardDecision.Block)
  }

  @Test
  fun masterActionGuard_requiresConfirmationAndEnforcesRateLimit() {
    val guard = MasterActionGuard(maxPerMinute = 2)
    val callReq =
      MasterAgentActionRequest(
        type = MasterAgentActionType.MAKE_CALL,
        source = MasterInputSource.USER_DIRECT,
        target = "+8801711000000",
        summary = "Call +8801711000000",
        requiresConfirmation = true,
      )
    assertTrue(guard.evaluate(callReq, nowMs = 10_000L) is MasterGuardDecision.RequireConfirmation)
    assertEquals(MasterGuardDecision.Allow, guard.approve(callReq, nowMs = 10_100L))
    assertEquals(MasterGuardDecision.Allow, guard.approve(callReq, nowMs = 10_200L))
    assertTrue(guard.approve(callReq, nowMs = 10_300L) is MasterGuardDecision.Block)
  }

  @Test
  fun adultContentGuard_blocksSensitiveQueriesAndAllowsSafeQueries() {
    assertTrue(MasterAdultContentGuard.isBlocked("রিশা nsfw ছবি দেখাও"))
    assertTrue(MasterAdultContentGuard.isBlocked("অশ্লীল ভিডিও"))
    assertFalse(MasterAdultContentGuard.isBlocked("রিশা আবহাওয়া কেমন?"))
  }

  @Test
  fun characterRole_detectsRishaAndRihadCorrectly() {
    assertTrue(CharacterRole.hasWakeName("হেই রিশা গান শোনাও"))
    assertTrue(CharacterRole.hasWakeName("hey rihad search weather"))
    assertFalse(CharacterRole.hasWakeName("আজকের খবর বলো"))

    assertEquals(
      CharacterRole.RIHAD,
      CharacterRole.detectFromText("রিহাদ, মেসেজ দাও", CharacterRole.RISHA),
    )
    assertEquals(
      CharacterRole.RISHA,
      CharacterRole.detectFromText("রিশা, কল দাও", CharacterRole.RIHAD),
    )
  }

  @Test
  fun contactResolver_extractsDirectDigitsAndCleansContactName() {
    assertEquals("+8801712345678", ContactResolver.extractDirectPhoneDigits("+880 1712 345 678"))
    assertNull(ContactResolver.extractDirectPhoneDigits("আমার বন্ধু রহিমকে"))
    assertEquals("বন্ধু রহিম", ContactResolver.cleanQueryName("আমার বন্ধু রহিমকে"))
  }

  @Test
  fun continuousVoiceService_extractsTypingAndClickTargets() {
    assertEquals(
      "হ্যালো কেমন আছো",
      ContinuousVoiceForegroundService.extractTypingPayload("টাইপ করো হ্যালো কেমন আছো"),
    )
    assertNull(ContinuousVoiceForegroundService.extractTypingPayload("রিশা গান শোনাও"))
    assertEquals("Send", ContinuousVoiceForegroundService.extractClickTarget("Send ক্লিক করো"))
    assertNull(ContinuousVoiceForegroundService.extractClickTarget("রিশা সময় কতো"))
  }
}
