package com.example.multiagent.step1

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.multiagent.AgentAccessibilityService
import com.example.multiagent.guard.CommandSafetyVerdict
import com.example.multiagent.guard.NoiseAndTargetGuard
import java.util.Locale

class RishaAccessibilityService : AccessibilityService() {

  override fun onServiceConnected() {
    super.onServiceConnected()
    instance = this
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

  override fun onInterrupt() = Unit

  override fun onDestroy() {
    if (instance === this) {
      instance = null
    }
    super.onDestroy()
  }

  fun scrollActiveScreen(forward: Boolean): Boolean {
    val root = rootInActiveWindow ?: return false
    val action =
      if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
      else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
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

  fun clickByTextOrDesc(label: String): Boolean {
    if (label.isBlank()) return false
    val root = rootInActiveWindow ?: return false
    val matches = root.findAccessibilityNodeInfosByText(label) ?: emptyList()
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

  fun setTextInFocusedField(value: String): Boolean {
    if (value.isBlank()) return false
    val root = rootInActiveWindow ?: return false
    val target = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
    val args =
      Bundle().apply {
        putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
      }
    return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
  }

  fun runGlobal(action: Int): Boolean = performGlobalAction(action)

  companion object {
    @Volatile
    var instance: RishaAccessibilityService? = null
      private set

    fun isEnabled(context: Context): Boolean {
      if (instance != null || AgentAccessibilityService.isConnected.value) return true
      val enabledServices =
        Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
          )
          .orEmpty()
      val rishaExpected = "${context.packageName}/${RishaAccessibilityService::class.java.name}"
      val agentExpected = "${context.packageName}/${AgentAccessibilityService::class.java.name}"
      return enabledServices.split(':').any {
        it.equals(rishaExpected, ignoreCase = true) ||
          it.equals(agentExpected, ignoreCase = true)
      }
    }
  }
}

enum class Step1Intent {
  KILL_SWITCH,
  RESUME,
  OPEN_APP,
  SCROLL_DOWN,
  SCROLL_UP,
  CLICK_TARGET,
  TYPE_TEXT,
  BACK,
  HOME,
  UNKNOWN,
}

data class Step1Command(
  val intent: Step1Intent,
  val target: String = "",
  val value: String = "",
  val raw: String = "",
)

class Step1Guard(
  private val maxScrollsPerWindow: Int = 6,
  private val windowMs: Long = 15_000L,
) {
  @Volatile
  var isStopped: Boolean = false
    private set

  private val scrollHistory = ArrayDeque<Long>()

  @Synchronized
  fun tripKillSwitch() {
    isStopped = true
    scrollHistory.clear()
  }

  @Synchronized
  fun resume() {
    isStopped = false
    scrollHistory.clear()
  }

  @Synchronized
  fun allowScroll(now: Long = System.currentTimeMillis()): Boolean {
    if (isStopped) return false
    while (scrollHistory.isNotEmpty() && now - scrollHistory.first() > windowMs) {
      scrollHistory.removeFirst()
    }
    if (scrollHistory.size >= maxScrollsPerWindow) return false
    scrollHistory.addLast(now)
    return true
  }
}

object Step1Parser {
  private val appMap =
    mapOf(
      "youtube" to "com.google.android.youtube",
      "ইউটিউব" to "com.google.android.youtube",
      "whatsapp" to "com.whatsapp",
      "হোয়াটসঅ্যাপ" to "com.whatsapp",
      "হোয়াটসঅ্যাপ" to "com.whatsapp",
      "settings" to "android.settings",
      "সেটিংস" to "android.settings",
    )

  private val openVerbRegex =
    Regex("(?:^|\\s)(ওপেন করো|চালু করো|খোলো|ওপেন|open)(?=\\s|$)", RegexOption.IGNORE_CASE)

  private val clickVerbRegex =
    Regex(
      "(?:^|\\s)(?:বাটনে|বাটন|উপরে|এ)?\\s*(?:ক্লিক করো|ক্লিক|ট্যাপ করো|ট্যাপ|চাপো|click|tap)(?=\\s|$)",
      RegexOption.IGNORE_CASE,
    )

  fun parse(utterance: String): Step1Command {
    val clean = utterance.trim().replace(Regex("\\s+"), " ")
    if (clean.isEmpty()) return Step1Command(Step1Intent.UNKNOWN, raw = utterance)
    val lower = clean.lowercase(Locale.ROOT)

    // ১. Kill Switch সর্বোচ্চ অগ্রাধিকার
    if (lower == "stop" || lower == "থামো" || lower.contains("সব বন্ধ")) {
      return Step1Command(Step1Intent.KILL_SWITCH, raw = clean)
    }
    if (lower == "start" || lower.contains("আবার চালু") || lower.contains("resume")) {
      return Step1Command(Step1Intent.RESUME, raw = clean)
    }

    // ২. স্ক্রল ও গ্লোবাল
    if (lower.contains("নিচে নামো") || lower.contains("নিচে যাও") || lower.contains("scroll down")) {
      return Step1Command(Step1Intent.SCROLL_DOWN, target = "down", raw = clean)
    }
    if (lower.contains("উপরে যাও") || lower.contains("উপরে ওঠো") || lower.contains("scroll up")) {
      return Step1Command(Step1Intent.SCROLL_UP, target = "up", raw = clean)
    }
    if (lower.contains("পেছনে যাও") || lower.contains("পিছনে যাও") || lower == "back") {
      return Step1Command(Step1Intent.BACK, raw = clean)
    }
    if (lower.contains("হোমে যাও") || lower == "home") {
      return Step1Command(Step1Intent.HOME, raw = clean)
    }

    // ৩. ক্লিক ও টাইপ
    if (
      lower.contains("ক্লিক") ||
        lower.contains("ট্যাপ") ||
        lower.contains("চাপো") ||
        lower.startsWith("tap ") ||
        lower.startsWith("click ")
    ) {
      val label = clean.replace(clickVerbRegex, " ").replace(Regex("\\s+"), " ").trim()
      return Step1Command(Step1Intent.CLICK_TARGET, target = label, raw = clean)
    }
    if (
      lower.contains("লেখো") ||
        lower.contains("লিখো") ||
        lower.contains("টাইপ") ||
        lower.startsWith("type ")
    ) {
      val txt =
        clean
          .replace(Regex("সার্চ বক্সে\\s*(লেখো|লিখো)?"), " ")
          .replace(Regex("(?:^|\\s)(লেখো|লিখো|টাইপ করো|টাইপ|type)(?=\\s|$)", RegexOption.IGNORE_CASE), " ")
          .replace(Regex("\\s+"), " ")
          .trim()
      return Step1Command(Step1Intent.TYPE_TEXT, value = txt, raw = clean)
    }

    // ৪. অ্যাপ খোলা
    if (
      lower.contains("খোলো") ||
        lower.contains("ওপেন") ||
        lower.contains("চালু করো") ||
        lower.startsWith("open ")
    ) {
      val appName = clean.replace(openVerbRegex, " ").replace(Regex("\\s+"), " ").trim()
      val pkg = appMap[appName.lowercase(Locale.ROOT)] ?: ""
      return Step1Command(Step1Intent.OPEN_APP, target = appName, value = pkg, raw = clean)
    }

    appMap.entries.firstOrNull { lower.contains(it.key) }?.let {
      return Step1Command(Step1Intent.OPEN_APP, target = it.key, value = it.value, raw = clean)
    }

    return Step1Command(Step1Intent.UNKNOWN, raw = clean)
  }
}

class Step1Controller(
  private val context: Context,
  private val guard: Step1Guard,
) {
  fun runCommand(cmd: Step1Command, confidenceScore: Float? = null): String {
    when (
      val verdict =
        NoiseAndTargetGuard.verify(
          command = cmd,
          confidenceScore = confidenceScore,
          isSystemKilled = guard.isStopped,
        )
    ) {
      is CommandSafetyVerdict.KilledImmediately -> {
        guard.tripKillSwitch()
        return verdict.messageBn
      }
      is CommandSafetyVerdict.RejectedNoiseOrIncomplete -> return verdict.reasonBn
      is CommandSafetyVerdict.NeedsConfirmation -> return verdict.summaryBn
      is CommandSafetyVerdict.SafeToRun -> Unit
    }
    if (cmd.intent == Step1Intent.RESUME) {
      guard.resume()
      return "সিস্টেম আবার প্রস্তুত।"
    }

    return when (cmd.intent) {
      Step1Intent.OPEN_APP -> openApp(cmd.value, cmd.target)
      Step1Intent.SCROLL_DOWN -> {
        if (!guard.allowScroll()) "স্ক্রল সীমায় থামানো হয়েছে।"
        else if (performActiveScroll(forward = true)) "নিচে স্ক্রল করা হয়েছে।"
        else "স্ক্রল করা যায়নি; Accessibility চালু আছে কি না দেখুন।"
      }
      Step1Intent.SCROLL_UP -> {
        if (!guard.allowScroll()) "স্ক্রল সীমায় থামানো হয়েছে।"
        else if (performActiveScroll(forward = false)) "উপরে স্ক্রল করা হয়েছে।"
        else "স্ক্রল করা যায়নি; Accessibility চালু আছে কি না দেখুন।"
      }
      Step1Intent.CLICK_TARGET -> {
        val clicked =
          RishaAccessibilityService.instance?.clickByTextOrDesc(cmd.target) == true ||
            AgentAccessibilityService.getInstance()?.clickNodeByText(cmd.target) == true
        if (clicked) "\"${cmd.target}\" ক্লিক করা হয়েছে।"
        else "\"${cmd.target}\" খুঁজে পাওয়া যায়নি।"
      }
      Step1Intent.TYPE_TEXT -> {
        val typed =
          RishaAccessibilityService.instance?.setTextInFocusedField(cmd.value) == true ||
            AgentAccessibilityService.getInstance()?.typeIntoFocusedInput(cmd.value) == true
        if (typed) "টেক্সট লেখা হয়েছে।" else "সক্রিয় টেক্সট বক্স পাওয়া যায়নি।"
      }
      Step1Intent.BACK -> {
        val svc = RishaAccessibilityService.instance ?: AgentAccessibilityService.getInstance()
        if (svc?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) == true) {
          "পেছনে যাওয়া হয়েছে।"
        } else {
          "Back কাজ করেনি।"
        }
      }
      Step1Intent.HOME -> {
        val svc = RishaAccessibilityService.instance ?: AgentAccessibilityService.getInstance()
        if (svc?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) == true) {
          "হোমে যাওয়া হয়েছে।"
        } else {
          "Home কাজ করেনি।"
        }
      }
      Step1Intent.UNKNOWN -> "কমান্ডটি স্পষ্ট নয়; সহজ ও ছোট কমান্ড বলুন।"
      Step1Intent.KILL_SWITCH, Step1Intent.RESUME -> ""
    }
  }

