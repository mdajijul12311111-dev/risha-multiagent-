package com.example.multiagent.voice

import java.util.Locale

enum class ParsedIntentType {
  KILL_STOP,
  RESUME_SYSTEM,
  OPEN_APP,
  SCROLL_DOWN,
  SCROLL_UP,
  NAVIGATE_BACK,
  NAVIGATE_HOME,
  CLICK_TARGET,
  TYPE_OR_SEARCH,
  CALL_PERSON,
  MESSAGE_PERSON,
  UNKNOWN,
}

data class ParsedCommand(
  val intent: ParsedIntentType,
  val target: String = "",
  val parameter: String = "",
  val requiresConfirmation: Boolean = false,
  val rawUtterance: String,
)

object CommandIntentParser {

  private val knownAppPackages =
    mapOf(
      "youtube" to "com.google.android.youtube",
      "ইউটিউব" to "com.google.android.youtube",
      "whatsapp" to "com.whatsapp",
      "হোয়াটসঅ্যাপ" to "com.whatsapp",
      "হোয়াটসঅ্যাপ" to "com.whatsapp",
      "settings" to "android.settings",
      "সেটিংস" to "android.settings",
      "camera" to "com.android.camera",
      "ক্যামেরা" to "com.android.camera",
    )

  fun parse(utterance: String): ParsedCommand {
    val clean = utterance.trim().replace(Regex("\\s+"), " ")
    if (clean.isEmpty()) {
      return ParsedCommand(ParsedIntentType.UNKNOWN, rawUtterance = utterance)
    }

    val lower = clean.lowercase(Locale.ROOT)

    // ১. সর্বোচ্চ অগ্রাধিকার: Kill Switch / Stop
    if (
      lower == "stop" ||
        lower == "থামো" ||
        lower.contains("সব বন্ধ") ||
        lower.contains("stop all") ||
        lower.contains("kill switch") ||
        lower == "kill"
    ) {
      return ParsedCommand(intent = ParsedIntentType.KILL_STOP, rawUtterance = clean)
    }

    if (lower == "start" || lower.contains("আবার চালু") || lower.contains("resume")) {
      return ParsedCommand(intent = ParsedIntentType.RESUME_SYSTEM, rawUtterance = clean)
    }

    // ২. কল বা মেসেজ (সংবেদনশীল কাজ -> কনফার্মেশন আবশ্যক)
    if (lower.contains("কল দাও") || lower.contains("কল করো") || lower.startsWith("call ")) {
      val recipient = extractRecipientForCall(clean)
      return ParsedCommand(
        intent = ParsedIntentType.CALL_PERSON,
        target = recipient,
        requiresConfirmation = true,
        rawUtterance = clean,
      )
    }

    if (lower.contains("মেসেজ") || lower.contains("message") || lower.contains("sms")) {
      val recipient = extractRecipientForMessage(clean)
      val body = extractMessageBody(clean)
      return ParsedCommand(
        intent = ParsedIntentType.MESSAGE_PERSON,
        target = recipient,
        parameter = body,
        requiresConfirmation = true,
        rawUtterance = clean,
      )
    }

    // ৩. স্ক্রল ও নেভিগেশন
    if (
      lower.contains("নিচে নামো") ||
        lower.contains("নিচে যাও") ||
        lower.contains("স্ক্রল নিচে") ||
        lower.contains("scroll down")
    ) {
      return ParsedCommand(ParsedIntentType.SCROLL_DOWN, target = "down", rawUtterance = clean)
    }
    if (
      lower.contains("উপরে যাও") ||
        lower.contains("উপরে ওঠো") ||
        lower.contains("স্ক্রল উপরে") ||
        lower.contains("scroll up")
    ) {
      return ParsedCommand(ParsedIntentType.SCROLL_UP, target = "up", rawUtterance = clean)
    }
    if (
      lower.contains("পেছনে যাও") ||
        lower.contains("ফিরে যাও") ||
        lower.contains("ব্যাক") ||
        lower == "back"
    ) {
      return ParsedCommand(ParsedIntentType.NAVIGATE_BACK, target = "back", rawUtterance = clean)
    }
    if (lower.contains("হোমে যাও") || lower.contains("হোম স্ক্রিন") || lower == "home") {
      return ParsedCommand(ParsedIntentType.NAVIGATE_HOME, target = "home", rawUtterance = clean)
    }

    // ৪. টাইপ করা / সার্চ করা
    if (
      lower.contains("লেখো") ||
        lower.contains("লিখো") ||
        lower.contains("টাইপ") ||
        lower.startsWith("type ") ||
        lower.contains("সার্চ") ||
        lower.startsWith("search ")
    ) {
      val (fieldTarget, textToWrite) = extractFieldAndText(clean)
      return ParsedCommand(
        intent = ParsedIntentType.TYPE_OR_SEARCH,
        target = fieldTarget,
        parameter = textToWrite,
        rawUtterance = clean,
      )
    }

    // ৫. ক্লিক / ট্যাপ করা
    if (
      lower.contains("ক্লিক") ||
        lower.contains("চাপো") ||
        lower.contains("ট্যাপ") ||
        lower.startsWith("tap ") ||
        lower.contains("click")
    ) {
      val clickTarget = extractClickTarget(clean)
      return ParsedCommand(
        intent = ParsedIntentType.CLICK_TARGET,
        target = clickTarget,
        rawUtterance = clean,
      )
    }

    // ৬. অ্যাপ খোলা
    if (
      lower.contains("খোলো") ||
        lower.contains("ওপেন") ||
        lower.contains("চালু করো") ||
        lower.startsWith("open ") ||
        lower.contains(" open")
    ) {
      val appName = extractAppName(clean)
      val pkg = resolvePackageName(appName)
      return ParsedCommand(
        intent = ParsedIntentType.OPEN_APP,
        target = appName,
        parameter = pkg,
        rawUtterance = clean,
      )
    }

    // সরাসরি পরিচিত অ্যাপের নাম বললেও অ্যাপ ওপেন ধরা যাবে
    val matchedPkg = knownAppPackages.entries.firstOrNull { (key, _) -> lower.contains(key) }
    if (matchedPkg != null) {
      return ParsedCommand(
        intent = ParsedIntentType.OPEN_APP,
        target = matchedPkg.key,
        parameter = matchedPkg.value,
        rawUtterance = clean,
      )
    }

    return ParsedCommand(ParsedIntentType.UNKNOWN, rawUtterance = clean)
  }

