package com.example.multiagent.control

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import com.example.multiagent.service.ContinuousVoiceForegroundService
import java.net.URLEncoder
import java.util.Locale

enum class GuardedActionType {
  OPEN_APP,
  OPEN_URL,
  DIAL_CALL,
  PREPARE_MESSAGE,
  SCROLL_VIEW,
  CLICK_TEXT,
  TYPE_TEXT,
  GLOBAL_BACK,
}

data class GuardedCommand(
  val type: GuardedActionType,
  val target: String,
  val payload: String = "",
  val requiresConfirmation: Boolean = false,
  val descriptionBn: String,
)

sealed class CommandExecutionResult {
  data class Done(val spokenReplyBn: String) : CommandExecutionResult()

  data class AskConfirmation(val command: GuardedCommand, val promptBn: String) :
    CommandExecutionResult()

  data class StoppedOrBlocked(val reasonBn: String) : CommandExecutionResult()
}

class LoopAndKillGuard(
  private val maxScrollSteps: Int = 5,
  private val windowMillis: Long = 15_000L,
) {
  @Volatile var isStopped: Boolean = false

  private val scrollTimestamps = ArrayDeque<Long>()

  fun tripKillSwitch() {
    isStopped = true
    scrollTimestamps.clear()
  }

  fun resetKillSwitch() {
    isStopped = false
    scrollTimestamps.clear()
  }

  fun canScrollNow(nowMs: Long = System.currentTimeMillis()): Boolean {
    if (isStopped) return false
    while (scrollTimestamps.isNotEmpty() && nowMs - scrollTimestamps.first() > windowMillis) {
      scrollTimestamps.removeFirst()
    }
    if (scrollTimestamps.size >= maxScrollSteps) {
      return false
    }
    scrollTimestamps.addLast(nowMs)
    return true
  }
}

