package com.example.multiagent.setup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import com.example.multiagent.rules.AdultContentGuard
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.InputSource

enum class SetupStep(val label: String) {
  API_KEY("API Key"),
  PERMISSIONS("পারমিশন"),
  VOICE_ENROLLMENT("ভয়েস এনরোল"),
  READY("প্রস্তুত"),
}

enum class VoiceCheckVerdict {
  AUTHORIZED_OWNER,
  NOT_ENROLLED,
  OTHER_VOICE_BLOCKED,
  NOISY_OR_SHORT,
}

data class VoiceCheckResult(
  val verdict: VoiceCheckVerdict,
  val confidence: Float,
  val banglaReason: String,
)

class OwnerVoiceChecker(
  private val matchThreshold: Float = 0.80f,
) {
  private val enrolledSamples = mutableListOf<String>()

  fun isOwnerEnrolled(): Boolean = enrolledSamples.size >= 2

  fun enrollOwnerVoiceSample(sampleTextOrFeature: String): Boolean {
    val clean = sampleTextOrFeature.trim()
    if (clean.length < 3) return false
    enrolledSamples.add(clean)
    return true
  }

  fun resetOwnerVoice() {
    enrolledSamples.clear()
  }

  /**
   * similarityScore (0.0f..1.0f) স্পিকার/ভয়েস ভেরিফিকেশন স্কোর থেকে আসে।
   * অন্য কারও ভয়েস বা কম স্কোর হলে সাথে সাথে ব্লক করে।
   */
  fun checkVoice(
    similarityScore: Float,
    isTooShortOrNoise: Boolean = false,
  ): VoiceCheckResult {
    if (!isOwnerEnrolled()) {
      return VoiceCheckResult(
        verdict = VoiceCheckVerdict.NOT_ENROLLED,
        confidence = 0f,
        banglaReason = "আগে নিজের ভয়েস এনরোল করুন। অন্য কেউ বা অযাচাইকৃত ভয়েস কাজ করবে না।",
      )
    }
    if (isTooShortOrNoise) {
      return VoiceCheckResult(
        verdict = VoiceCheckVerdict.NOISY_OR_SHORT,
        confidence = similarityScore.coerceIn(0f, 1f),
        banglaReason = "ভয়েস খুব ছোট বা অস্পষ্ট ছিল; আবার স্পষ্ট করে নিজের কণ্ঠে বলুন।",
      )
    }
    val score = similarityScore.coerceIn(0f, 1f)
    return if (score >= matchThreshold) {
      VoiceCheckResult(
        verdict = VoiceCheckVerdict.AUTHORIZED_OWNER,
        confidence = score,
        banglaReason = "ইউজার ভয়েস যাচাই সফল (${"%.2f".format(score)})।",
      )
    } else {
      VoiceCheckResult(
        verdict = VoiceCheckVerdict.OTHER_VOICE_BLOCKED,
        confidence = score,
        banglaReason =
          "এটি অনুমোদিত ইউজারের ভয়েস নয় (স্কোর ${"%.2f".format(score)} < $matchThreshold)। অন্য কারও ভয়েসে কাজ করবে না।",
      )
    }
  }
}

data class PermissionStatusSnapshot(
  val canDrawOverlayOverview: Boolean,
  val isNotificationAccessEnabled: Boolean,
  val messageOptionEnabled: Boolean,
  val notificationOptionEnabled: Boolean,
  val overviewOptionEnabled: Boolean,
)

class RishaPermissionController(
  private val context: Context,
) {
  var messageOptionEnabled: Boolean = false
  var notificationOptionEnabled: Boolean = false
  var overviewOptionEnabled: Boolean = false

  fun getSnapshot(): PermissionStatusSnapshot {
    val overlayAllowed = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
    val notifListenerAllowed =
      runCatching {
          NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
        }
        .getOrDefault(false)

    return PermissionStatusSnapshot(
      canDrawOverlayOverview = overlayAllowed,
      isNotificationAccessEnabled = notifListenerAllowed,
      messageOptionEnabled = messageOptionEnabled,
      notificationOptionEnabled = notificationOptionEnabled,
      overviewOptionEnabled = overviewOptionEnabled,
    )
  }

  fun openOverviewOverlayPermissionScreen() {
    runCatching {
      val intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
          )
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
    }
  }

  fun openNotificationAccessScreen() {
    runCatching {
      val intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
    }
  }

  fun openAccessibilityPermissionScreen() {
    runCatching {
      val intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      context.startActivity(intent)
    }
  }
}

class StrictVoiceGatedCommandRunner(
  private val actionGuard: ActionGuard,
  private val voiceChecker: OwnerVoiceChecker,
) {
  fun runIfOwnerVoiceVerified(
    commandText: String,
    source: InputSource,
    voiceSimilarityScore: Float,
    isTooShortOrNoise: Boolean = false,
  ): Pair<Boolean, String> {
    if (actionGuard.isKillSwitchEnabled) {
      return false to "কিল-সুইচ চালু থাকায় কোনো কাজ করা যাবে না।"
    }
    if (source != InputSource.USER_DIRECT) {
      return false to "শুধুমাত্র সরাসরি ইউজার ইনপুট অনুমোদিত।"
    }
    if (AdultContentGuard.containsAdultOr18Plus(commandText)) {
      return false to AdultContentGuard.safeRefusalMessage()
    }
    val voiceRes = voiceChecker.checkVoice(voiceSimilarityScore, isTooShortOrNoise)
    if (voiceRes.verdict != VoiceCheckVerdict.AUTHORIZED_OWNER) {
      return false to voiceRes.banglaReason
    }
    return true to "ভয়েস যাচাই হয়েছে। কমান্ড কার্যকর করার জন্য প্রস্তুত: $commandText"
  }
}
