package com.example.multiagent.ui

import java.util.Locale

enum class AuditRiskLevel(val labelBn: String, val badgeEn: String) {
  HIGH_RISK("উচ্চ ঝুঁকি", "HIGH RISK"),
  MEDIUM_RISK("সতর্কতা", "MEDIUM"),
  NORMAL("স্বাভাবিক", "INFO"),
}

enum class SecurityGateStatus(val labelBn: String, val codeEn: String) {
  KILL_SWITCH("Kill Switch চালু", "KILLED"),
  LOCKED_VOICE_GATE("Voice Lock প্রয়োজন", "VOICE LOCK"),
  BLOCKED("ব্লকড", "BLOCKED"),
  AWAITING_CONFIRM("কনফার্মেশন বাকি", "CONFIRM"),
  ALLOWED("অনুমোদিত", "ALLOWED"),
  INFO("সিস্টেম", "LOG"),
}

enum class AuditConsoleFilter(val labelBn: String, val testTag: String) {
  ALL("সব", "audit_filter_all"),
  HIGH_RISK("উচ্চ ঝুঁকি", "audit_filter_high_risk"),
  GATE_EVENTS("সিকিউরিটি গেট", "audit_filter_gate"),
}

data class AuditConsoleEntry(
  val rawText: String,
  val riskLevel: AuditRiskLevel,
  val gateStatus: SecurityGateStatus,
  val categoryLabel: String? = null,
)

data class AuditConsoleSummary(
  val total: Int,
  val highRiskCount: Int,
  val blockedOrLockedCount: Int,
  val awaitingConfirmCount: Int,
)

/**
 * Classifies live audit log lines (Bangla + English) into risk level and security gate status
 * so high-risk commands and guard decisions stand out visually in the Live Audit Console.
 */
object LiveAuditClassifier {

  private val KILL_KEYWORDS =
    listOf("kill switch", "[terminate]", "terminate", "outside_kill", "সব বন্ধ", "০ দেরিতে")
  private val VOICE_LOCK_KEYWORDS =
    listOf(
      "[voice_lock]",
      "voice lock",
      "key rotation",
      "ভয়েস যাচাই",
      "ভয়েস লক",
      "লকড",
      "lockout",
      "keyunavailable",
    )
  private val BLOCK_KEYWORDS =
    listOf(
      "[block]",
      "[guard]",
      "[msg_off]",
      "[18+]",
      "ব্লক",
      "blocked",
      "বাতিল",
      "ব্যর্থ",
      "denied",
      "rejected",
      "পারমিশন নেই",
      "অনুমতি নেই",
      "বন্ধ আছে",
    )
  private val CONFIRM_KEYWORDS =
    listOf(
      "[confirm]",
      "confirm আবশ্যক",
      "কনফার্মেশন",
      "অনুমোদন দিন",
      "ইমেইল ড্রাফট",
      "awaiting",
    )
  private val ALLOWED_KEYWORDS =
    listOf("[approved]", "যাচাই সফল", "সংরক্ষিত হয়েছে", "আপডেট হয়েছে", "ডায়াল খুলে", "অনুমোদিত")
  private val HIGH_RISK_ACTION_KEYWORDS =
    listOf(
      "[call]",
      "[msg]",
      "[security]",
      "[call_guard]",
      "[safety]",
      "outbound call",
      "sms",
      "কল ডায়াল",
      "কল কমান্ড",
      "কল দেওয়া",
      "whatsapp",
      "messenger",
      "মেসেজ",
      "থ্রেশহোল্ড",
      "threshold",
      "security settings",
      "ইমেইল ড্রাফট",
      "key rotation",
    )
  private val MEDIUM_RISK_ACTION_KEYWORDS =
    listOf(
      "[settings]",
      "[voice_bio]",
      "[outside]",
      "outside service",
      "এনরোল",
      "রোটেট",
      "সিস্টেম আবার চালু",
      "[resume]",
      "প্রোফাইল",
    )

