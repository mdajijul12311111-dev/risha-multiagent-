package com.example.multiagent.live

import android.content.Context
import android.os.PowerManager
import com.example.multiagent.rules.AdultContentGuard
import com.example.multiagent.rules.RishaWakeMatcher
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.AgentActionRequest
import com.example.multiagent.security.AgentActionType
import com.example.multiagent.security.GuardDecision
import com.example.multiagent.security.InputSource

data class LiveScreenDecision(
  val canTalkLive: Boolean,
  val canControlScreenNow: Boolean,
  val statusBangla: String,
  val guardDecision: GuardDecision? = null,
)

class LiveScreenControlManager(
  context: Context,
  private val actionGuard: ActionGuard,
  private val screenInteractiveProvider: (() -> Boolean)? = null,
) {
  private val powerManager: PowerManager? =
    runCatching { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }.getOrNull()
  private var partialWakeLock: PowerManager.WakeLock? = null

  var isLiveTalkingEnabled: Boolean = true
  var allowScreenControlWhenScreenOff: Boolean = false

  fun isScreenInteractive(): Boolean =
    screenInteractiveProvider?.invoke() ?: powerManager?.isInteractive ?: true

  fun setKeepAwakeWhileTalking(keepAwake: Boolean) {
    val pm = powerManager ?: return
    runCatching {
      if (keepAwake) {
        if (partialWakeLock == null) {
          partialWakeLock =
            pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Risha:LiveTalkingLock").apply {
              setReferenceCounted(false)
            }
        }
        if (partialWakeLock?.isHeld == false) {
          partialWakeLock?.acquire(10 * 60 * 1000L) // সর্বোচ্চ ১০ মিনিটের সীমা
        }
      } else {
        if (partialWakeLock?.isHeld == true) {
          partialWakeLock?.release()
        }
      }
    }
  }

  fun evaluateLiveTurn(
    rawCommand: String,
    actionType: AgentActionType,
    target: String,
    summary: String,
    ownerVoiceVerified: Boolean = true,
    requiresConfirmation: Boolean =
      actionType in
        setOf(
          AgentActionType.SEND_MESSAGE,
          AgentActionType.TYPE_TEXT,
          AgentActionType.MAKE_CALL,
        ),
  ): LiveScreenDecision {
    val screenOn = isScreenInteractive()

    if (actionGuard.isKillSwitchEnabled) {
      return LiveScreenDecision(
        canTalkLive = false,
        canControlScreenNow = false,
        statusBangla = "কিল-সুইচ চালু থাকায় লাইভ টকিং ও স্ক্রিন কন্ট্রোল বন্ধ আছে।",
      )
    }

    if (!ownerVoiceVerified) {
      return LiveScreenDecision(
        canTalkLive = isLiveTalkingEnabled,
        canControlScreenNow = false,
        statusBangla = "ওনার ভয়েস যাচাই হয়নি; স্ক্রিন কন্ট্রোল ব্লক করা হয়েছে।",
      )
    }

    if (
      AdultContentGuard.containsAdultOr18Plus(rawCommand) ||
        AdultContentGuard.containsAdultOr18Plus(summary)
    ) {
      return LiveScreenDecision(
        canTalkLive = isLiveTalkingEnabled,
        canControlScreenNow = false,
        statusBangla = AdultContentGuard.safeRefusalMessage(),
      )
    }

    if (!RishaWakeMatcher.isCallingRisha(rawCommand)) {
      return LiveScreenDecision(
        canTalkLive = false,
        canControlScreenNow = false,
        statusBangla = "'রিশা' না ডাকলে অ্যাকশন শুরু হবে না।",
      )
    }

    if (!screenOn && !allowScreenControlWhenScreenOff) {
      return LiveScreenDecision(
        canTalkLive = isLiveTalkingEnabled,
        canControlScreenNow = false,
        statusBangla = "স্ক্রিন অফ অবস্থায় স্ক্রিন কন্ট্রোল বন্ধ রাখা হয়েছে। স্ক্রিন অন করুন বা অপশন চালু করুন।",
      )
    }

    val req =
      AgentActionRequest(
        type = actionType,
        source = InputSource.USER_DIRECT,
        target = target,
        summary = summary,
        requiresConfirmation = requiresConfirmation,
      )
    val decision = actionGuard.evaluate(req)
    val allowedNow = decision is GuardDecision.Allow

    return LiveScreenDecision(
      canTalkLive = isLiveTalkingEnabled,
      canControlScreenNow = allowedNow,
      statusBangla =
        when {
          allowedNow && !screenOn -> "স্ক্রিন অফ অবস্থাতেও অনুমোদিত অ্যাকশন প্রস্তুত।"
          allowedNow -> "স্ক্রিন অন আছে; অ্যাকশন অনুমোদিত।"
          decision is GuardDecision.RequireConfirmation -> "অ্যাকশনের জন্য ইউজারের অনুমোদন প্রয়োজন।"
          else -> "গার্ড থেকে অ্যাকশন ব্লক করা হয়েছে।"
        },
      guardDecision = decision,
    )
  }

  fun releaseWakeLock() {
    runCatching {
      if (partialWakeLock?.isHeld == true) {
        partialWakeLock?.release()
      }
    }
    partialWakeLock = null
  }
}
