package com.example.multiagent.features

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.unit.dp

// ১. কার্টুন অ্যানিমেশন কোয়ালিটি লেভেল (4K / 2K / Lite)
enum class CartoonQuality(val label: String, val scaleBoost: Float, val cycleMs: Int) {
  ULTRA_4K("4K", scaleBoost = 1.12f, cycleMs = 1400),
  HIGH_2K("2K", scaleBoost = 1.07f, cycleMs = 1800),
  LITE("Lite", scaleBoost = 1.03f, cycleMs = 2400),
}

// ২. মেইন স্ক্রিন কার্টুন অ্যানিমেশন কম্পোনেন্ট
@Composable
fun MainCartoonAvatar(
  quality: CartoonQuality,
  isListeningOrActive: Boolean,
  modifier: Modifier = Modifier,
) {
  val transition = rememberInfiniteTransition(label = "cartoon_anim")
  val pulse by
    transition.animateFloat(
      initialValue = 1.0f,
      targetValue = if (isListeningOrActive) quality.scaleBoost else 1.04f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = quality.cycleMs, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulse",
    )

  Box(
    modifier =
      modifier
        .size(136.dp)
        .scale(pulse)
        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier.size(104.dp).background(MaterialTheme.colorScheme.surface, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Filled.Face,
        contentDescription = "Risha Cartoon Avatar",
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(64.dp),
      )
    }
  }
}

// ৩. আলাদা ফিচার ১: অ্যাপ সুইচ ও টাইপিং কন্ট্রোলার
class AppSwitchAndTypingFeature(
  private val onExecuteApproved: (actionName: String, target: String, text: String?) -> Unit,
) {
  fun requestOpenApp(packageOrAppName: String) {
    onExecuteApproved("OPEN_APP", packageOrAppName, null)
  }

  fun requestTypeText(fieldTarget: String, textToType: String) {
    onExecuteApproved("TYPE_TEXT", fieldTarget, textToType)
  }
}

// ৪. আলাদা ফিচার ২: ব্যস্ত মোড ও কল/মেসেজ সামারি হ্যান্ডলার
data class MissedInteractionItem(
  val sender: String,
  val channel: String,
  val summary: String,
  val isUrgent: Boolean,
)

class BusyModeFeature {
  private val items = mutableListOf<MissedInteractionItem>()

  fun pendingCount(): Int = items.size

  fun recordIncoming(
    sender: String,
    channel: String,
    summary: String,
    isUrgent: Boolean,
  ): Boolean {
    items.add(MissedInteractionItem(sender, channel, summary, isUrgent))
    return isUrgent // true হলে সাথে সাথে ইউজারকে জানানোর সংকেত দেবে
  }

  fun buildFreeTimeSummary(): String {
    if (items.isEmpty()) return "ব্যস্ত সময়ে কোনো নতুন কল বা মেসেজ জমা হয়নি।"
    val joined = items.joinToString(" | ") { "${it.sender} (${it.channel}): ${it.summary}" }
    items.clear()
    return joined
  }
}

// ৫. আলাদা ফিচার ৩: আউটগোয়িং কল ও মেসেজ প্রিপেয়ারার (কনফার্মেশন-রেডি)
data class OutgoingCommunicationDraft(
  val channel: String, // "CALL" বা "MESSAGE"
  val recipient: String,
  val messageBody: String,
)

class OutgoingCommFeature {
  fun prepareMessage(recipient: String, messageBody: String): OutgoingCommunicationDraft {
    return OutgoingCommunicationDraft("MESSAGE", recipient.trim(), messageBody.trim())
  }

  fun prepareCall(recipient: String): OutgoingCommunicationDraft {
    return OutgoingCommunicationDraft("CALL", recipient.trim(), "")
  }
}
