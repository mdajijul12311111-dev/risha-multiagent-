package com.example.multiagent.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceLockGuardTest {

  @Test
  fun verifySpeakerReturnsNotEnrolledBeforeTwoSamples() {
    val guard = VoiceLockGuard(minMatchThreshold = 0.78f)

    assertFalse(guard.isEnrolled())
    assertTrue(guard.enrollSample("v1:0.25,0.50,0.75"))
    assertFalse(guard.isEnrolled())

    val result = guard.verifySpeaker(similarityScore = 0.95f)
    assertEquals(VoiceAuthStatus.NOT_ENROLLED, result.status)
    assertEquals(0f, result.score, 0.0001f)
  }

  @Test
  fun enrollSampleRejectsShortFingerprint() {
    val guard = VoiceLockGuard()

    assertFalse(guard.enrollSample("   "))
    assertFalse(guard.enrollSample("abc"))
    assertFalse(guard.isEnrolled())
  }

  @Test
  fun verifySpeakerRejectsShortOrNoisyUtterance() {
    val guard = VoiceLockGuard(minMatchThreshold = 0.78f)
    assertTrue(guard.enrollSample("sample_owner_01"))
    assertTrue(guard.enrollSample("sample_owner_02"))
    assertTrue(guard.isEnrolled())

    val result = guard.verifySpeaker(similarityScore = 0.90f, isSingleUtteranceTooShort = true)
    assertEquals(VoiceAuthStatus.SPOOF_OR_NOISE_REJECTED, result.status)
  }

  @Test
  fun verifySpeakerApprovesAtOrAboveThresholdAndRejectsBelow() {
    val guard = VoiceLockGuard(minMatchThreshold = 0.78f)
    guard.enrollSample("owner_fp_1")
    guard.enrollSample("owner_fp_2")

    val verified = guard.verifySpeaker(similarityScore = 0.85f)
    assertEquals(VoiceAuthStatus.VERIFIED_OWNER, verified.status)
    assertEquals(0.85f, verified.score, 0.0001f)

    val lowConf = guard.verifySpeaker(similarityScore = 0.62f)
    assertEquals(VoiceAuthStatus.LOW_CONFIDENCE, lowConf.status)
    assertEquals(0.62f, lowConf.score, 0.0001f)
  }

  @Test
  fun clearEnrollmentResetsOwnerProfile() {
    val guard = VoiceLockGuard()
    guard.enrollSample("owner_fp_1")
    guard.enrollSample("owner_fp_2")
    assertTrue(guard.isEnrolled())

    guard.clearEnrollment()
    assertFalse(guard.isEnrolled())
    assertEquals(VoiceAuthStatus.NOT_ENROLLED, guard.verifySpeaker(0.99f).status)
  }

  @Test
  fun voiceAcousticProfilerDetectsSilenceAsNoisyAndSimilarVoicesAsHighMatch() {
    val silence = ShortArray(16_000) { 0 }
    val silentSample = VoiceAcousticProfiler.analyzePcm(silence, durationMs = 1_500L)
    assertTrue(silentSample.isTooShortOrNoisy)

    val spokenA = ShortArray(16_000) { idx -> (kotlin.math.sin(idx * 0.09) * 9000).toInt().toShort() }
    val spokenB = ShortArray(16_000) { idx -> (kotlin.math.sin(idx * 0.092) * 8500).toInt().toShort() }
    val sampleA = VoiceAcousticProfiler.analyzePcm(spokenA, durationMs = 1_500L)
    val sampleB = VoiceAcousticProfiler.analyzePcm(spokenB, durationMs = 1_500L)

    assertFalse(sampleA.isTooShortOrNoisy)
    assertFalse(sampleB.isTooShortOrNoisy)
    val score = VoiceAcousticProfiler.computeSimilarity(listOf(sampleA.featureVector), sampleB.featureVector)
    assertTrue("Expected high acoustic similarity, got $score", score >= 0.78f)
  }
}
