package com.example.multiagent.voice

import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceVerificationCryptoTest {

  private class InMemoryKeyProvider(
    private val keyIdPrefix: String = "ak_test_v1_",
  ) : VoiceVerificationKeyProvider {
    private val keys = mutableMapOf<String, SecretKey>()

    override fun getOrCreateKey(userId: String): VoiceVerificationKeyMaterial {
      val keyId = "$keyIdPrefix$userId".take(64)
      val key =
        keys.getOrPut(keyId) {
          KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        }
      return VoiceVerificationKeyMaterial(keyId = keyId, secretKey = key)
    }

    override fun findKeyById(userId: String, keyId: String): SecretKey? = keys[keyId]

    fun clear() = keys.clear()
  }

  @Test
  fun encryptAndDecrypt_roundTripPreservesPayload() {
    val provider = InMemoryKeyProvider()
    val crypto = VoiceVerificationCrypto(provider)
    val payload =
      VoiceVerificationPayload(
        verified = true,
        persona = "MALE",
        sampleCountSnapshot = 3,
        lastVerifiedAtMs = 1_735_000_000_000L,
        consecutiveFailures = 0,
        lockoutUntilMs = 0L,
        sessionNonce = "nonce_abc_123",
      )

    val envelope = crypto.encrypt(userId = "uid_alice", payload = payload)
    assertEquals("AES-256-GCM", envelope.algorithm)
    assertEquals(1L, envelope.schemaVersion)
    assertEquals("ACTIVE", envelope.payloadState)
    assertEquals(64, envelope.aadDigestHex.length)

    val result = crypto.decrypt(envelope, expectedUserId = "uid_alice")
    assertTrue(result is VerificationDecryptResult.Success)
    assertEquals(payload, (result as VerificationDecryptResult.Success).payload)
  }

  @Test
  fun decrypt_rejectsCrossUserOrTamperedCiphertext() {
    val provider = InMemoryKeyProvider()
    val crypto = VoiceVerificationCrypto(provider)
    val payload = VoiceVerificationPayload(verified = true, persona = "FEMALE", sampleCountSnapshot = 2)
    val envelope = crypto.encrypt(userId = "uid_alice", payload = payload)

    // Cross-user transplant must fail
    val wrongUser = crypto.decrypt(envelope, expectedUserId = "uid_bob")
    assertTrue(wrongUser is VerificationDecryptResult.TamperedOrCorrupted)

    // Flipping a single character in ciphertext must fail GCM auth tag verification
    val rawCipher = Base64Codec.decode(envelope.ciphertextBase64)!!
    rawCipher[0] = (rawCipher[0].toInt() xor 0xFF).toByte()
    val tampered = envelope.copy(ciphertextBase64 = Base64Codec.encode(rawCipher))
    val tamperedResult = crypto.decrypt(tampered, expectedUserId = "uid_alice")
    assertTrue(tamperedResult is VerificationDecryptResult.TamperedOrCorrupted)

    // Tampered AAD digest must fail
    val badAad = envelope.copy(aadDigestHex = "0".repeat(64))
    assertTrue(crypto.decrypt(badAad, expectedUserId = "uid_alice") is VerificationDecryptResult.TamperedOrCorrupted)
  }

  @Test
  fun decrypt_returnsKeyUnavailableWhenDeviceKeyMissing() {
    val provider = InMemoryKeyProvider()
    val crypto = VoiceVerificationCrypto(provider)
    val envelope = crypto.encrypt(userId = "uid_alice", payload = VoiceVerificationPayload(verified = true))

    provider.clear()
    val result = crypto.decrypt(envelope, expectedUserId = "uid_alice")
    assertTrue(result is VerificationDecryptResult.KeyUnavailable)
  }

  @Test
  fun nextPayloadAfterAttempt_locksAfterFiveFailuresAndResetsOnSuccess() {
    val now = 100_000L
    var current: VoiceVerificationPayload? = null
    repeat(4) {
      val next =
        VoiceVerificationCrypto.nextPayloadAfterAttempt(
          previous = current,
          persona = "FEMALE",
          sampleCount = 2,
          matched = false,
          nowMs = now,
        )
      assertFalse(next.verified)
      assertEquals(0L, next.lockoutUntilMs)
      current = next
    }

    val locked =
      VoiceVerificationCrypto.nextPayloadAfterAttempt(
        previous = current,
        persona = "FEMALE",
        sampleCount = 2,
        matched = false,
        nowMs = now,
      )
    assertEquals(5, locked.consecutiveFailures)
    assertEquals(now + VoiceVerificationCrypto.LOCKOUT_DURATION_MS, locked.lockoutUntilMs)

    val crypto = VoiceVerificationCrypto(InMemoryKeyProvider())
    val lockedEnv = crypto.encrypt(userId = "uid_alice", payload = locked)
    assertEquals("LOCKED", lockedEnv.payloadState)

    val recovered =
      VoiceVerificationCrypto.nextPayloadAfterAttempt(
        previous = locked,
        persona = "FEMALE",
        sampleCount = 2,
        matched = true,
        nowMs = now + VoiceVerificationCrypto.LOCKOUT_DURATION_MS + 1_000L,
      )
    assertTrue(recovered.verified)
    assertEquals(0, recovered.consecutiveFailures)
    assertEquals(0L, recovered.lockoutUntilMs)
  }

  @Test
  fun base64Codec_matchesRfc4648VectorsAndRejectsInvalidInput() {
    val vectors =
      listOf(
        "" to "",
        "f" to "Zg==",
        "fo" to "Zm8=",
        "foo" to "Zm9v",
        "foob" to "Zm9vYg==",
        "fooba" to "Zm9vYmE=",
        "foobar" to "Zm9vYmFy",
      )
    for ((raw, expected) in vectors) {
      val bytes = raw.toByteArray(Charsets.UTF_8)
      assertEquals(expected, Base64Codec.encode(bytes))
      assertArrayEquals(bytes, Base64Codec.decode(expected))
    }
    assertNull(Base64Codec.decode("abc"))
    assertNull(Base64Codec.decode("ab*d"))
    assertNull(Base64Codec.decode("a=b="))
  }
}
