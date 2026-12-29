package com.example.multiagent.voice

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

enum class BiometricSessionTier(val labelBn: String) {
  UNENROLLED("এনরোল হয়নি"),
  PARTIAL("আংশিক এনরোল (আরও স্যাম্পল দরকার)"),
  VERIFIED_LINKED("Firebase সেশনের সাথে ভয়েস লক যুক্ত"),
}

data class PersonaSessionSecurityStatus(
  val linkedUid: String,
  val persona: String,
  val sampleCount: Int,
  val requiredSamples: Int = VoiceBiometricLinker.MIN_REQUIRED_SAMPLES,
  val linkedToSession: Boolean,
  val tier: BiometricSessionTier,
)

object VoiceBiometricLinker {
  const val MIN_REQUIRED_SAMPLES = 2
  const val MAX_STORED_SAMPLES = 10
  private const val SALT_BYTES = 16
  private val HEX_64_REGEX = Regex("^[a-f0-9]{64}$")
  private val HEX_SALT_REGEX = Regex("^[a-f0-9]{16,64}$")

  private val secureRandom = SecureRandom()

  fun generateSaltHex(): String {
    val bytes = ByteArray(SALT_BYTES)
    secureRandom.nextBytes(bytes)
    return bytes.toHexLower()
  }

  fun normalizeSamplePhrase(raw: String): String {
    return raw.trim()
      .lowercase(Locale.ROOT)
      .replace(Regex("\\s+"), " ")
  }

  fun computeSampleHash(
    userId: String,
    persona: String,
    saltHex: String,
    rawSample: String,
  ): String {
    require(userId.isNotBlank()) { "Authenticated userId is required for voice biometric binding." }
    require(isValidSaltHex(saltHex)) { "Invalid salt format." }
    val normalized = normalizeSamplePhrase(rawSample)
    require(normalized.length >= 3) { "Voice sample phrase must be at least 3 characters." }
    val safePersona = normalizePersona(persona)
    val material = "$userId|$safePersona|$saltHex|$normalized".toByteArray(Charsets.UTF_8)
    val digest = MessageDigest.getInstance("SHA-256").digest(material)
    return digest.toHexLower()
  }

  fun verifySampleMatch(
    userId: String,
    persona: String,
    saltHex: String,
    rawSample: String,
    storedHashes: List<String>,
  ): Boolean {
    if (userId.isBlank() || storedHashes.isEmpty() || !isValidSaltHex(saltHex)) return false
    val normalized = normalizeSamplePhrase(rawSample)
    if (normalized.length < 3) return false
    val candidatePersonas =
      if (normalizePersona(persona) == "BOTH") listOf("BOTH", "FEMALE", "MALE")
      else listOf(normalizePersona(persona), "BOTH")

    for (targetPersona in candidatePersonas) {
      val computedHex = computeSampleHash(userId, targetPersona, saltHex, normalized)
      val computedBytes = computedHex.toByteArray(Charsets.UTF_8)
      for (stored in storedHashes) {
        if (HEX_64_REGEX.matches(stored)) {
          if (MessageDigest.isEqual(computedBytes, stored.toByteArray(Charsets.UTF_8))) {
            return true
          }
        }
      }
    }
    return false
  }

  fun normalizePersona(raw: String): String =
    when (raw.trim().uppercase(Locale.ROOT)) {
      "MALE", "ETHAN" -> "MALE"
      "BOTH" -> "BOTH"
      else -> "FEMALE"
    }

  fun isValidSampleHash(hash: String): Boolean = HEX_64_REGEX.matches(hash)

  fun isValidSaltHex(saltHex: String): Boolean = HEX_SALT_REGEX.matches(saltHex)

  fun evaluateSessionStatus(
    userId: String,
    persona: String,
    sampleCount: Int,
    linkedToSession: Boolean,
  ): PersonaSessionSecurityStatus {
    val tier =
      when {
        sampleCount <= 0 -> BiometricSessionTier.UNENROLLED
        sampleCount < MIN_REQUIRED_SAMPLES || !linkedToSession -> BiometricSessionTier.PARTIAL
        else -> BiometricSessionTier.VERIFIED_LINKED
      }
    return PersonaSessionSecurityStatus(
      linkedUid = userId,
      persona = normalizePersona(persona),
      sampleCount = sampleCount.coerceAtLeast(0),
      requiredSamples = MIN_REQUIRED_SAMPLES,
      linkedToSession = linkedToSession,
      tier = tier,
    )
  }

  private fun ByteArray.toHexLower(): String {
    val chars = CharArray(size * 2)
    val hex = "0123456789abcdef"
    for (i in indices) {
      val v = this[i].toInt() and 0xFF
      chars[i * 2] = hex[v ushr 4]
      chars[i * 2 + 1] = hex[v and 0x0F]
    }
    return String(chars)
  }
}
