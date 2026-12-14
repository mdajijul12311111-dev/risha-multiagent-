package com.example.multiagent.rules

import android.content.Context
import android.content.Intent
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.AgentActionRequest
import com.example.multiagent.security.AgentActionType
import com.example.multiagent.security.GuardDecision
import com.example.multiagent.security.InputSource

// ১. "রিশা" নাম দিয়ে ডাকলে সাড়া দেওয়ার নিয়ম
object RishaWakeMatcher {
  private val wakeAliases = listOf("রিশা", "রিশাকে", "রিশা বলো", "risha", "hey risha", "hi risha")

  fun isCallingRisha(rawText: String): Boolean {
    val normalized = rawText.trim().lowercase()
    if (normalized.isEmpty()) return false
    return wakeAliases.any { alias -> normalized.contains(alias.lowercase()) }
  }

  fun stripWakeName(rawText: String): String {
    var cleaned = rawText.trim()
    for (alias in wakeAliases.sortedByDescending { it.length }) {
      cleaned = cleaned.replace(alias, "", ignoreCase = true).trim()
    }
    return cleaned.removePrefix(",").removePrefix("।").trim()
  }
}

// ২. ১৮+ / অ্যাডাল্ট কন্টেন্ট আটকে দেওয়ার ফিল্টার
object AdultContentGuard {
  private val blockedKeywords =
    listOf(
      "18+",
      "১৮+",
      "nsfw",
      "porn",
      "sex",
      "xxx",
      "nude",
      "naked",
      "পর্ন",
      "সেক্স",
      "নগ্ন",
      "অশ্লীল",
      "এডাল্ট",
    )

  fun containsAdultOr18Plus(text: String): Boolean {
    val lower = text.lowercase()
    return blockedKeywords.any { word -> lower.contains(word) }
  }

  fun safeRefusalMessage(): String {
    return "আমি ১৮+ বা অনুপযুক্ত বিষয়ে কথা বলতে বা কাজ করতে পারব না। অন্য কোনো দরকারি কাজে সাহায্য করতে পারি?"
  }
}

// ৩. যেকোনো অনুমোদিত অ্যাপে (সব অ্যাপের জন্য উন্মুক্ত তালিকা) প্রবেশ করার কন্ট্রোলার
class UniversalAppAccessManager(
  private val context: Context,
  private val actionGuard: ActionGuard,
) {
  private val permittedPackages = mutableSetOf<String>()

  fun grantApp(packageName: String) {
    if (packageName.isNotBlank()) permittedPackages.add(packageName.trim())
  }

  fun revokeApp(packageName: String) {
    permittedPackages.remove(packageName.trim())
  }

  fun clearAll() {
    permittedPackages.clear()
  }

  fun grantAllInstalledApps() {
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolveInfos = context.packageManager.queryIntentActivities(intent, 0)
    permittedPackages.clear()
    resolveInfos.forEach { info -> permittedPackages.add(info.activityInfo.packageName) }
  }

  fun isPermitted(packageName: String): Boolean = permittedPackages.contains(packageName)

  fun getPermittedPackages(): Set<String> = permittedPackages.toSet()

  fun openAnyPermittedApp(packageName: String): GuardDecision {
    if (!isPermitted(packageName)) {
      return GuardDecision.Block("App '$packageName' is not permitted in Risha access list.")
    }

    val request =
      AgentActionRequest(
        type = AgentActionType.OPEN_APP,
        source = InputSource.USER_DIRECT,
        target = packageName,
        summary = "Open permitted app $packageName",
      )
    val decision = actionGuard.evaluate(request)
    if (decision is GuardDecision.Allow) {
      val launchIntent =
        context.packageManager.getLaunchIntentForPackage(packageName)
          ?: return GuardDecision.Block("Package not installed: $packageName")
      launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(launchIntent)
    }
    return decision
  }
}

// ৪. একত্রিত কমান্ড গেট: রিশা ডাক + ১৮+ চেক + অ্যাকশন গার্ড
data class CommandGateOutcome(
  val shouldSpeak: Boolean,
  val replyOrBlockReason: String,
  val cleanCommand: String? = null,
)

class RishaCommandGate(
  private val actionGuard: ActionGuard,
) {
  fun processUserInput(rawInput: String, source: InputSource): CommandGateOutcome {
    if (actionGuard.isKillSwitchEnabled) {
      return CommandGateOutcome(shouldSpeak = false, replyOrBlockReason = "Kill switch is ON.")
    }

    if (source != InputSource.USER_DIRECT) {
      return CommandGateOutcome(
        shouldSpeak = false,
        replyOrBlockReason = "External input ignored.",
      )
    }

    if (AdultContentGuard.containsAdultOr18Plus(rawInput)) {
      return CommandGateOutcome(
        shouldSpeak = true,
        replyOrBlockReason = AdultContentGuard.safeRefusalMessage(),
      )
    }

    if (!RishaWakeMatcher.isCallingRisha(rawInput)) {
      return CommandGateOutcome(
        shouldSpeak = false,
        replyOrBlockReason = "Wake word 'রিশা' not detected.",
      )
    }

    val commandBody = RishaWakeMatcher.stripWakeName(rawInput)
    return CommandGateOutcome(
      shouldSpeak = true,
      replyOrBlockReason = "হ্যাঁ, বলুন।",
      cleanCommand = commandBody.ifBlank { "হ্যাঁ, আমি রিশা। কী করতে হবে বলুন?" },
    )
  }
}
