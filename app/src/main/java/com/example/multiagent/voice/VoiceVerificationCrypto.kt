package com.example.multiagent.voice

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class VerificationPayloadState(val wireValue: String, val labelBn: String) {
  ACTIVE("ACTIVE", "সক্রিয়"),
  LOCKED("LOCKED", "লকড (অতিরিক্ত ভুল চেষ্টা)"),
  REVOKED("REVOKED", "বাতিল");

  companion object {
    fun fromWire(raw: String?): VerificationPayloadState =
      entries.firstOrNull { it.wireValue == raw?.uppercase() } ?: ACTIVE
  }
}

data class VoiceVerificationPayload(
  val verified: Boolean = false,
  val persona: String = "FEMALE",
  val sampleCountSnapshot: Int = 0,
  val lastVerifiedAtMs: Long = 0L,
  val consecutiveFailures: Int = 0,
  val lockoutUntilMs: Long = 0L,
  val sessionNonce: String = "",
)

data class EncryptedVerificationEnvelope(
  val userId: String,
  val schemaVersion: Long,
  val keyId: String,
  val algorithm: String,
  val ivBase64: String,
  val ciphertextBase64: String,
  val aadDigestHex: String,
  val payloadState: String,
)

data class VoiceVerificationKeyMaterial(
  val keyId: String,
  val secretKey: SecretKey,
)

interface VoiceVerificationKeyProvider {
  fun getOrCreateKey(userId: String): VoiceVerificationKeyMaterial
  fun findKeyById(userId: String, keyId: String): SecretKey?
}

sealed interface VerificationDecryptResult {
  data class Success(val payload: VoiceVerificationPayload) : VerificationDecryptResult
  data class KeyUnavailable(val keyId: String) : VerificationDecryptResult
  data class TamperedOrCorrupted(val reason: String) : VerificationDecryptResult
}

/**
 * Hardware/AndroidKeyStore-backed per-user AES-256-GCM key provider.
 * Uses a SHA-256 prefix of the Firebase Auth UID for the alias so raw UIDs never appear in keystore metadata.
 */
class AndroidKeystoreKeyProvider : VoiceVerificationKeyProvider {
  override fun getOrCreateKey(userId: String): VoiceVerificationKeyMaterial {
    require(userId.isNotBlank()) { "Authenticated userId is required for keystore lookup." }
    val alias = aliasFor(userId)
    val keyId = keyIdFor(userId)
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    val existing = keyStore.getKey(alias, null) as? SecretKey
    if (existing != null) {
      return VoiceVerificationKeyMaterial(keyId = keyId, secretKey = existing)
    }
    val keyGenerator =
      KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
    val spec =
      KeyGenParameterSpec.Builder(
        alias,
        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
      )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    keyGenerator.init(spec)
    return VoiceVerificationKeyMaterial(keyId = keyId, secretKey = keyGenerator.generateKey())
  }

  override fun findKeyById(userId: String, keyId: String): SecretKey? {
    if (userId.isBlank() || keyId != keyIdFor(userId)) return null
    val alias = aliasFor(userId)
    val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
    return keyStore.getKey(alias, null) as? SecretKey
  }

  private fun aliasFor(userId: String): String = "multiagent_voice_verify_v1_${uidShortHash(userId)}"

  private fun keyIdFor(userId: String): String = "ak_v1_${uidShortHash(userId)}"

  private fun uidShortHash(userId: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(userId.toByteArray(Charsets.UTF_8))
    return VoiceVerificationCrypto.toHexLower(digest).take(16)
  }

  private companion object {
    const val ANDROID_KEYSTORE = "AndroidKeyStore"
  }
}

/**
 * Pure AES-256-GCM envelope encryptor/decryptor binding userId, documentId, schemaVersion, and keyId via AAD.
 * Compatible with API 24+ and JVM unit tests (no android.util.Base64 or java.util.Base64 dependency).
 */