  private fun resolvePackageName(appName: String): String {
    val key = appName.trim().lowercase(Locale.ROOT)
    knownAppPackages[key]?.let { return it }
    return knownAppPackages.entries.firstOrNull { (alias, _) -> key.contains(alias) }?.value.orEmpty()
  }

  private fun extractAppName(text: String): String {
    return text
      .replace(Regex("(?i)(?:^|\\s)(ওপেন করো|চালু করো|খোলো|ওপেন|open)(?=\\s|$)"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
  }

  private fun extractClickTarget(text: String): String {
    return text
      .replace(Regex("(?i)(বাটনে|বাটন|উপরে|এ)?\\s*(ক্লিক করো|ট্যাপ করো|চাপো|ক্লিক|ট্যাপ|click)"), " ")
      .replace(Regex("(?i)^tap\\s+"), "")
      .replace(Regex("\\s+"), " ")
      .trim()
  }

  private fun extractFieldAndText(text: String): Pair<String, String> {
    val fieldHint =
      if (text.contains("সার্চ বক্স", ignoreCase = true) || text.contains("search", ignoreCase = true)) {
        "search_box"
      } else {
        "focused_field"
      }
    val cleaned =
      text
        .replace(Regex("(?i)সার্চ বক্সে\\s*(লেখো|লিখো)?"), "")
        .replace(Regex("(?i)(টাইপ করো|লেখো|লিখো|টাইপ|সার্চ করো|সার্চ)"), "")
        .replace(Regex("(?i)^(type|search)\\s+"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
    return fieldHint to cleaned
  }

  private fun extractRecipientForCall(text: String): String {
    return text
      .replace(Regex("(?i)(কে\\s*)?(কল দাও|কল করো)"), "")
      .replace(Regex("(?i)^call\\s+"), "")
      .trim()
  }

  private fun extractRecipientForMessage(text: String): String {
    return text
      .replace(Regex("(?i)(কে|কে\\s*একটা|কে\\s*একটি)?\\s*(মেসেজ পাঠাও|মেসেজ দাও|মেসেজ|message|sms).*"), "")
      .trim()
  }

  private fun extractMessageBody(text: String): String {
    val lower = text.lowercase(Locale.ROOT)
    val delimiter =
      listOf("মেসেজ পাঠাও", "মেসেজ দাও", "মেসেজ", "message", "sms").firstOrNull { lower.contains(it) }
        ?: return ""
    val idx = text.indexOf(delimiter, ignoreCase = true)
    return if (idx >= 0) text.substring(idx + delimiter.length).trim() else ""
  }
}
