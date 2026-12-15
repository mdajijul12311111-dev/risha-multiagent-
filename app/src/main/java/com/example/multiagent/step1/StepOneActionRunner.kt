package com.example.multiagent.step1

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import com.example.multiagent.master.ContactResolver
import java.util.Locale

enum class StepIntent {
  KILL_STOP,
  RESUME,
  OPEN_APP,
  SCROLL_FORWARD,
  SCROLL_BACKWARD,
  CLICK_LABEL,
  TYPE_TEXT,
  GLOBAL_BACK,
  GLOBAL_HOME,
  GLOBAL_RECENTS,
  DIAL_CALL,
  PREPARE_MESSAGE,
  UNKNOWN,
}

data class ParsedStepCommand(
  val intent: StepIntent,
  val target: String = "",
  val parameter: String = "",
  val needsConfirmation: Boolean = false,
  val rawText: String,
)

sealed class StepExecutionResult {
  data class Executed(val messageBn: String) : StepExecutionResult()

  data class AwaitingConfirmation(
    val command: ParsedStepCommand,
    val promptBn: String,
  ) : StepExecutionResult()

  data class Blocked(val reasonBn: String) : StepExecutionResult()
}

class StepOneGuard(
  private val maxCommandsPerMinute: Int = 24,
  private val maxScrollSteps: Int = 6,
  private val scrollWindowMs: Long = 15_000L,
) {
  @Volatile var isKilled: Boolean = false
    private set

  private val timestamps = mutableListOf<Long>()
  private var consecutiveScrolls = 0
  private var lastScrollWindowStart = 0L

  @Synchronized
  fun tripKillSwitch() {
    isKilled = true
  }

  @Synchronized
  fun resumeSystem() {
    isKilled = false
    consecutiveScrolls = 0
    lastScrollWindowStart = 0L
    timestamps.clear()
  }

  @Synchronized
  fun checkAllowance(
    cmd: ParsedStepCommand,
    nowMs: Long = System.currentTimeMillis(),
  ): String? {
    if (cmd.intent == StepIntent.KILL_STOP || cmd.intent == StepIntent.RESUME) {
      return null
    }

    if (isKilled) {
      return "সিস্টেম বন্ধ (Kill Switch চালু)। আবার চালু করতে 'resume' বা 'আবার চালু' বলুন।"
    }

    timestamps.removeAll { nowMs - it > 60_000L }
    if (timestamps.size >= maxCommandsPerMinute) {
      return "নিরাপত্তার জন্য প্রতি মিনিটে কমান্ড সীমা পূর্ণ হয়েছে।"
    }

    if (
      cmd.intent == StepIntent.SCROLL_FORWARD || cmd.intent == StepIntent.SCROLL_BACKWARD
    ) {
      if (nowMs - lastScrollWindowStart > scrollWindowMs) {
        lastScrollWindowStart = nowMs
        consecutiveScrolls = 0
      }
      consecutiveScrolls++
      if (consecutiveScrolls > maxScrollSteps) {
        return "একটানা অনেকবার স্ক্রল লুপ প্রতিরোধ করা হয়েছে। কয়েক সেকেন্ড পর আবার চেষ্টা করুন।"
      }
    } else {
      consecutiveScrolls = 0
    }

    timestamps.add(nowMs)
    return null
  }
}

object StepOneCommandParser {

  private val openVerbRegex =
    Regex("(?:^|\\s)(ওপেন করো|চালু করো|খোলো|ওপেন|open)(?=\\s|$)", RegexOption.IGNORE_CASE)

  private val clickVerbRegex =
    Regex(
      "(?:^|\\s)(?:বাটনে|বাটন|উপরে|এ)?\\s*(?:ক্লিক করো|ক্লিক দাও|ক্লিক|ট্যাপ করো|ট্যাপ দাও|ট্যাপ|চাপো|click|tap)(?=\\s|$)",
      RegexOption.IGNORE_CASE,
    )