  private fun performActiveScroll(forward: Boolean): Boolean {
    RishaAccessibilityService.instance?.let { return it.scrollActiveScreen(forward) }
    val root = AgentAccessibilityService.getInstance()?.rootInActiveWindow ?: return false
    val action =
      if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
      else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
    return findAndScrollNode(root, action)
  }

  private fun findAndScrollNode(node: AccessibilityNodeInfo, action: Int): Boolean {
    if (node.isScrollable && node.performAction(action)) return true
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      if (findAndScrollNode(child, action)) return true
    }
    return false
  }

  private fun openApp(pkg: String, label: String): String {
    if (pkg == "android.settings") {
      context.startActivity(
        Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      )
      return "Settings খোলা হয়েছে।"
    }
    val pm = context.packageManager
    val intent =
      if (pkg.isNotBlank()) {
        pm.getLaunchIntentForPackage(pkg)
      } else {
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(launcherIntent, 0)
          .firstOrNull { info ->
            label.isNotBlank() &&
              info.loadLabel(pm).toString().contains(label, ignoreCase = true)
          }
          ?.let { pm.getLaunchIntentForPackage(it.activityInfo.packageName) }
      }
    return if (intent != null) {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
      "$label খোলা হয়েছে।"
    } else {
      "\"$label\" অ্যাপটি পাওয়া যায়নি।"
    }
  }
}