  fun classify(rawLine: String): AuditConsoleEntry {
    val clean = rawLine.trim()
    val lower = clean.lowercase(Locale.ROOT)

    val isKill = KILL_KEYWORDS.any { lower.contains(it) }
    val isVoiceLock = VOICE_LOCK_KEYWORDS.any { lower.contains(it) }
    val isBlocked = BLOCK_KEYWORDS.any { lower.contains(it) }
    val isConfirm = CONFIRM_KEYWORDS.any { lower.contains(it) }
    val isAllowed = ALLOWED_KEYWORDS.any { lower.contains(it) }
    val isHighRiskAction = HIGH_RISK_ACTION_KEYWORDS.any { lower.contains(it) }
    val isMediumAction = MEDIUM_RISK_ACTION_KEYWORDS.any { lower.contains(it) }

    val gateStatus =
      when {
        isKill -> SecurityGateStatus.KILL_SWITCH
        isVoiceLock && !isAllowed -> SecurityGateStatus.LOCKED_VOICE_GATE
        isBlocked -> SecurityGateStatus.BLOCKED
        isConfirm -> SecurityGateStatus.AWAITING_CONFIRM
        isAllowed -> SecurityGateStatus.ALLOWED
        else -> SecurityGateStatus.INFO
      }

    val riskLevel =
      when {
        isKill || isHighRiskAction || (isVoiceLock && !isAllowed) || isBlocked ->
          AuditRiskLevel.HIGH_RISK
        isConfirm || isMediumAction || isAllowed -> AuditRiskLevel.MEDIUM_RISK
        else -> AuditRiskLevel.NORMAL
      }

    val category =
      when {
        isKill -> "Kill Switch"
        lower.contains("key rotation") || lower.contains("রোটেট") -> "Key Rotation"
        isVoiceLock -> "Voice Lock"
        lower.contains("কল") || lower.contains("[call") -> "Call"
        lower.contains("মেসেজ") || lower.contains("sms") || lower.contains("[msg") ||
          lower.contains("whatsapp") || lower.contains("messenger") -> "SMS / Msg"
        lower.contains("থ্রেশহোল্ড") || lower.contains("threshold") || lower.contains("[security]") ->
          "Security"
        lower.contains("ইমেইল") -> "Email Draft"
        lower.contains("outside") -> "Outside Ctrl"
        else -> null
      }

    return AuditConsoleEntry(
      rawText = clean,
      riskLevel = riskLevel,
      gateStatus = gateStatus,
      categoryLabel = category,
    )
  }

  fun summarize(entries: List<AuditConsoleEntry>): AuditConsoleSummary {
    var high = 0
    var blockedOrLocked = 0
    var confirm = 0
    for (entry in entries) {
      if (entry.riskLevel == AuditRiskLevel.HIGH_RISK) high++
      if (
        entry.gateStatus == SecurityGateStatus.BLOCKED ||
          entry.gateStatus == SecurityGateStatus.LOCKED_VOICE_GATE ||
          entry.gateStatus == SecurityGateStatus.KILL_SWITCH
      ) {
        blockedOrLocked++
      }
      if (entry.gateStatus == SecurityGateStatus.AWAITING_CONFIRM) confirm++
    }
    return AuditConsoleSummary(
      total = entries.size,
      highRiskCount = high,
      blockedOrLockedCount = blockedOrLocked,
      awaitingConfirmCount = confirm,
    )
  }

  fun filter(
    entries: List<AuditConsoleEntry>,
    activeFilter: AuditConsoleFilter,
  ): List<AuditConsoleEntry> =
    when (activeFilter) {
      AuditConsoleFilter.ALL -> entries
      AuditConsoleFilter.HIGH_RISK -> entries.filter { it.riskLevel == AuditRiskLevel.HIGH_RISK }
      AuditConsoleFilter.GATE_EVENTS -> entries.filter { it.gateStatus != SecurityGateStatus.INFO }
    }
}
