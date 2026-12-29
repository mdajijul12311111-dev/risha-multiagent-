package com.example.multiagent.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceBiometricLinkerTest {

  @Test
  fun computeSampleHash_isDeterministicAndBindsToUidAndPersona() {
    val salt = "0123456789abcdef0123456789abcdef"
    val h1 = VoiceBiometricLinker.computeSampleHash("uid_alice", "FEMALE", salt, "Elena wake up")
    val h2 = VoiceBiometricLinker.computeSampleHash("uid_alice", "elena", salt, "  elena   wake UP  ")
    val hOtherUid = VoiceBiometricLinker.computeSampleHash("uid_bob", "FEMALE", salt, "Elena wake up")
    val hOtherPersona = VoiceBiometricLinker.computeSampleHash("uid_alice", "MALE", salt, "Elena wake up")

    assertTrue(VoiceBiometricLinker.isValidSampleHash(h1))
    assertEquals(h1, h2)
    assertNotEquals(h1, hOtherUid)
    assertNotEquals(h1, hOtherPersona)
  }

  @Test
  fun verifySampleMatch_matchesCorrectUserAndPersonaOnly() {
    val salt = VoiceBiometricLinker.generateSaltHex()
    assertTrue(VoiceBiometricLinker.isValidSaltHex(salt))

    val enrolled =
      listOf(VoiceBiometricLinker.computeSampleHash("uid_alice", "FEMALE", salt, "My Elena key"))

    assertTrue(
      VoiceBiometricLinker.verifySampleMatch("uid_alice", "FEMALE", salt, "my elena key", enrolled)
    )
    assertFalse(
      VoiceBiometricLinker.verifySampleMatch("uid_bob", "FEMALE", salt, "my elena key", enrolled)
    )
    assertFalse(
      VoiceBiometricLinker.verifySampleMatch("uid_alice", "MALE", salt, "my elena key", enrolled)
    )
  }

  @Test
  fun evaluateSessionStatus_returnsExpectedSecurityTier() {
    assertEquals(
      BiometricSessionTier.UNENROLLED,
      VoiceBiometricLinker.evaluateSessionStatus("u1", "FEMALE", sampleCount = 0, linkedToSession = true).tier,
    )
    assertEquals(
      BiometricSessionTier.PARTIAL,
      VoiceBiometricLinker.evaluateSessionStatus("u1", "FEMALE", sampleCount = 1, linkedToSession = true).tier,
    )
    assertEquals(
      BiometricSessionTier.VERIFIED_LINKED,
      VoiceBiometricLinker.evaluateSessionStatus("u1", "MALE", sampleCount = 2, linkedToSession = true).tier,
    )
  }
}
