package com.example.multiagent.voice

enum class ProtectedAction(val labelBn: String, val techLabelEn: String) {
  OUTBOUND_CALL("কল ডায়াল", "Outbound Call"),
  OUTBOUND_SMS("মেসেজ পাঠানো", "SMS / Message"),
  SECURITY_SETTINGS("সিকিউরিটি সেটিংস পরিবর্তন", "Security Settings"),
}

sealed interface VoiceLockDecision {
  data class Allow(val reasonBn: String) : VoiceLockDecision
  data class RequireVerification(
    val action: ProtectedAction,
    val reasonBn: String,
    val isLockedOut: Boolean = false,
    val lockoutRemainingSec: Long = 0L,
    val needsKeyRotation: Boolean = false,
  ) : VoiceLockDecision
}

enum class VoiceLockTtlOption(val minutes: Int, val labelBn: String, val testTag: String) {
  EVERY_ACTION(0, "প্রতিবার", "voice_lock_ttl_0_chip"),
  FIVE_MIN(5, "5m", "voice_lock_ttl_5_chip"),
  FIFTEEN_MIN(15, "15m", "voice_lock_ttl_15_chip"),
  THIRTY_MIN(30, "30m", "voice_lock_ttl_30_chip");

  val durationMs: Long get() = minutes * 60_000L

  companion object {
    fun fromMinutes(minutes: Int): VoiceLockTtlOption =
      entries.firstOrNull { it.minutes == minutes } ?: FIFTEEN_MIN
  }
}

/**
 * Pure policy gate enforcing encrypted voice-biometric session verification before sensitive
 * actions (outbound calls, SMS/messages, and security setting edits).
 * Never gates kill-switch / stop / resume commands.
 */
object VoiceActionLockGate {
  const val DEFAULT_SESSION_TTL_MS = 15 * 60_000L

  fun evaluate(
    action: ProtectedAction,
    enrolledSampleCount: Int,
    linkedToSession: Boolean,
    verifiedPayload: VoiceVerificationPayload?,
    isKeyUnavailable: Boolean,
    hasIntegrityError: Boolean,
    nowMs: Long = System.currentTimeMillis(),
    sessionTtlMs: Long = DEFAULT_SESSION_TTL_MS,
  ): VoiceLockDecision {
    // Allow normal onboarding flow until the user enrolls at least one sample.
    if (enrolledSampleCount <= 0 && !isKeyUnavailable && !hasIntegrityError) {
      return VoiceLockDecision.Allow("কোনো ভয়েস লক এনরোল করা নেই — স্বাভাবিক অ্যাক্সেস অনুমোদিত।")
    }

    if (isKeyUnavailable) {
      return VoiceLockDecision.RequireVerification(
        action = action,
        reasonBn = "অন্য ডিভাইসের এনক্রিপশন কী শনাক্ত হয়েছে। ${action.labelBn} (${action.techLabelEn}) করার আগে ভয়েস যাচাই ও Key Rotation করুন।",
        needsKeyRotation = true,
      )
    }

    if (hasIntegrityError) {
      return VoiceLockDecision.RequireVerification(
        action = action,
        reasonBn = "ভেরিফিকেশন স্টেট যাচাই করা যায়নি। নিরাপত্তার জন্য আবার ভয়েস যাচাই করুন।",
      )
    }

    if (!linkedToSession) {
      return VoiceLockDecision.Allow("ভয়েস লক সেশনের সাথে যুক্ত নয়।")
    }

    if (verifiedPayload != null && verifiedPayload.lockoutUntilMs > nowMs) {
      val remainingSec = ((verifiedPayload.lockoutUntilMs - nowMs) / 1000L).coerceAtLeast(1L)
      return VoiceLockDecision.RequireVerification(
        action = action,
        reasonBn = "অতিরিক্ত ভুল চেষ্টার কারণে ${action.labelBn} (${action.techLabelEn}) সাময়িকভাবে লকড (${remainingSec}s বাকি)।",
        isLockedOut = true,
        lockoutRemainingSec = remainingSec,
      )
    }

    val isSessionFresh =
      sessionTtlMs > 0L &&
        verifiedPayload != null &&
        verifiedPayload.verified &&
        verifiedPayload.lastVerifiedAtMs > 0L &&
        (nowMs - verifiedPayload.lastVerifiedAtMs) in 0L..sessionTtlMs

    if (isSessionFresh) {
      return VoiceLockDecision.Allow("সক্রিয় ভেরিফায়েড সেশন (${action.techLabelEn}) অনুমোদিত।")
    }

    return VoiceLockDecision.RequireVerification(
      action = action,
      reasonBn =
        if (sessionTtlMs <= 0L) {
          "${action.labelBn} (${action.techLabelEn}) করতে প্রতিবার Voice Lock যাচাই আবশ্যক।"
        } else {
          "${action.labelBn} (${action.techLabelEn}) সম্পন্ন করতে Voice Lock যাচাই করুন।"
        },
    )
  }
}