class VoiceVerificationCrypto(
  private val keyProvider: VoiceVerificationKeyProvider,
) {
  private val secureRandom = SecureRandom()

  fun encrypt(
    userId: String,
    payload: VoiceVerificationPayload,
    docId: String = DEFAULT_DOC_ID,
    schemaVersion: Long = SCHEMA_VERSION,
    overrideState: VerificationPayloadState? = null,
  ): EncryptedVerificationEnvelope {
    require(userId.isNotBlank()) { "Authenticated userId is required." }
    val keyMaterial = keyProvider.getOrCreateKey(userId)
    require(KEY_ID_REGEX.matches(keyMaterial.keyId)) { "Invalid encryption keyId." }

    val normalizedPayload =
      payload.copy(
        persona = VoiceBiometricLinker.normalizePersona(payload.persona),
        sampleCountSnapshot = payload.sampleCountSnapshot.coerceIn(0, VoiceBiometricLinker.MAX_STORED_SAMPLES),
        consecutiveFailures = payload.consecutiveFailures.coerceIn(0, MAX_FAILURE_COUNT),
        sessionNonce = payload.sessionNonce.ifBlank { generateNonceHex() },
      )
    val plaintext = encodePayloadJson(normalizedPayload).toByteArray(Charsets.UTF_8)

    val iv = ByteArray(GCM_IV_BYTES)
    secureRandom.nextBytes(iv)
    val aad = buildAad(userId, docId, schemaVersion, keyMaterial.keyId)

    val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, keyMaterial.secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
    cipher.updateAAD(aad)
    val ciphertext = cipher.doFinal(plaintext)

    val resolvedState =
      overrideState
        ?: if (normalizedPayload.consecutiveFailures >= MAX_FAILURES_BEFORE_LOCKOUT &&
          normalizedPayload.lockoutUntilMs > 0L
        ) {
          VerificationPayloadState.LOCKED
        } else {
          VerificationPayloadState.ACTIVE
        }

    return EncryptedVerificationEnvelope(
      userId = userId,
      schemaVersion = schemaVersion,
      keyId = keyMaterial.keyId,
      algorithm = ALGORITHM_LABEL,
      ivBase64 = Base64Codec.encode(iv),
      ciphertextBase64 = Base64Codec.encode(ciphertext),
      aadDigestHex = sha256Hex(aad),
      payloadState = resolvedState.wireValue,
    )
  }

  fun decrypt(
    envelope: EncryptedVerificationEnvelope,
    expectedUserId: String,
    docId: String = DEFAULT_DOC_ID,
  ): VerificationDecryptResult {
    if (expectedUserId.isBlank() || envelope.userId != expectedUserId) {
      return VerificationDecryptResult.TamperedOrCorrupted("Envelope userId does not match active session.")
    }
    if (envelope.algorithm != ALGORITHM_LABEL) {
      return VerificationDecryptResult.TamperedOrCorrupted("Unsupported cipher algorithm: ${envelope.algorithm}")
    }
    if (envelope.schemaVersion != SCHEMA_VERSION) {
      return VerificationDecryptResult.TamperedOrCorrupted("Unsupported schema version: ${envelope.schemaVersion}")
    }
    if (!KEY_ID_REGEX.matches(envelope.keyId) || !HEX_64_REGEX.matches(envelope.aadDigestHex)) {
      return VerificationDecryptResult.TamperedOrCorrupted("Malformed keyId or AAD digest.")
    }

    val aad = buildAad(expectedUserId, docId, envelope.schemaVersion, envelope.keyId)
    val expectedAadDigest = sha256Hex(aad)
    if (
      !MessageDigest.isEqual(
        expectedAadDigest.toByteArray(Charsets.UTF_8),
        envelope.aadDigestHex.toByteArray(Charsets.UTF_8),
      )
    ) {
      return VerificationDecryptResult.TamperedOrCorrupted("AAD digest mismatch.")
    }

    val secretKey =
      keyProvider.findKeyById(expectedUserId, envelope.keyId)
        ?: return VerificationDecryptResult.KeyUnavailable(envelope.keyId)

    val iv =
      Base64Codec.decode(envelope.ivBase64)
        ?: return VerificationDecryptResult.TamperedOrCorrupted("Invalid IV Base64 encoding.")
    if (iv.size != GCM_IV_BYTES) {
      return VerificationDecryptResult.TamperedOrCorrupted("Unexpected GCM IV length: ${iv.size}")
    }

    val ciphertext =
      Base64Codec.decode(envelope.ciphertextBase64)
        ?: return VerificationDecryptResult.TamperedOrCorrupted("Invalid ciphertext Base64 encoding.")
    if (ciphertext.size < GCM_TAG_BYTES + 2) {
      return VerificationDecryptResult.TamperedOrCorrupted("Ciphertext too short.")
    }

    return try {
      val cipher = Cipher.getInstance(CIPHER_TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
      cipher.updateAAD(aad)
      val plaintext = cipher.doFinal(ciphertext)
      val payload =
        decodePayloadJson(String(plaintext, Charsets.UTF_8))
          ?: return VerificationDecryptResult.TamperedOrCorrupted("Decrypted JSON payload is malformed.")
      VerificationDecryptResult.Success(payload)
    } catch (_: AEADBadTagException) {
      VerificationDecryptResult.TamperedOrCorrupted("Authentication tag verification failed.")
    } catch (e: Exception) {
      VerificationDecryptResult.TamperedOrCorrupted(e.message ?: "Decryption error.")
    }
  }

  private fun generateNonceHex(): String {
    val bytes = ByteArray(NONCE_BYTES)
    secureRandom.nextBytes(bytes)
    return toHexLower(bytes)
  }

  private fun buildAad(
    userId: String,
    docId: String,
    schemaVersion: Long,
    keyId: String,
  ): ByteArray = "$userId|$docId|$schemaVersion|$keyId".toByteArray(Charsets.UTF_8)

  private fun sha256Hex(input: ByteArray): String =
    toHexLower(MessageDigest.getInstance("SHA-256").digest(input))

  companion object {
    const val DEFAULT_DOC_ID = "primary"
    const val SCHEMA_VERSION = 1L
    const val ALGORITHM_LABEL = "AES-256-GCM"
    const val MAX_FAILURES_BEFORE_LOCKOUT = 5
    const val LOCKOUT_DURATION_MS = 5 * 60_000L
    const val MAX_FAILURE_COUNT = 99
    private const val CIPHER_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BYTES = 16
    private const val GCM_TAG_BITS = 128
    private const val NONCE_BYTES = 12
    private val KEY_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,64}$")
    private val HEX_64_REGEX = Regex("^[a-f0-9]{64}$")

    fun nextPayloadAfterAttempt(
      previous: VoiceVerificationPayload?,
      persona: String,
      sampleCount: Int,
      matched: Boolean,
      nowMs: Long = System.currentTimeMillis(),
      newNonce: String = "",
    ): VoiceVerificationPayload {
      val safePersona = VoiceBiometricLinker.normalizePersona(persona)
      val boundedSamples = sampleCount.coerceIn(0, VoiceBiometricLinker.MAX_STORED_SAMPLES)
      return if (matched) {
        VoiceVerificationPayload(
          verified = true,
          persona = safePersona,
          sampleCountSnapshot = boundedSamples,
          lastVerifiedAtMs = nowMs,
          consecutiveFailures = 0,
          lockoutUntilMs = 0L,
          sessionNonce = newNonce,
        )
      } else {
        val nextFailures = ((previous?.consecutiveFailures ?: 0) + 1).coerceIn(1, MAX_FAILURE_COUNT)
        val lockoutUntil =
          if (nextFailures >= MAX_FAILURES_BEFORE_LOCKOUT) nowMs + LOCKOUT_DURATION_MS
          else 0L
        VoiceVerificationPayload(
          verified = false,
          persona = safePersona,
          sampleCountSnapshot = boundedSamples,
          lastVerifiedAtMs = previous?.lastVerifiedAtMs ?: 0L,
          consecutiveFailures = nextFailures,
          lockoutUntilMs = lockoutUntil,
          sessionNonce = newNonce,
        )
      }
    }

    internal fun encodePayloadJson(payload: VoiceVerificationPayload): String {
      val safePersona = escapeJson(payload.persona)
      val safeNonce = escapeJson(payload.sessionNonce)
      return buildString {
        append('{')
        append("\"verified\":").append(payload.verified).append(',')
        append("\"persona\":\"").append(safePersona).append("\",")
        append("\"sampleCountSnapshot\":").append(payload.sampleCountSnapshot).append(',')
        append("\"lastVerifiedAtMs\":").append(payload.lastVerifiedAtMs).append(',')
        append("\"consecutiveFailures\":").append(payload.consecutiveFailures).append(',')
        append("\"lockoutUntilMs\":").append(payload.lockoutUntilMs).append(',')
        append("\"sessionNonce\":\"").append(safeNonce).append('"')
        append('}')
      }
    }

    internal fun decodePayloadJson(json: String): VoiceVerificationPayload? {
      val trimmed = json.trim()
      if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) return null
      val verified = Regex("\"verified\"\\s*:\\s*(true|false)").find(trimmed)?.groupValues?.get(1)?.toBooleanStrictOrNull()
        ?: return null
      val persona = extractJsonString(trimmed, "persona") ?: return null
      val sampleCount = Regex("\"sampleCountSnapshot\"\\s*:\\s*(\\d+)").find(trimmed)?.groupValues?.get(1)?.toIntOrNull()
        ?: return null
      val lastVerifiedAt = Regex("\"lastVerifiedAtMs\"\\s*:\\s*(\\d+)").find(trimmed)?.groupValues?.get(1)?.toLongOrNull()
        ?: return null
      val failures = Regex("\"consecutiveFailures\"\\s*:\\s*(\\d+)").find(trimmed)?.groupValues?.get(1)?.toIntOrNull()
        ?: return null
      val lockoutUntil = Regex("\"lockoutUntilMs\"\\s*:\\s*(\\d+)").find(trimmed)?.groupValues?.get(1)?.toLongOrNull()
        ?: return null
      val nonce = extractJsonString(trimmed, "sessionNonce") ?: return null

      return VoiceVerificationPayload(
        verified = verified,
        persona = VoiceBiometricLinker.normalizePersona(persona),
        sampleCountSnapshot = sampleCount.coerceIn(0, VoiceBiometricLinker.MAX_STORED_SAMPLES),
        lastVerifiedAtMs = lastVerifiedAt,
        consecutiveFailures = failures.coerceIn(0, MAX_FAILURE_COUNT),
        lockoutUntilMs = lockoutUntil,
        sessionNonce = nonce,
      )
    }

    private fun escapeJson(value: String): String = buildString(value.length) {
      for (ch in value) {
        when (ch) {
          '\\' -> append("\\\\")
          '"' -> append("\\\"")
          '\n' -> append("\\n")
          '\r' -> append("\\r")
          '\t' -> append("\\t")
          else -> append(ch)
        }
      }
    }

    private fun extractJsonString(json: String, key: String): String? {
      val match = Regex("\"$key\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(json) ?: return null
      val raw = match.groupValues[1]
      val out = StringBuilder(raw.length)
      var i = 0
      while (i < raw.length) {
        val ch = raw[i]
        if (ch == '\\' && i + 1 < raw.length) {
          when (val esc = raw[i + 1]) {
            '\\' -> out.append('\\')
            '"' -> out.append('"')
            'n' -> out.append('\n')
            'r' -> out.append('\r')
            't' -> out.append('\t')
            else -> out.append(esc)
          }
          i += 2
        } else {
          out.append(ch)
          i++
        }
      }
      return out.toString()
    }

    internal fun toHexLower(bytes: ByteArray): String {
      val chars = CharArray(bytes.size * 2)
      val hex = "0123456789abcdef"
      for (i in bytes.indices) {
        val v = bytes[i].toInt() and 0xFF
        chars[i * 2] = hex[v ushr 4]
        chars[i * 2 + 1] = hex[v and 0x0F]
      }
      return String(chars)
    }
  }
}

