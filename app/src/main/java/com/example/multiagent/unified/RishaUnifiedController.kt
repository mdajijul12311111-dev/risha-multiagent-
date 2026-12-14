package com.example.multiagent.unified

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import com.example.multiagent.character.CharacterActivity
import com.example.multiagent.character.VoiceGender
import com.example.multiagent.mode.AppExecutionContext
import com.example.multiagent.mode.MultiLangAvroParser
import com.example.multiagent.rules.AdultContentGuard
import com.example.multiagent.rules.RishaWakeMatcher
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.AgentActionRequest
import com.example.multiagent.security.AgentActionType
import com.example.multiagent.security.GuardDecision
import com.example.multiagent.security.InputSource
import java.util.Locale

enum class RishaStyleMode(val label: String, val pitch: Float, val rate: Float) {
  VILLAIN("ভিলেন", pitch = 0.90f, rate = 0.92f),
  CUTE_ROMANTIC("কিউট রোমান্টিক", pitch = 1.09f, rate = 0.95f),
  CALM_STRATEGIST("শান্ত স্ট্র্যাটেজিস্ট", pitch = 0.97f, rate = 0.95f),
  ENERGETIC("এনার্জেটিক", pitch = 1.06f, rate = 1.06f),
}

object StyleAutoDetector {
  fun detectStyle(text: String, fallback: RishaStyleMode): RishaStyleMode {
    val lower = text.lowercase(Locale.ROOT)
    return when {
      listOf("villain", "dark", "হুমকি", "ভিলেন", "ক্ষমতা").any { it in lower } ->
        RishaStyleMode.VILLAIN
      listOf("romantic", "cute", "মিষ্টি", "ভালোবাসা", "কিউট").any { it in lower } ->
        RishaStyleMode.CUTE_ROMANTIC
      listOf("calm", "plan", "শান্ত", "পরিকল্পনা", "ভাগ্য", "স্ট্র্যাটেজিস্ট").any { it in lower } ->
        RishaStyleMode.CALM_STRATEGIST
      listOf("fast", "energy", "চলো", "দ্রুত", "এনার্জেটিক", "মজা").any { it in lower } ->
        RishaStyleMode.ENERGETIC
      else -> fallback
    }
  }
}

class RishaUnifiedController(
  private val context: Context,
  private val actionGuard: ActionGuard,
) {
  private val allowedPackages = mutableSetOf<String>()
  private val busyQueue = mutableListOf<String>()
  var busyModeEnabled: Boolean = false
  var ownerVoiceVerified: Boolean = true
  var currentGender: VoiceGender = VoiceGender.FEMALE
  var currentActivity: CharacterActivity = CharacterActivity.IDLE
  var currentStyle: RishaStyleMode = RishaStyleMode.CALM_STRATEGIST

  fun setAppControlPermission(packageName: String, granted: Boolean) {
    val clean = packageName.trim()
    if (clean.isEmpty()) return
    if (granted) allowedPackages.add(clean)
    else allowedPackages.remove(clean)
  }

  fun hasAppControlPermission(packageName: String): Boolean =
    allowedPackages.contains(packageName.trim())

  fun openAccessibilitySettings() {
    val intent =
      Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(intent)
  }

  fun recordBusyItem(sender: String, summary: String, isUrgent: Boolean): String {
    val entry = "$sender: $summary"
    busyQueue.add(entry)
    return if (isUrgent) {
      "জরুরি বার্তা এসেছে — $entry"
    } else {
      "ব্যস্ত মোডে সংরক্ষিত হয়েছে।"
    }
  }

  fun consumeBusySummary(): String {
    if (busyQueue.isEmpty()) return "ব্যস্ত সময়ে কোনো নতুন কল বা মেসেজ জমা হয়নি।"
    val out = busyQueue.joinToString(" | ")
    busyQueue.clear()
    return "ব্যস্ত সময়ের সারাংশ: $out"
  }

  fun handleIncomingInput(
    rawText: String,
    source: InputSource,
    execContext: AppExecutionContext,
  ): String {
    if (actionGuard.isKillSwitchEnabled) return "কিল-সুইচ চালু থাকায় কোনো অ্যাকশন চলবে না।"
    if (source != InputSource.USER_DIRECT || !ownerVoiceVerified) {
      return "শুধুমাত্র যাচাইকৃত ইউজারের সরাসরি নির্দেশই গ্রহণযোগ্য।"
    }
    if (AdultContentGuard.containsAdultOr18Plus(rawText)) {
      return AdultContentGuard.safeRefusalMessage()
    }
    if (!RishaWakeMatcher.isCallingRisha(rawText)) {
      return ""
    }

    currentStyle = StyleAutoDetector.detectStyle(rawText, currentStyle)
    currentActivity = CharacterActivity.TALKING
    val norm = MultiLangAvroParser.normalizeCommand(rawText)
    return "[${currentStyle.label} | $execContext] রিশা প্রস্তুত: $norm"
  }

  fun prepareMessageAction(recipient: String, messageText: String): GuardDecision {
    if (AdultContentGuard.containsAdultOr18Plus(messageText)) {
      return GuardDecision.Block(AdultContentGuard.safeRefusalMessage())
    }
    val req =
      AgentActionRequest(
        type = AgentActionType.SEND_MESSAGE,
        source = InputSource.USER_DIRECT,
        target = recipient.trim(),
        summary = "মেসেজ ড্রাফট: '$messageText' -> $recipient",
        requiresConfirmation = true,
      )
    return actionGuard.evaluate(req)
  }

  fun autoTypeInChatBox(
    service: AccessibilityService,
    packageName: String,
    chatText: String,
  ): GuardDecision {
    if (!hasAppControlPermission(packageName)) {
      return GuardDecision.Block("এই অ্যাপ বা চ্যাট স্ক্রিনে নিয়ন্ত্রণের পারমিশন দেওয়া নেই: $packageName")
    }
    if (AdultContentGuard.containsAdultOr18Plus(chatText)) {
      return GuardDecision.Block(AdultContentGuard.safeRefusalMessage())
    }

    val req =
      AgentActionRequest(
        type = AgentActionType.TYPE_TEXT,
        source = InputSource.USER_DIRECT,
        target = packageName,
        summary = "চ্যাট বক্সে অটো-টাইপিং: $chatText",
        requiresConfirmation = true,
      )
    val decision = actionGuard.evaluate(req)
    if (decision is GuardDecision.Allow) {
      val root =
        service.rootInActiveWindow ?: return GuardDecision.Block("সক্রিয় স্ক্রিন পাওয়া যায়নি।")
      val editable =
        findEditableField(root) ?: return GuardDecision.Block("টেক্সট ইনপুট ফিল্ড পাওয়া যায়নি।")
      val args =
        Bundle().apply {
          putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, chatText)
        }
      editable.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }
    return decision
  }

  private fun findEditableField(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
    if (node.isEditable && node.isFocusable) return node
    for (i in 0 until node.childCount) {
      val child = node.getChild(i) ?: continue
      val found = findEditableField(child)
      if (found != null) return found
    }
    return null
  }
}