class VoiceCommandController(
  private val context: Context,
  private val guard: LoopAndKillGuard,
  private val accessibilityServiceProvider: () -> AccessibilityService?,
) {

  fun parseAndRoute(rawUtterance: String): CommandExecutionResult {
    val text = rawUtterance.trim()
    if (text.isEmpty()) {
      return CommandExecutionResult.StoppedOrBlocked("কোনো কথা শোনা যায়নি।")
    }

    val lower = text.lowercase(Locale.ROOT)

    // ১. Kill Switch / Stop Command
    if (
      lower == "stop" ||
        lower == "থামো" ||
        lower.contains("সব বন্ধ") ||
        lower.contains("kill")
    ) {
      guard.tripKillSwitch()
      return CommandExecutionResult.StoppedOrBlocked("সব অ্যাকশন তৎক্ষণাৎ বন্ধ করা হয়েছে।")
    }

    if (guard.isStopped) {
      return CommandExecutionResult.StoppedOrBlocked(
        "সিস্টেম থামানো আছে। আবার চালু না করা পর্যন্ত কোনো কাজ হবে না।"
      )
    }

    // ২. কল বা মেসেজ (ঝুঁকিপূর্ণ কাজে আগে নিশ্চিতকরণ)
    if (lower.contains("কল দাও") || lower.contains("কল করো") || lower.startsWith("call ")) {
      val phone =
        extractPhoneNumber(text)
          ?: return CommandExecutionResult.StoppedOrBlocked("কল করার জন্য স্পষ্ট ফোন নম্বর বলুন।")
      val cmd =
        GuardedCommand(
          type = GuardedActionType.DIAL_CALL,
          target = phone,
          requiresConfirmation = true,
          descriptionBn = "$phone নম্বরে কল ডায়াল করা হবে",
        )
      return CommandExecutionResult.AskConfirmation(
        cmd,
        "$phone নম্বরে কল ডায়াল করবো কি? হ্যাঁ বা না বলুন।",
      )
    }

    if (lower.contains("মেসেজ") || lower.contains("sms")) {
      val phone =
        extractPhoneNumber(text)
          ?: return CommandExecutionResult.StoppedOrBlocked("মেসেজের জন্য স্পষ্ট ফোন নম্বর বলুন।")
      val msgDelimiter = listOf("মেসেজ দাও", "মেসেজ পাঠাও", "মেসেজ", "sms").firstOrNull { lower.contains(it) }
      val body =
        if (msgDelimiter != null) {
          val idx = text.indexOf(msgDelimiter, ignoreCase = true)
          if (idx >= 0) text.substring(idx + msgDelimiter.length).trim().ifBlank { "হ্যালো" }
          else "হ্যালো"
        } else {
          "হ্যালো"
        }
      val cmd =
        GuardedCommand(
          type = GuardedActionType.PREPARE_MESSAGE,
          target = phone,
          payload = body,
          requiresConfirmation = true,
          descriptionBn = "$phone নম্বরে মেসেজ: $body",
        )
      return CommandExecutionResult.AskConfirmation(
        cmd,
        "$phone নম্বরে এই মেসেজটি তৈরি করবো কি? হ্যাঁ বা না বলুন।",
      )
    }

    // ৩. স্ক্রল (Loop / Scroll Guard-সহ)
    if (lower.contains("নিচে নামো") || lower.contains("scroll down")) {
      if (!guard.canScrollNow()) {
        return CommandExecutionResult.StoppedOrBlocked("স্ক্রল সীমা পূর্ণ হয়েছে; লুপ থামানো হয়েছে।")
      }
      val ok = performScroll(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
      return if (ok) {
        CommandExecutionResult.Done("স্ক্রিন নিচে নামানো হয়েছে।")
      } else {
        CommandExecutionResult.StoppedOrBlocked("স্ক্রল করার মতো উপাদান পাওয়া যায়নি বা Accessibility চালু নেই।")
      }
    }

    if (lower.contains("পেছনে যাও") || lower.contains("ফিরে যাও") || lower == "back") {
      return runImmediate(
        GuardedCommand(
          type = GuardedActionType.GLOBAL_BACK,
          target = "back",
          descriptionBn = "পেছনে যাওয়া হচ্ছে",
        )
      )
    }

    // ৪. অ্যাপ খোলা (যেমন YouTube)
    if (lower.contains("youtube") || lower.contains("ইউটিউব")) {
      val cmd =
        GuardedCommand(
          type = GuardedActionType.OPEN_APP,
          target = "com.google.android.youtube",
          descriptionBn = "YouTube খোলা হচ্ছে",
        )
      return runImmediate(cmd)
    }

    // ৫. ওয়েবসাইট বা সার্চ
    if (lower.contains("সার্চ") || lower.contains("search")) {
      val query =
        text.substringBefore("সার্চ", text).substringBefore("search", text).trim().ifBlank { text }
      val url = "https://www.google.com/search?q=" + URLEncoder.encode(query, "UTF-8")
      val cmd =
        GuardedCommand(
          type = GuardedActionType.OPEN_URL,
          target = url,
          descriptionBn = "গুগলে সার্চ: $query",
        )
      return runImmediate(cmd)
    }

    // ৬. টাইপিং ও ক্লিক
    ContinuousVoiceForegroundService.extractTypingPayload(text)?.let { toType ->
      val cmd =
        GuardedCommand(
          type = GuardedActionType.TYPE_TEXT,
          target = "focused_field",
          payload = toType,
          descriptionBn = "টাইপ: $toType",
        )
      return runImmediate(cmd)
    }

    ContinuousVoiceForegroundService.extractClickTarget(text)?.let { targetLabel ->
      val cmd =
        GuardedCommand(
          type = GuardedActionType.CLICK_TEXT,
          target = targetLabel,
          descriptionBn = "ক্লিক: $targetLabel",
        )
      return runImmediate(cmd)
    }

    return CommandExecutionResult.StoppedOrBlocked("কমান্ডটি চেনা যায়নি। স্পষ্ট করে বলুন বা 'থামো' বলুন।")
  }

  fun confirmAndRun(cmd: GuardedCommand): CommandExecutionResult {
    if (guard.isStopped) {
      return CommandExecutionResult.StoppedOrBlocked("সিস্টেম থামানো আছে।")
    }
    return runImmediate(cmd)
  }

  private fun runImmediate(cmd: GuardedCommand): CommandExecutionResult {
    if (guard.isStopped) {
      return CommandExecutionResult.StoppedOrBlocked("সিস্টেম থামানো আছে।")
    }
    return when (cmd.type) {
      GuardedActionType.OPEN_APP -> {
        val launch = context.packageManager.getLaunchIntentForPackage(cmd.target)
        if (launch != null) {
          launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          context.startActivity(launch)
          CommandExecutionResult.Done("অ্যাপ খুলে দেওয়া হয়েছে।")
        } else {
          CommandExecutionResult.StoppedOrBlocked("অ্যাপটি ফোনে পাওয়া যায়নি।")
        }
      }
      GuardedActionType.OPEN_URL -> {
        val intent =
          Intent(Intent.ACTION_VIEW, Uri.parse(cmd.target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        CommandExecutionResult.Done("পেজ খুলে দেওয়া হয়েছে।")
      }
      GuardedActionType.DIAL_CALL -> {
        val intent =
          Intent(Intent.ACTION_DIAL, Uri.parse("tel:${cmd.target}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        CommandExecutionResult.Done("${cmd.target} নম্বরের ডায়ালার খুলে দেওয়া হয়েছে।")
      }
      GuardedActionType.PREPARE_MESSAGE -> {
        val intent =
          Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${cmd.target}"))
            .putExtra("sms_body", cmd.payload)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        CommandExecutionResult.Done("${cmd.target} নম্বরের মেসেজ স্ক্রিন খুলে দেওয়া হয়েছে।")
      }
      GuardedActionType.SCROLL_VIEW -> {
        if (!guard.canScrollNow()) {
          return CommandExecutionResult.StoppedOrBlocked("স্ক্রল সীমা পূর্ণ হয়েছে; লুপ থামানো হয়েছে।")
        }
        val ok = performScroll(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
        if (ok) CommandExecutionResult.Done("স্ক্রল করা হয়েছে।")
        else CommandExecutionResult.StoppedOrBlocked("স্ক্রল করা যায়নি।")
      }
      GuardedActionType.CLICK_TEXT -> {
        val ok = clickNodeContaining(cmd.target)
        if (ok) CommandExecutionResult.Done("${cmd.target} ক্লিক করা হয়েছে।")
        else CommandExecutionResult.StoppedOrBlocked("${cmd.target} খুঁজে পাওয়া যায়নি।")
      }
      GuardedActionType.TYPE_TEXT -> {
        val ok = typeIntoFocused(cmd.payload)
        if (ok) CommandExecutionResult.Done("টেক্সট টাইপ করা হয়েছে।")
        else CommandExecutionResult.StoppedOrBlocked("সক্রিয় টেক্সট বক্স পাওয়া যায়নি।")
      }
      GuardedActionType.GLOBAL_BACK -> {
        val ok =
          accessibilityServiceProvider()?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) ==
            true
        if (ok) CommandExecutionResult.Done("পেছনে যাওয়া হয়েছে।")
        else CommandExecutionResult.StoppedOrBlocked("Back অ্যাকশন কাজ করেনি।")
      }
    }
  }

  internal fun extractPhoneNumber(input: String): String? {
    val cleaned = input.filterIndexed { index, ch -> ch.isDigit() || (ch == '+' && index == 0) }
    return if (cleaned.count { it.isDigit() } >= 6) cleaned else null
  }

  private fun performScroll(action: Int): Boolean {
    val root = accessibilityServiceProvider()?.rootInActiveWindow ?: return false
    return findAndScroll(root, action)
  }

  private fun findAndScroll(node: AccessibilityNodeInfo, action: Int): Boolean {
    if (node.isScrollable && node.performAction(action)) return true
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      if (findAndScroll(child, action)) return true
    }
    return false
  }

  private fun clickNodeContaining(label: String): Boolean {
    val root = accessibilityServiceProvider()?.rootInActiveWindow ?: return false
    val matches = root.findAccessibilityNodeInfosByText(label) ?: return false
    for (node in matches) {
      var current: AccessibilityNodeInfo? = node
      while (current != null) {
        if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
          return true
        }
        current = current.parent
      }
    }
    return false
  }

  private fun typeIntoFocused(value: String): Boolean {
    val root = accessibilityServiceProvider()?.rootInActiveWindow ?: return false
    val target = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
    val bundle =
      Bundle().apply {
        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
      }
    return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, bundle)
  }
}
