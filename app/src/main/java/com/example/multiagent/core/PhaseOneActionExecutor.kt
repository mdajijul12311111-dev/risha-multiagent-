package com.example.multiagent.core

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import com.example.multiagent.service.ContinuousVoiceForegroundService
import java.util.Locale

enum class PhaseActionType {
  OPEN_APP,
  SCROLL_DOWN,
  SCROLL_UP,
  CLICK_TEXT,
  TYPE_TEXT,
  DIAL_CALL,
  PREPARE_SMS,
  GLOBAL_BACK,
}

data class PhaseActionRequest(
  val type: PhaseActionType,
  val target: String = "",
  val payload: String = "",
  val requiresConfirmation: Boolean = false,
  val summaryBn: String,
)

sealed class ActionOutcome {
  data class Success(val replyBn: String) : ActionOutcome()

  data class NeedsConfirmation(val request: PhaseActionRequest, val promptBn: String) :
    ActionOutcome()

  data class Rejected(val reasonBn: String) : ActionOutcome()
}

class CoreSafetyGuard(
  private val maxActionsPerMinute: Int = 20,
  private val maxScrollPerWindow: Int = 6,
  private val scrollWindowMs: Long = 15_000L,
) {
  @Volatile
  var isKillSwitchActive: Boolean = false
    private set

  private val actionTimes = ArrayDeque<Long>()
  private val scrollTimes = ArrayDeque<Long>()

  fun activateKillSwitch() {
    isKillSwitchActive = true
    actionTimes.clear()
    scrollTimes.clear()
  }

  fun deactivateKillSwitch() {
    isKillSwitchActive = false
    actionTimes.clear()
    scrollTimes.clear()
  }

  fun check(
    request: PhaseActionRequest,
    alreadyConfirmed: Boolean = false,
    nowMs: Long = System.currentTimeMillis(),
  ): ActionOutcome {
    if (isKillSwitchActive) {
      return ActionOutcome.Rejected("Kill Switch চালু থাকায় সব অ্যাকশন বন্ধ আছে।")
    }

    while (actionTimes.isNotEmpty() && nowMs - actionTimes.first() > 60_000L) {
      actionTimes.removeFirst()
    }
    if (actionTimes.size >= maxActionsPerMinute) {
      return ActionOutcome.Rejected("এক মিনিটে সর্বোচ্চ কমান্ড সীমা ছাড়িয়ে গেছে। একটু পর চেষ্টা করুন।")
    }

    if (request.type == PhaseActionType.SCROLL_DOWN || request.type == PhaseActionType.SCROLL_UP) {
      while (scrollTimes.isNotEmpty() && nowMs - scrollTimes.first() > scrollWindowMs) {
        scrollTimes.removeFirst()
      }
      if (scrollTimes.size >= maxScrollPerWindow) {
        return ActionOutcome.Rejected("অবিরাম স্ক্রল লুপ ঠেকাতে স্ক্রল সাময়িকভাবে থামানো হয়েছে।")
      }
      scrollTimes.addLast(nowMs)
    }

    if (request.requiresConfirmation && !alreadyConfirmed) {
      return ActionOutcome.NeedsConfirmation(
        request = request,
        promptBn = "${request.summaryBn}—এটি কি নিশ্চিতভাবে করবো? হ্যাঁ বা না বলুন।",
      )
    }

    actionTimes.addLast(nowMs)
    return ActionOutcome.Success("অনুমোদিত")
  }
}

