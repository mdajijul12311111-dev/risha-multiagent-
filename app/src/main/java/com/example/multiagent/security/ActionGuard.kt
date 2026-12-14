package com.example.multiagent.security

import android.os.SystemClock

enum class InputSource {
  USER_DIRECT, // ইউজারের সরাসরি ভয়েস/টেক্সট কমান্ড
  EXTERNAL_UNTRUSTED, // স্ক্রিন টেক্সট, নোটিফিকেশন, ওয়েব বা অন্য অ্যাপের ডেটা
}

enum class AgentActionType {
  OPEN_APP,
  TYPE_TEXT,
  CLICK_UI,
  SEND_MESSAGE,
  MAKE_CALL,
  ANSWER_CALL,
}

data class AgentActionRequest(
  val type: AgentActionType,
  val source: InputSource,
  val target: String,
  val summary: String,
  val requiresConfirmation: Boolean = false,
)

sealed class GuardDecision {
  data object Allow : GuardDecision()

  data class RequireConfirmation(val reason: String, val request: AgentActionRequest) :
    GuardDecision()

  data class Block(val reason: String) : GuardDecision()
}

class ActionGuard(
  private val maxActionsPerMinute: Int = 10,
  private val minRepeatIntervalMs: Long = 1_200L,
  private val clockMs: () -> Long = { SystemClock.elapsedRealtime() },
) {
  @Volatile var isKillSwitchEnabled: Boolean = false

  private val timestamps = ArrayDeque<Long>()
  private var lastSignature: String? = null
  private var lastSignatureTimeMs: Long = 0L

  @Synchronized
  fun evaluate(request: AgentActionRequest): GuardDecision {
    // ১. কিল-সুইচ সবার আগে চেক হবে
    if (isKillSwitchEnabled) {
      return GuardDecision.Block("Kill switch is active.")
    }

    // ২. বাইরের অবিশ্বস্ত ডেটা কখনো সরাসরি অ্যাকশন ট্রিগার করবে না
    if (request.source != InputSource.USER_DIRECT) {
      return GuardDecision.Block("External/untrusted input cannot trigger actions directly.")
    }

    // ৩. ফাঁকা বা অস্পষ্ট টার্গেট আটকে দিন
    if (request.target.isBlank()) {
      return GuardDecision.Block("Action target is empty.")
    }

    val now = clockMs()

    // ৪. একই অ্যাকশন খুব দ্রুত রিপিট হওয়া ঠেকান (লুপ গার্ড)
    val signature = "${request.type}:${request.target.trim().lowercase()}"
    if (signature == lastSignature && (now - lastSignatureTimeMs) < minRepeatIntervalMs) {
      return GuardDecision.Block("Repeated action blocked by loop guard.")
    }

    // ৫. প্রতি মিনিটে অ্যাকশন সংখ্যা সীমাবদ্ধ করুন (রেট-লিমিট)
    while (timestamps.isNotEmpty() && now - timestamps.first() > 60_000L) {
      timestamps.removeFirst()
    }
    if (timestamps.size >= maxActionsPerMinute) {
      return GuardDecision.Block("Rate limit exceeded ($maxActionsPerMinute actions/min).")
    }

    // ৬. বাইরের যোগাযোগ বা সংবেদনশীল অ্যাকশনে কনফার্মেশন বাধ্যতামূলক করুন
    val needsConfirm =
      request.requiresConfirmation ||
        when (request.type) {
          AgentActionType.SEND_MESSAGE,
          AgentActionType.MAKE_CALL,
          AgentActionType.ANSWER_CALL,
          AgentActionType.TYPE_TEXT -> true
          AgentActionType.OPEN_APP,
          AgentActionType.CLICK_UI -> false
        }

    if (needsConfirm) {
      return GuardDecision.RequireConfirmation(
        reason = "User confirmation required before executing ${request.type.name}.",
        request = request,
      )
    }

    timestamps.addLast(now)
    lastSignature = signature
    lastSignatureTimeMs = now
    return GuardDecision.Allow
  }

  @Synchronized
  fun approveAndRecord(request: AgentActionRequest): GuardDecision {
    if (isKillSwitchEnabled) {
      return GuardDecision.Block("Kill switch is active.")
    }
    if (request.source != InputSource.USER_DIRECT) {
      return GuardDecision.Block("Only direct user input can be approved.")
    }
    val now = clockMs()
    while (timestamps.isNotEmpty() && now - timestamps.first() > 60_000L) {
      timestamps.removeFirst()
    }
    if (timestamps.size >= maxActionsPerMinute) {
      return GuardDecision.Block("Rate limit exceeded.")
    }
    timestamps.addLast(now)
    lastSignature = "${request.type}:${request.target.trim().lowercase()}"
    lastSignatureTimeMs = now
    return GuardDecision.Allow
  }
}
