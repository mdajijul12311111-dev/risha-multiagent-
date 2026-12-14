package com.example.multiagent

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class GuardRule {
  KILL_SWITCH,
  BLOCKED_PACKAGE,
  RATE_LIMIT,
  SESSION_LIMIT,
  REPEAT_LOOP,
}

sealed class GuardDecision {
  data class Allowed(val action: SafeAction, val activePackage: String?) : GuardDecision()

  data class Denied(val rule: GuardRule, val reason: String) : GuardDecision()
}

/**
 * Safety gate sitting in front of all Accessibility global actions.
 * Enforces an immediate kill switch, blocked package exclusions, session action cap,
 * sliding-window rate limits, and consecutive repeat-loop detection.
 */
class ActionGuard(
  private val clockMs: () -> Long = { SystemClock.elapsedRealtime() },
  private val maxActionsPerSession: Int = 15,
  private val maxActionsInWindow: Int = 5,
  private val rateWindowMs: Long = 10_000L,
  private val minCooldownMs: Long = 600L,
  private val maxConsecutiveRepeats: Int = 3,
  private val repeatWindowMs: Long = 15_000L,
) {
  companion object {
    val DEFAULT_BLOCKED_PACKAGES: Set<String> =
      setOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.android.keychain",
        "com.google.android.apps.walletnfcrel",
        "com.android.vending",
      )

    val shared: ActionGuard by lazy { ActionGuard() }
  }

  private val _killSwitchEngaged = MutableStateFlow(false)
  val killSwitchEngaged: StateFlow<Boolean> = _killSwitchEngaged.asStateFlow()

  private val _blockedPackages = MutableStateFlow(DEFAULT_BLOCKED_PACKAGES)
  val blockedPackages: StateFlow<Set<String>> = _blockedPackages.asStateFlow()

  private val _sessionActionCount = MutableStateFlow(0)
  val sessionActionCount: StateFlow<Int> = _sessionActionCount.asStateFlow()

  private val actionTimestamps = ArrayDeque<Long>()
  private var lastAction: SafeAction? = null
  private var lastActionTimestampMs: Long = -1L
  private var consecutiveRepeats: Int = 0

  @Synchronized
  fun engageKillSwitch(reason: String = "Manual kill switch engaged") {
    val changed = !_killSwitchEngaged.value
    _killSwitchEngaged.value = true
    if (changed) {
      AuditLogger.log("ActionGuard", "KILL SWITCH ENGAGED: $reason", AuditSeverity.CRITICAL)
    }
  }

  @Synchronized
  fun resetKillSwitch() {
    val wasEngaged = _killSwitchEngaged.value
    _killSwitchEngaged.value = false
    _sessionActionCount.value = 0
    actionTimestamps.clear()
    lastAction = null
    lastActionTimestampMs = -1L
    consecutiveRepeats = 0
    if (wasEngaged) {
      AuditLogger.log(
        "ActionGuard",
        "কিল সুইচ রিসেট হয়েছে; সেশন গার্ড পুনরায় সক্রিয়।",
        AuditSeverity.INFO,
      )
    }
  }

  @Synchronized
  fun blockPackage(packageName: String) {
    val trimmed = packageName.trim()
    if (trimmed.isNotEmpty()) {
      _blockedPackages.value = _blockedPackages.value + trimmed
      AuditLogger.log("ActionGuard", "Blocked package added: $trimmed", AuditSeverity.INFO)
    }
  }

  @Synchronized
  fun unblockPackage(packageName: String) {
    if (packageName in _blockedPackages.value) {
      _blockedPackages.value = _blockedPackages.value - packageName
      AuditLogger.log("ActionGuard", "Package unblocked: $packageName", AuditSeverity.INFO)
    }
  }

  @Synchronized
  fun evaluate(action: SafeAction, currentPackage: String?): GuardDecision {
    // Emergency STOP is always permitted so the user or agent can halt immediately.
    if (action == SafeAction.STOP) {
      return GuardDecision.Allowed(action, currentPackage)
    }

    if (_killSwitchEngaged.value) {
      return deny(
        GuardRule.KILL_SWITCH,
        "কিল সুইচ সক্রিয় আছে; সব অ্যাকশন বন্ধ।",
      )
    }

    if (!currentPackage.isNullOrBlank() && currentPackage in _blockedPackages.value) {
      return deny(
        GuardRule.BLOCKED_PACKAGE,
        "নিরাপত্তার কারণে '$currentPackage' স্ক্রিনে অ্যাকশন অনুমোদিত নয়।",
      )
    }

    val now = clockMs()

    if (lastActionTimestampMs >= 0L && (now - lastActionTimestampMs) < minCooldownMs) {
      return deny(
        GuardRule.RATE_LIMIT,
        "খুব দ্রুত অ্যাকশন হচ্ছে; লুপ প্রতিরোধে থামানো হলো (${minCooldownMs}ms)।",
      )
    }

    if (_sessionActionCount.value >= maxActionsPerSession) {
      return deny(
        GuardRule.SESSION_LIMIT,
        "সেশনের সর্বোচ্চ অ্যাকশন সীমা ($maxActionsPerSession) পূর্ণ হয়েছে।",
      )
    }

    while (actionTimestamps.isNotEmpty() && (now - actionTimestamps.first()) > rateWindowMs) {
      actionTimestamps.removeFirst()
    }
    if (actionTimestamps.size >= maxActionsInWindow) {
      return deny(
        GuardRule.RATE_LIMIT,
        "স্লাইডিং রেট লিমিট ($maxActionsInWindow / ${rateWindowMs / 1000}s) পূর্ণ হয়েছে।",
      )
    }

    val withinRepeatWindow =
      lastAction == action && lastActionTimestampMs >= 0L && (now - lastActionTimestampMs) <= repeatWindowMs
    val nextRepeatCount = if (withinRepeatWindow) consecutiveRepeats + 1 else 1
    if (nextRepeatCount > maxConsecutiveRepeats) {
      return deny(
        GuardRule.REPEAT_LOOP,
        "একই অ্যাকশন বারবার পুনরাবৃত্তি হওয়ায় লুপ গার্ড সক্রিয় হলো।",
      )
    }

    actionTimestamps.addLast(now)
    _sessionActionCount.value = _sessionActionCount.value + 1
    lastAction = action
    lastActionTimestampMs = now
    consecutiveRepeats = nextRepeatCount

    return GuardDecision.Allowed(action, currentPackage)
  }

  private fun deny(rule: GuardRule, reason: String): GuardDecision.Denied {
    AuditLogger.log("ActionGuard", reason, AuditSeverity.BLOCKED)
    return GuardDecision.Denied(rule, reason)
  }
}