  fun parse(text: String): ParsedStepCommand {
    val clean = text.trim().replace(Regex("\\s+"), " ")
    if (clean.isEmpty()) {
      return ParsedStepCommand(StepIntent.UNKNOWN, rawText = text)
    }

    val lower = clean.lowercase(Locale.ROOT)

    if (
      lower == "থামো" ||
        lower == "stop" ||
        lower.contains("সব বন্ধ") ||
        lower.contains("kill") ||
        lower.contains("terminate") ||
        lower.contains("cancel all")
    ) {
      return ParsedStepCommand(StepIntent.KILL_STOP, rawText = clean)
    }

    if (lower.contains("আবার চালু") || lower.contains("resume") || lower == "start again") {
      return ParsedStepCommand(StepIntent.RESUME, rawText = clean)
    }

    if (
      lower.contains("রিসেন্ট") ||
        lower.contains("সাম্প্রতিক") ||
        lower.contains("recents") ||
        lower == "recent"
    ) {
      return ParsedStepCommand(StepIntent.GLOBAL_RECENTS, rawText = clean)
    }

    if (lower.contains("হোমে যাও") || lower.contains("হোম স্ক্রিন") || lower == "home") {
      return ParsedStepCommand(StepIntent.GLOBAL_HOME, rawText = clean)
    }

    if (
      lower.contains("পিছনে যাও") ||
        lower.contains("ব্যাক করো") ||
        lower == "ব্যাক" ||
        lower == "back"
    ) {
      return ParsedStepCommand(StepIntent.GLOBAL_BACK, rawText = clean)
    }

    if (
      lower.contains("কল দাও") ||
        lower.contains("কল করো") ||
        lower.contains("ফোন করো") ||
        lower.contains("call ") ||
        lower.startsWith("call")
    ) {
      val digits = Regex("[+0-9][0-9\\s-]{5,}").find(clean)?.value?.replace(Regex("\\s+"), "")
      val targetName =
        digits
          ?: clean
            .replace(
              Regex("(?:^|\\s)(কল দাও|কল করো|ফোন করো|call)(?=\\s|$)", RegexOption.IGNORE_CASE),
              " ",
            )
            .replace(Regex("(?:^|\\s)আমার(?=\\s|$)"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
      return ParsedStepCommand(
        intent = StepIntent.DIAL_CALL,
        target = targetName,
        needsConfirmation = true,
        rawText = clean,
      )
    }

    if (
      lower.contains("মেসেজ") ||
        lower.contains("sms") ||
        lower.contains("message")
    ) {
      val delimiters = listOf("মেসেজ পাঠাও", "মেসেজ দাও", "মেসেজ", "message", "sms")
      val matchedDelimiter = delimiters.firstOrNull { lower.contains(it) } ?: "মেসেজ"
      val idx = clean.indexOf(matchedDelimiter, ignoreCase = true)
      val before = if (idx >= 0) clean.substring(0, idx).trim() else ""
      val after =
        if (idx >= 0) clean.substring(idx + matchedDelimiter.length).trim() else ""
      val recipient =
        before
          .replace(Regex("(?:^|\\s)আমার(?=\\s|$)"), " ")
          .replace(Regex("\\s+"), " ")
          .trim()
      return ParsedStepCommand(
        intent = StepIntent.PREPARE_MESSAGE,
        target = recipient,
        parameter = after,
        needsConfirmation = true,
        rawText = clean,
      )
    }

    if (
      lower.contains("নিচে নামো") ||
        lower.contains("নিচে যাও") ||
        lower.contains("scroll down") ||
        lower == "নিচে"
    ) {
      return ParsedStepCommand(StepIntent.SCROLL_FORWARD, rawText = clean)
    }

    if (
      lower.contains("উপরে ওঠো") ||
        lower.contains("উপরে যাও") ||
        lower.contains("scroll up") ||
        lower == "উপরে"
    ) {
      return ParsedStepCommand(StepIntent.SCROLL_BACKWARD, rawText = clean)
    }

    if (
      lower.contains("ওপেন") ||
        lower.contains("খোলো") ||
        lower.contains("চালু করো") ||
        lower.startsWith("open ") ||
        lower.contains(" open")
    ) {
      val appName = clean.replace(openVerbRegex, " ").replace(Regex("\\s+"), " ").trim()
      return ParsedStepCommand(StepIntent.OPEN_APP, target = appName, rawText = clean)
    }

    if (
      lower.contains("ক্লিক") ||
        lower.contains("ট্যাপ") ||
        lower.contains("চাপো") ||
        lower.contains("click") ||
        lower.contains("tap")
    ) {
      val targetLabel = clean.replace(clickVerbRegex, " ").replace(Regex("\\s+"), " ").trim()
      return ParsedStepCommand(StepIntent.CLICK_LABEL, target = targetLabel, rawText = clean)
    }

    if (
      lower.contains("লিখো") ||
        lower.contains("লেখো") ||
        lower.contains("টাইপ") ||
        lower.contains("type") ||
        lower.contains("সার্চ করো") ||
        lower.contains("search")
    ) {
      val payload = extractPayloadAfterVerb(clean)
      return ParsedStepCommand(StepIntent.TYPE_TEXT, parameter = payload, rawText = clean)
    }

    return ParsedStepCommand(StepIntent.UNKNOWN, rawText = clean)
  }

  private fun extractPayloadAfterVerb(clean: String): String {
    val triggers = listOf("লিখো", "লেখো", "টাইপ করো", "টাইপ", "type", "সার্চ করো", "search")
    for (t in triggers) {
      val idx = clean.indexOf(t, ignoreCase = true)
      if (idx >= 0) {
        val after = clean.substring(idx + t.length).trim()
        if (after.isNotEmpty()) return after
        val before = clean.substring(0, idx).trim()
        if (before.isNotEmpty()) return before
      }
    }
    return clean
  }
}

class StepOneActionRunner(
  private val context: Context,
  private val guard: StepOneGuard,
  private val serviceProvider: () -> AccessibilityService?,
) {

  private val knownAppAliases =
    mapOf(
      "youtube" to "com.google.android.youtube",
      "ইউটিউব" to "com.google.android.youtube",
      "whatsapp" to "com.whatsapp",
      "হোয়াটসঅ্যাপ" to "com.whatsapp",
      "হোয়াটসঅ্যাপ" to "com.whatsapp",
      "messenger" to "com.facebook.orca",
      "মেসেঞ্জার" to "com.facebook.orca",
      "imo" to "com.imo.android.imoim",
      "ইমো" to "com.imo.android.imoim",
    )

  fun handleVoiceCommand(spokenText: String): StepExecutionResult {
    val cmd = StepOneCommandParser.parse(spokenText)
    val blockedReason = guard.checkAllowance(cmd)
    if (blockedReason != null) {
      return StepExecutionResult.Blocked(blockedReason)
    }

    if (cmd.needsConfirmation) {
      val prompt =
        when (cmd.intent) {
          StepIntent.DIAL_CALL ->
            "${cmd.target.ifBlank { "এই নম্বরে" }} কল ডায়ালারে ওপেন করতে চান? অনুমোদন দিন।"
          StepIntent.PREPARE_MESSAGE ->
            "${cmd.target.ifBlank { "প্রাপককে" }} মেসেজ তৈরি করতে চান: \"${cmd.parameter}\"? অনুমোদন দিন।"
          else -> "অ্যাকশনটি চালানোর জন্য অনুমোদন দিন।"
        }
      return StepExecutionResult.AwaitingConfirmation(cmd, prompt)
    }

    return executeConfirmedOrDirect(cmd)
  }

  fun confirmAndExecute(cmd: ParsedStepCommand): StepExecutionResult {
    if (guard.isKilled) {
      return StepExecutionResult.Blocked("Kill Switch চালু আছে, অনুমোদন কার্যকর হয়নি।")
    }
    return executeConfirmedOrDirect(cmd)
  }

  private fun executeConfirmedOrDirect(cmd: ParsedStepCommand): StepExecutionResult {
    return when (cmd.intent) {
      StepIntent.KILL_STOP -> {
        guard.tripKillSwitch()
        StepExecutionResult.Executed("Kill Switch চালু — সব অ্যাকশন তাৎক্ষণিকভাবে বন্ধ করা হয়েছে।")
      }
      StepIntent.RESUME -> {
        guard.resumeSystem()
        StepExecutionResult.Executed("সিস্টেম আবার সক্রিয় করা হয়েছে।")
      }
      StepIntent.OPEN_APP -> openAppByPackageOrName(cmd.target)
      StepIntent.GLOBAL_BACK -> runGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK, "পিছনে গেছি।")
      StepIntent.GLOBAL_HOME -> runGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME, "হোম স্ক্রিনে গেছি।")
      StepIntent.GLOBAL_RECENTS ->
        runGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS, "সাম্প্রতিক অ্যাপ তালিকা খুলেছি।")
      StepIntent.SCROLL_FORWARD -> runScroll(forward = true)
      StepIntent.SCROLL_BACKWARD -> runScroll(forward = false)
      StepIntent.CLICK_LABEL -> clickLabelOnScreen(cmd.target)
      StepIntent.TYPE_TEXT -> typeTextOnScreen(cmd.parameter)
      StepIntent.DIAL_CALL -> openDialer(cmd.target)
      StepIntent.PREPARE_MESSAGE -> openMessageComposer(cmd.target, cmd.parameter)
      StepIntent.UNKNOWN ->
        StepExecutionResult.Blocked("কমান্ডটি পরিষ্কার বোঝা যায়নি: \"${cmd.rawText}\"")
    }
  }

  private fun openAppByPackageOrName(rawName: String): StepExecutionResult {
    val cleanName = rawName.trim()
    val lowerName = cleanName.lowercase(Locale.ROOT)
    if (lowerName == "settings" || lowerName == "সেটিংস") {
      context.startActivity(
        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      )
      return StepExecutionResult.Executed("Settings খুলে দিয়েছি।")
    }
    if (lowerName == "camera" || lowerName == "ক্যামেরা") {
      val camIntent =
        Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      if (camIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(camIntent)
        return StepExecutionResult.Executed("ক্যামেরা খুলে দিয়েছি।")
      }
    }

    val pm = context.packageManager
    val aliasPkg =
      knownAppAliases.entries.firstOrNull { lowerName.contains(it.key) }?.value
    if (aliasPkg != null) {
      val launch = pm.getLaunchIntentForPackage(aliasPkg)
      if (launch != null) {
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return StepExecutionResult.Executed("${cleanName.ifBlank { aliasPkg }} চালু করেছি।")
      }
    }

    val launcherIntent =
      Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val launchables = pm.queryIntentActivities(launcherIntent, 0)
    val matched =
      launchables.firstOrNull { info ->
        val label = info.loadLabel(pm).toString().lowercase(Locale.ROOT)
        val pkg = info.activityInfo.packageName.lowercase(Locale.ROOT)
        label == lowerName ||
          (lowerName.isNotEmpty() && (label.contains(lowerName) || pkg.contains(lowerName)))
      }

    val launchIntent = matched?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
    return if (launchIntent != null) {
      launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(launchIntent)
      val display = matched.loadLabel(pm).toString()
      StepExecutionResult.Executed("$display চালু করেছি।")
    } else {
      StepExecutionResult.Blocked("'$cleanName' অ্যাপটি ফোনে খুঁজে পাওয়া যায়নি।")
    }
  }

  private fun runGlobalAction(globalActionId: Int, successMsgBn: String): StepExecutionResult {
    val service =
      serviceProvider()
        ?: return StepExecutionResult.Blocked("স্ক্রিন কন্ট্রোলের জন্য Accessibility Service চালু নেই।")
    val ok = service.performGlobalAction(globalActionId)
    return if (ok) {
      StepExecutionResult.Executed(successMsgBn)
    } else {
      StepExecutionResult.Blocked("সিস্টেম এই অ্যাকশনটি সম্পন্ন করতে পারেনি।")
    }
  }

  private fun runScroll(forward: Boolean): StepExecutionResult {
    val service =
      serviceProvider()
        ?: return StepExecutionResult.Blocked("স্ক্রল করার জন্য Accessibility Service চালু নেই।")
    val root =
      service.rootInActiveWindow
        ?: return StepExecutionResult.Blocked("সক্রিয় উইন্ডো পাওয়া যায়নি।")
    val didScroll = performScroll(root, forward)
    return if (didScroll) {
      StepExecutionResult.Executed(if (forward) "নিচে স্ক্রল করেছি।" else "উপরে স্ক্রল করেছি।")
    } else {
      StepExecutionResult.Blocked("বর্তমান স্ক্রিনে স্ক্রল করার মতো অংশ পাওয়া যায়নি।")
    }
  }

  private fun clickLabelOnScreen(label: String): StepExecutionResult {
    if (label.isBlank()) {
      return StepExecutionResult.Blocked("কোন বাটন বা লেখায় ক্লিক করবো তা পরিষ্কার নয়।")
    }
    val service =
      serviceProvider()
        ?: return StepExecutionResult.Blocked("ক্লিক করার জন্য Accessibility Service চালু নেই।")
    val root =
      service.rootInActiveWindow
        ?: return StepExecutionResult.Blocked("সক্রিয় স্ক্রিন পাওয়া যায়নি।")

    val ok = performClickByLabel(root, label)
    return if (ok) {
      StepExecutionResult.Executed("'$label' ক্লিক করেছি।")
    } else {
      StepExecutionResult.Blocked("স্ক্রিনে '$label' খুঁজে পাওয়া যায়নি।")
    }
  }

  private fun typeTextOnScreen(text: String): StepExecutionResult {
    if (text.isBlank()) {
      return StepExecutionResult.Blocked("কী টাইপ করবো তা বলেননি।")
    }
    val service =
      serviceProvider()
        ?: return StepExecutionResult.Blocked("টাইপ করার জন্য Accessibility Service চালু নেই।")
    val root =
      service.rootInActiveWindow
        ?: return StepExecutionResult.Blocked("সক্রিয় স্ক্রিন পাওয়া যায়নি।")

    val ok = performTypeIntoFocusedOrEditable(root, text)
    return if (ok) {
      StepExecutionResult.Executed("\"$text\" টাইপ করেছি।")
    } else {
      StepExecutionResult.Blocked("স্ক্রিনে কোনো সক্রিয় লেখার বক্স পাওয়া যায়নি।")
    }
  }

  private fun openDialer(rawTarget: String): StepExecutionResult {
    val resolvedNumber = ContactResolver.findPhoneNumber(context, rawTarget)
    val digits =
      resolvedNumber
        ?: rawTarget.filterIndexed { i, c -> c.isDigit() || (c == '+' && i == 0) }
    if (digits.isBlank()) {
      return StepExecutionResult.Blocked("বৈধ ফোন নম্বর বা কনট্যাক্ট পাওয়া যায়নি।")
    }
    val intent =
      Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(intent)
    return StepExecutionResult.Executed("$digits নম্বরের জন্য কল ডায়ালার খুলে দিয়েছি।")
  }

  private fun openMessageComposer(rawTarget: String, body: String): StepExecutionResult {
    val resolvedNumber = ContactResolver.findPhoneNumber(context, rawTarget)
    val digits =
      resolvedNumber
        ?: rawTarget.filterIndexed { i, c -> c.isDigit() || (c == '+' && i == 0) }
    if (digits.isBlank()) {
      return StepExecutionResult.Blocked("মেসেজ পাঠানোর প্রাপক বা নম্বর পাওয়া যায়নি।")
    }
    val intent =
      Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits"))
        .apply {
          if (body.isNotBlank()) putExtra("sms_body", body)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    context.startActivity(intent)
    return StepExecutionResult.Executed("মেসেজ কম্পোজার খুলে দিয়েছি — সেন্ড বাটন চাপুন।")
  }

  private fun performScroll(node: AccessibilityNodeInfo, forward: Boolean): Boolean {
    if (node.isScrollable) {
      val action =
        if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
      if (node.performAction(action)) return true
    }
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      if (performScroll(child, forward)) return true
    }
    return false
  }

  private fun performClickByLabel(root: AccessibilityNodeInfo, label: String): Boolean {
    val directMatches = root.findAccessibilityNodeInfosByText(label)
    if (!directMatches.isNullOrEmpty()) {
      for (node in directMatches) {
        var clickable: AccessibilityNodeInfo? = node
        while (clickable != null) {
          if (clickable.isClickable && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
          }
          clickable = clickable.parent
        }
      }
    }
    return false
  }

  private fun performTypeIntoFocusedOrEditable(
    root: AccessibilityNodeInfo,
    text: String,
  ): Boolean {
    val focused = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: findFirstEditable(root)
    focused ?: return false
    val args =
      Bundle().apply {
        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
      }
    return focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
  }

  private fun findFirstEditable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    if (node.isEditable) return node
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      val found = findFirstEditable(child)
      if (found != null) return found
    }
    return null
  }
}