class PhaseOneActionExecutor(
  private val context: Context,
  private val guard: CoreSafetyGuard,
  private val serviceProvider: () -> AccessibilityService?,
) {
  fun handleUtterance(rawText: String): ActionOutcome {
    val text = rawText.trim()
    if (text.isEmpty()) {
      return ActionOutcome.Rejected("কোনো কথা শোনা যায়নি।")
    }

    val lower = text.lowercase(Locale.ROOT)

    // Kill Switch কমান্ড
    if (lower == "stop" || lower == "থামো" || lower.contains("সব বন্ধ")) {
      guard.activateKillSwitch()
      return ActionOutcome.Rejected("Kill Switch সক্রিয় হয়েছে। সব অ্যাকশন তাৎক্ষণিকভাবে বন্ধ।")
    }

    if (lower.contains("আবার চালু") || lower.contains("resume") || lower == "start") {
      guard.deactivateKillSwitch()
      return ActionOutcome.Success("সিস্টেম আবার সক্রিয় করা হয়েছে।")
    }

    // Phase 1: অ্যাপ খোলা
    if (lower.contains("youtube") || lower.contains("ইউটিউব")) {
      return execute(
        PhaseActionRequest(
          PhaseActionType.OPEN_APP,
          "com.google.android.youtube",
          summaryBn = "YouTube খোলা হবে",
        )
      )
    }
    if (lower.contains("সেটিংস") || lower.contains("settings")) {
      return execute(
        PhaseActionRequest(
          PhaseActionType.OPEN_APP,
          "android.settings",
          summaryBn = "Settings খোলা হবে",
        )
      )
    }

    // Phase 1: স্ক্রল
    if (lower.contains("নিচে নামো") || lower.contains("স্ক্রল নিচে") || lower.contains("scroll down")) {
      return execute(
        PhaseActionRequest(PhaseActionType.SCROLL_DOWN, summaryBn = "স্ক্রিন নিচে স্ক্রল করা হবে")
      )
    }
    if (lower.contains("উপরে ওঠো") || lower.contains("স্ক্রল উপরে") || lower.contains("scroll up")) {
      return execute(
        PhaseActionRequest(PhaseActionType.SCROLL_UP, summaryBn = "স্ক্রিন উপরে স্ক্রল করা হবে")
      )
    }

    if (lower.contains("পেছনে যাও") || lower.contains("ফিরে যাও") || lower == "back") {
      return execute(
        PhaseActionRequest(PhaseActionType.GLOBAL_BACK, summaryBn = "পেছনে যাওয়া হবে")
      )
    }

    // Phase 2: ক্লিক, টাইপ, কল, মেসেজ
    ContinuousVoiceForegroundService.extractClickTarget(text)?.let { label ->
      return execute(
        PhaseActionRequest(
          PhaseActionType.CLICK_TEXT,
          label,
          summaryBn = "\"$label\" বাটনে ক্লিক করা হবে",
        )
      )
    }
    ContinuousVoiceForegroundService.extractTypingPayload(text)?.let { content ->
      return execute(
        PhaseActionRequest(
          PhaseActionType.TYPE_TEXT,
          payload = content,
          summaryBn = "\"$content\" টাইপ করা হবে",
        )
      )
    }
    if (lower.contains("কল দাও") || lower.contains("কল করো")) {
      val digits = text.filterIndexed { idx, ch -> ch.isDigit() || (ch == '+' && idx == 0) }
      if (digits.count { it.isDigit() } < 6) {
        return ActionOutcome.Rejected("কল করার জন্য স্পষ্ট ফোন নম্বর বলুন।")
      }
      return execute(
        PhaseActionRequest(
          type = PhaseActionType.DIAL_CALL,
          target = digits,
          requiresConfirmation = true,
          summaryBn = "$digits নম্বরে কল ডায়াল করা হবে",
        )
      )
    }

    return ActionOutcome.Rejected("কমান্ডটি Phase 1/2-এর পরিচিত অ্যাকশনের সাথে মেলেনি।")
  }

  fun executeConfirmed(request: PhaseActionRequest): ActionOutcome {
    return execute(request, alreadyConfirmed = true)
  }

  private fun execute(request: PhaseActionRequest, alreadyConfirmed: Boolean = false): ActionOutcome {
    val gateResult = guard.check(request, alreadyConfirmed)
    if (gateResult !is ActionOutcome.Success) {
      return gateResult
    }

    return when (request.type) {
      PhaseActionType.OPEN_APP -> {
        if (request.target == "android.settings") {
          context.startActivity(
            Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          )
          ActionOutcome.Success("Settings খুলে দেওয়া হয়েছে।")
        } else {
          val launch = context.packageManager.getLaunchIntentForPackage(request.target)
          if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            ActionOutcome.Success("অ্যাপ খুলে দেওয়া হয়েছে।")
          } else {
            ActionOutcome.Rejected("অ্যাপটি ফোনে ইনস্টল করা নেই।")
          }
        }
      }
      PhaseActionType.SCROLL_DOWN -> {
        if (performScroll(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)) {
          ActionOutcome.Success("নিচে নামানো হয়েছে।")
        } else {
          ActionOutcome.Rejected("স্ক্রলযোগ্য অংশ পাওয়া যায়নি বা Accessibility চালু নেই।")
        }
      }
      PhaseActionType.SCROLL_UP -> {
        if (performScroll(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)) {
          ActionOutcome.Success("উপরে তোলা হয়েছে।")
        } else {
          ActionOutcome.Rejected("স্ক্রলযোগ্য অংশ পাওয়া যায়নি বা Accessibility চালু নেই।")
        }
      }
      PhaseActionType.CLICK_TEXT -> {
        if (clickByText(request.target)) {
          ActionOutcome.Success("\"${request.target}\" ক্লিক করা হয়েছে।")
        } else {
          ActionOutcome.Rejected("\"${request.target}\" খুঁজে পাওয়া যায়নি।")
        }
      }
      PhaseActionType.TYPE_TEXT -> {
        if (typeFocused(request.payload)) {
          ActionOutcome.Success("টেক্সট টাইপ করা হয়েছে।")
        } else {
          ActionOutcome.Rejected("সক্রিয় টেক্সট বক্স পাওয়া যায়নি।")
        }
      }
      PhaseActionType.DIAL_CALL -> {
        context.startActivity(
          Intent(Intent.ACTION_DIAL, Uri.parse("tel:${request.target}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        ActionOutcome.Success("${request.target} নম্বরের ডায়ালার খুলে দেওয়া হয়েছে।")
      }
      PhaseActionType.PREPARE_SMS -> {
        context.startActivity(
          Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${request.target}"))
            .putExtra("sms_body", request.payload)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        ActionOutcome.Success("${request.target} নম্বরের মেসেজ স্ক্রিন খোলা হয়েছে।")
      }
      PhaseActionType.GLOBAL_BACK -> {
        val ok =
          serviceProvider()?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) == true
        if (ok) ActionOutcome.Success("পেছনে যাওয়া হয়েছে।")
        else ActionOutcome.Rejected("Back অ্যাকশন কাজ করেনি।")
      }
    }
  }

  private fun performScroll(action: Int): Boolean {
    val root = serviceProvider()?.rootInActiveWindow ?: return false
    return scrollNode(root, action)
  }

  private fun scrollNode(node: AccessibilityNodeInfo, action: Int): Boolean {
    if (node.isScrollable && node.performAction(action)) return true
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      if (scrollNode(child, action)) return true
    }
    return false
  }

  private fun clickByText(label: String): Boolean {
    if (label.isBlank()) return false
    val root = serviceProvider()?.rootInActiveWindow ?: return false
    val list = root.findAccessibilityNodeInfosByText(label) ?: return false
    for (n in list) {
      var cur: AccessibilityNodeInfo? = n
      while (cur != null) {
        if (cur.isClickable && cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        cur = cur.parent
      }
    }
    return false
  }

  private fun typeFocused(text: String): Boolean {
    val root = serviceProvider()?.rootInActiveWindow ?: return false
    val target = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
    val bundle =
      Bundle().apply {
        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
      }
    return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, bundle)
  }
}