/**
 * Minimal dependency-free RFC 4648 Base64 codec (no line wrapping).
 * Works identically on Android API 24+ and JVM unit tests.
 */
internal object Base64Codec {
  private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
  private val DECODE_TABLE =
    IntArray(128) { -1 }.apply {
      for (i in ALPHABET.indices) {
        this[ALPHABET[i].code] = i
      }
    }

  fun encode(data: ByteArray): String {
    if (data.isEmpty()) return ""
    val out = StringBuilder(((data.size + 2) / 3) * 4)
    var i = 0
    while (i < data.size) {
      val b0 = data[i].toInt() and 0xFF
      val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else 0
      val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else 0
      val remaining = data.size - i

      out.append(ALPHABET[b0 ushr 2])
      out.append(ALPHABET[((b0 and 0x03) shl 4) or (b1 ushr 4)])
      out.append(if (remaining > 1) ALPHABET[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
      out.append(if (remaining > 2) ALPHABET[b2 and 0x3F] else '=')
      i += 3
    }
    return out.toString()
  }

  fun decode(encoded: String): ByteArray? {
    if (encoded.isEmpty()) return ByteArray(0)
    if (encoded.length % 4 != 0) return null
    val padding =
      when {
        encoded.endsWith("==") -> 2
        encoded.endsWith("=") -> 1
        else -> 0
      }
    val outLen = (encoded.length / 4) * 3 - padding
    if (outLen < 0) return null
    val out = ByteArray(outLen)
    var outIdx = 0
    var i = 0
    while (i < encoded.length) {
      val c0 = decodeChar(encoded[i]) ?: return null
      val c1 = decodeChar(encoded[i + 1]) ?: return null
      val c2Char = encoded[i + 2]
      val c3Char = encoded[i + 3]
      val c2 = if (c2Char == '=') 0 else decodeChar(c2Char) ?: return null
      val c3 = if (c3Char == '=') 0 else decodeChar(c3Char) ?: return null
      if ((c2Char == '=' && c3Char != '=') || ((c2Char == '=' || c3Char == '=') && i + 4 < encoded.length)) {
        return null
      }

      val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
      if (outIdx < outLen) out[outIdx++] = ((triple ushr 16) and 0xFF).toByte()
      if (outIdx < outLen) out[outIdx++] = ((triple ushr 8) and 0xFF).toByte()
      if (outIdx < outLen) out[outIdx++] = (triple and 0xFF).toByte()
      i += 4
    }
    return out
  }

  private fun decodeChar(ch: Char): Int? {
    val code = ch.code
    if (code >= DECODE_TABLE.size) return null
    val v = DECODE_TABLE[code]
    return if (v >= 0) v else null
  }
}
