package com.example.multiagent.security

enum class VoiceAuthStatus {
  VERIFIED_OWNER,
  NOT_ENROLLED,
  LOW_CONFIDENCE,
  SPOOF_OR_NOISE_REJECTED,
}

data class VoiceVerificationResult(
  val status: VoiceAuthStatus,
  val score: Float,
  val message: String,
)

class VoiceLockGuard(
  private val minMatchThreshold: Float = 0.78f,
) {
  private var enrolledVoiceSignature: String? = null
  private var enrolledSampleCount: Int = 0

  fun isEnrolled(): Boolean = enrolledVoiceSignature != null && enrolledSampleCount >= 2

  fun sampleCount(): Int = enrolledSampleCount

  fun enrollSample(sampleFingerprint: String): Boolean {
    val clean = sampleFingerprint.trim()
    if (clean.length < 4) return false
    enrolledVoiceSignature = clean
    enrolledSampleCount += 1
    return true
  }

  fun clearEnrollment() {
    enrolledVoiceSignature = null
    enrolledSampleCount = 0
  }

  /**
   * similarityScore (0.0f..1.0f) আপনার অডিও/স্পিকার স্কোরিং বা ভেরিফিকেশন মডিউল থেকে আসবে।
   * isSingleUtteranceTooShort দিয়ে খুব ছোট বা অস্পষ্ট শব্দ/নয়েজ আটকে দেওয়া যায়।
   */
  fun verifySpeaker(
    similarityScore: Float,
    isSingleUtteranceTooShort: Boolean = false,
  ): VoiceVerificationResult {
    if (!isEnrolled()) {
      return VoiceVerificationResult(
        status = VoiceAuthStatus.NOT_ENROLLED,
        score = 0f,
        message = "Owner voice profile is not enrolled yet.",
      )
    }

    if (isSingleUtteranceTooShort) {
      return VoiceVerificationResult(
        status = VoiceAuthStatus.SPOOF_OR_NOISE_REJECTED,
        score = similarityScore,
        message = "Audio sample too short or noisy.",
      )
    }

    val clamped = similarityScore.coerceIn(0f, 1f)
    return if (clamped >= minMatchThreshold) {
      VoiceVerificationResult(
        status = VoiceAuthStatus.VERIFIED_OWNER,
        score = clamped,
        message = "Verified owner voice.",
      )
    } else {
      VoiceVerificationResult(
        status = VoiceAuthStatus.LOW_CONFIDENCE,
        score = clamped,
        message = "Voice did not match enrolled owner (${"%.2f".format(clamped)} < $minMatchThreshold).",
      )
    }
  }
}
