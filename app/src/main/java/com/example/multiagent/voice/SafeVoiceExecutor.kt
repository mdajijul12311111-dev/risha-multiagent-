package com.example.multiagent.voice

enum class ActionRisk {
  LOW, // আড্ডা, সাধারণ উত্তর, টাইমার/ভলিউম
  MEDIUM, // ড্রাফট তৈরি, নোট সেভ
  HIGH, // কল, মেসেজ পাঠানো, Accessibility/UI অ্যাকশন, সেটিংস
}

enum class ExecutionOutcome {
  EXECUTED,
  PENDING_CONFIRMATION,
  BLOCKED_UNVERIFIED,
  BLOCKED_BY_MODE,
}

data class PendingCommand(
  val id: String,
  val intent: String,
  val risk: ActionRisk,
  val summaryBn: String,
)

object VoiceCommandGate {
  private val killSwitchTerms = listOf(
    "kill switch",
    "killswitch",
    "emergency stop",
    "stop everything",
    "কিল সুইচ",
    "সব বন্ধ",
    "থামো",
    "বন্ধ করো",
    "bondho koro",
    "sobai thamo",
    "sob bondho",
  )

  fun normalizeBanglishCommand(rawTranscript: String): String {
    val normalized =
      rawTranscript
        .trim()
        .lowercase()
        .replace(Regex("[.,!?।]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    if (normalized.isEmpty()) return ""
    if (killSwitchTerms.any { normalized == it || normalized.contains(it) }) {
      return "KILL_SWITCH"
    }
    return normalized
  }
}

class SafeVoiceExecutor(
  highTrustThreshold: Float = 0.85f,
  mediumTrustThreshold: Float = 0.68f,
) {
  @Volatile private var highTrustThreshold: Float =
    SecurityThresholds.normalize(mediumTrustThreshold, highTrustThreshold).highTrust

  @Volatile private var mediumTrustThreshold: Float =
    SecurityThresholds.normalize(mediumTrustThreshold, highTrustThreshold).mediumTrust

  private var pendingCommand: PendingCommand? = null

  fun getThresholds(): SecurityThresholds =
    SecurityThresholds(mediumTrust = mediumTrustThreshold, highTrust = highTrustThreshold)

  fun updateThresholds(medium: Float, high: Float) {
    val normalized = SecurityThresholds.normalize(medium, high)
    mediumTrustThreshold = normalized.mediumTrust
    highTrustThreshold = normalized.highTrust
  }

  fun getPendingCommand(): PendingCommand? = pendingCommand

  fun submit(
    rawTranscript: String,
    similarityScore: Float,
    isLiveSpeech: Boolean,
    isHangoutMode: Boolean,
    risk: ActionRisk,
    commandId: String,
  ): ExecutionOutcome {
    val intent = VoiceCommandGate.normalizeBanglishCommand(rawTranscript)

    // Kill Switch সবসময় বাইপাস ছাড়া কাজ করবে
    if (intent == "KILL_SWITCH") {
      pendingCommand = null
      return ExecutionOutcome.EXECUTED
    }

    // Hangout মোডে ডিভাইস অ্যাকশন সম্পূর্ণ বন্ধ
    if (isHangoutMode && risk != ActionRisk.LOW) {
      return ExecutionOutcome.BLOCKED_BY_MODE
    }

    // লাইভ স্পিচ না হলে, স্কোর অকার্যকর (NaN/Inf) হলে, বা খুব কম হলে Fail-Closed
    if (!isLiveSpeech || !similarityScore.isFinite() || similarityScore < mediumTrustThreshold) {
      return ExecutionOutcome.BLOCKED_UNVERIFIED
    }

    // হাই-রিস্ক কাজে উচ্চ স্কোর থাকলেও সরাসরি রান নয়; কনফার্মেশন চাইবে
    if (risk == ActionRisk.HIGH) {
      pendingCommand =
        PendingCommand(
          id = commandId,
          intent = intent,
          risk = risk,
          summaryBn = "এই কমান্ডটি চালাতে কনফার্ম করুন: $intent",
        )
      return ExecutionOutcome.PENDING_CONFIRMATION
    }

    // মিডিয়াম রিস্কে বর্ডারলাইন স্কোর হলে কনফার্মেশন
    if (risk == ActionRisk.MEDIUM && similarityScore < highTrustThreshold) {
      pendingCommand =
        PendingCommand(
          id = commandId,
          intent = intent,
          risk = risk,
          summaryBn = "ভয়েস ম্যাচ মাঝারি; ড্রাফট সেভ করবেন? ($intent)",
        )
      return ExecutionOutcome.PENDING_CONFIRMATION
    }

    return ExecutionOutcome.EXECUTED
  }

  fun confirmPending(commandId: String): PendingCommand? {
    val current = pendingCommand ?: return null
    return if (current.id == commandId) {
      pendingCommand = null
      current
    } else {
      null
    }
  }

  fun clearPending() {
    pendingCommand = null
  }
}
