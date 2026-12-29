package com.example.multiagent.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceActionLockGateTest {

  @Test
  fun evaluate_allowsWhenUnenrolledAndHealthy() {
    val decision =
      VoiceActionLockGate.evaluate(
        action = ProtectedAction.OUTBOUND_CALL,
        enrolledSampleCount = 0,
        linkedToSession = false,
        verifiedPayload = null,
        isKeyUnavailable = false,
        hasIntegrityError = false,
      )
    assertTrue(decision is VoiceLockDecision.Allow)
  }

  @Test
  fun evaluate_allowsFreshVerifiedSessionWithinTtl() {
    val now = 1_000_000L
    val decision =
      VoiceActionLockGate.evaluate(
        action = ProtectedAction.OUTBOUND_SMS,
        enrolledSampleCount = 2,
        linkedToSession = true,
        verifiedPayload =
          VoiceVerificationPayload(
            verified = true,
            lastVerifiedAtMs = now - 5 * 60_000L,
          ),
        isKeyUnavailable = false,
        hasIntegrityError = false,
        nowMs = now,
      )
    assertTrue(decision is VoiceLockDecision.Allow)
  }

  @Test
  fun evaluate_requiresVerificationWhenSessionExpired() {
    val now = 2_000_000L
    val decision =
      VoiceActionLockGate.evaluate(
        action = ProtectedAction.SECURITY_SETTINGS,
        enrolledSampleCount = 2,
        linkedToSession = true,
        verifiedPayload =
          VoiceVerificationPayload(
            verified = true,
            lastVerifiedAtMs = now - VoiceActionLockGate.DEFAULT_SESSION_TTL_MS - 1_000L,
          ),
        isKeyUnavailable = false,
        hasIntegrityError = false,
        nowMs = now,
      )
    assertTrue(decision is VoiceLockDecision.RequireVerification)
    val req = decision as VoiceLockDecision.RequireVerification
    assertEquals(ProtectedAction.SECURITY_SETTINGS, req.action)
    assertFalse(req.isLockedOut)
    assertFalse(req.needsKeyRotation)
  }

  @Test
  fun evaluate_reportsLockoutAndRemainingSeconds() {
    val now = 500_000L
    val decision =
      VoiceActionLockGate.evaluate(
        action = ProtectedAction.OUTBOUND_CALL,
        enrolledSampleCount = 2,
        linkedToSession = true,
        verifiedPayload =
          VoiceVerificationPayload(
            verified = false,
            consecutiveFailures = 5,
            lockoutUntilMs = now + 120_000L,
          ),
        isKeyUnavailable = false,
        hasIntegrityError = false,
        nowMs = now,
      )
    assertTrue(decision is VoiceLockDecision.RequireVerification)
    val req = decision as VoiceLockDecision.RequireVerification
    assertTrue(req.isLockedOut)
    assertEquals(120L, req.lockoutRemainingSec)
  }

  @Test
  fun evaluate_triggersKeyRotationWhenKeyUnavailableOnSecondDevice() {
    val decision =
      VoiceActionLockGate.evaluate(
        action = ProtectedAction.OUTBOUND_CALL,
        enrolledSampleCount = 2,
        linkedToSession = true,
        verifiedPayload = null,
        isKeyUnavailable = true,
        hasIntegrityError = false,
      )
    assertTrue(decision is VoiceLockDecision.RequireVerification)
    assertTrue((decision as VoiceLockDecision.RequireVerification).needsKeyRotation)
  }

  @Test
  fun evaluate_requiresVerificationOnIntegrityError() {
    val decision =
      VoiceActionLockGate.evaluate(
        action = ProtectedAction.SECURITY_SETTINGS,
        enrolledSampleCount = 0,
        linkedToSession = true,
        verifiedPayload = null,
        isKeyUnavailable = false,
        hasIntegrityError = true,
      )
    assertTrue(decision is VoiceLockDecision.RequireVerification)
  }

  @Test
  fun evaluate_requiresVerificationEveryActionWhenTtlIsZero() {
    val now = 3_000_000L
    val decision =
      VoiceActionLockGate.evaluate(
        action = ProtectedAction.OUTBOUND_CALL,
        enrolledSampleCount = 2,
        linkedToSession = true,
        verifiedPayload =
          VoiceVerificationPayload(
            verified = true,
            lastVerifiedAtMs = now,
          ),
        isKeyUnavailable = false,
        hasIntegrityError = false,
        nowMs = now,
        sessionTtlMs = VoiceLockTtlOption.EVERY_ACTION.durationMs,
      )
    assertTrue(decision is VoiceLockDecision.RequireVerification)
    val req = decision as VoiceLockDecision.RequireVerification
    assertEquals(ProtectedAction.OUTBOUND_CALL, req.action)
    assertTrue(req.reasonBn.contains("প্রতিবার"))
  }

  @Test
  fun ttlOption_fromMinutesDefaultsToFifteenMinForUnknownValues() {
    assertEquals(VoiceLockTtlOption.EVERY_ACTION, VoiceLockTtlOption.fromMinutes(0))
    assertEquals(VoiceLockTtlOption.FIVE_MIN, VoiceLockTtlOption.fromMinutes(5))
    assertEquals(VoiceLockTtlOption.FIFTEEN_MIN, VoiceLockTtlOption.fromMinutes(15))
    assertEquals(VoiceLockTtlOption.THIRTY_MIN, VoiceLockTtlOption.fromMinutes(30))
    assertEquals(VoiceLockTtlOption.FIFTEEN_MIN, VoiceLockTtlOption.fromMinutes(999))
  }
}

