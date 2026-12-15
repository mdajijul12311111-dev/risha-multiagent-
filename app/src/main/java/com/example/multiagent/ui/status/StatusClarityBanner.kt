package com.example.multiagent.ui.status

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MicNone
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

enum class SystemHealthState {
  STANDBY_READY, // মাইক বন্ধ, কিন্তু ট্রিগার দিলে কাজ করতে প্রস্তুত
  LISTENING_ACTIVE, // মাইক চালু ও কথা শুনছে
  KILLED_STOPPED, // Kill Switch বা Stop দিয়ে ইচ্ছাকৃত থামানো
  PERMISSION_OR_SERVICE_MISSING, // সত্যিকারের ঘাটতি: Mic / Accessibility / Service বন্ধ
}

data class ClarityStatusUi(
  val state: SystemHealthState = SystemHealthState.STANDBY_READY,
  val badgeText: String = "Standby · Tap Listen",
  val explanationBn: String =
    "মাইক ঘুমিয়ে আছে (Mic Off until Trigger); Listen বা বাইরে ট্রিগার চাপলে শুনবে।",
  val outsideTriggerReady: Boolean = false,
  val missingIssueText: String? = null,
  val onFixIssueClick: (() -> Unit)? = null,
)

object StatusClarityMapper {
  fun resolve(
    hasMicPermission: Boolean,
    hasAccessibility: Boolean,
    outsideServiceRunning: Boolean,
    isListening: Boolean,
    isKilledBySwitch: Boolean,
  ): ClarityStatusUi {
    if (!hasMicPermission) {
      return ClarityStatusUi(
        state = SystemHealthState.PERMISSION_OR_SERVICE_MISSING,
        badgeText = "Mic Permission Missing",
        explanationBn = "মাইক্রোফোন অনুমতি বন্ধ থাকায় ভয়েস কমান্ড চালু করা যাচ্ছে না।",
        outsideTriggerReady = false,
        missingIssueText = "RECORD_AUDIO অনুমতি চালু করুন",
      )
    }

    if (isKilledBySwitch) {
      return ClarityStatusUi(
        state = SystemHealthState.KILLED_STOPPED,
        badgeText = "Stopped (Kill Switch)",
        explanationBn =
          "জরুরি স্টপ বা Kill Switch সক্রিয়; আবার শুনতে Listen বা Start ট্রিগার দিন।",
        outsideTriggerReady = outsideServiceRunning,
        missingIssueText = null,
      )
    }

    if (isListening) {
      return ClarityStatusUi(
        state = SystemHealthState.LISTENING_ACTIVE,
        badgeText = "Listening Now",
        explanationBn = "মাইক সক্রিয় আছে; স্পষ্ট করে একটি কমান্ড বলুন বা থামাতে Stop চাপুন।",
        outsideTriggerReady = outsideServiceRunning,
        missingIssueText = null,
      )
    }

    val softWarning =
      if (!hasAccessibility) {
        "Accessibility বন্ধ আছে (অ্যাপ খোলা কাজ করবে, স্ক্রিন ক্লিক/স্ক্রল বন্ধ থাকবে)"
      } else {
        null
      }

    return ClarityStatusUi(
      state = SystemHealthState.STANDBY_READY,
      badgeText = "Standby · Tap Listen",
      explanationBn =
        "Always-on Mic: OFF — ব্যাটারি ও প্রাইভেসি ঠিক রাখতে মাইক স্ট্যান্ডবাই আছে; ট্রিগার দিলে শুনবে।",
      outsideTriggerReady = outsideServiceRunning,
      missingIssueText = softWarning,
    )
  }
}

private data class ClarityBannerStyle(
  val background: Color,
  val border: Color,
  val contentColor: Color,
  val accent: Color,
  val icon: ImageVector,
)

@Composable
fun ClarityStatusBannerCard(
  ui: ClarityStatusUi,
  modifier: Modifier = Modifier,
) {
  val style =
    when (ui.state) {
      SystemHealthState.STANDBY_READY ->
        ClarityBannerStyle(
          background = MaterialTheme.colorScheme.primaryContainer,
          border = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
          accent = MaterialTheme.colorScheme.primary,
          icon = Icons.Filled.MicNone,
        )
      SystemHealthState.LISTENING_ACTIVE ->
        ClarityBannerStyle(
          background = MaterialTheme.colorScheme.surfaceVariant,
          border = MaterialTheme.colorScheme.tertiary,
          contentColor = MaterialTheme.colorScheme.onSurface,
          accent = MaterialTheme.colorScheme.tertiary,
          icon = Icons.Filled.MicNone,
        )
      SystemHealthState.KILLED_STOPPED ->
        ClarityBannerStyle(
          background = MaterialTheme.colorScheme.errorContainer,
          border = MaterialTheme.colorScheme.error,
          contentColor = MaterialTheme.colorScheme.onErrorContainer,
          accent = MaterialTheme.colorScheme.error,
          icon = Icons.Filled.StopCircle,
        )
      SystemHealthState.PERMISSION_OR_SERVICE_MISSING ->
        ClarityBannerStyle(
          background = MaterialTheme.colorScheme.secondaryContainer,
          border = MaterialTheme.colorScheme.secondary,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
          accent = MaterialTheme.colorScheme.secondary,
          icon = Icons.Filled.ErrorOutline,
        )
    }

  Surface(
    color = style.background,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, style.border),
    modifier = modifier.fillMaxWidth().testTag("clarity_status_banner"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = style.icon,
            contentDescription = null,
            tint = style.accent,
          )
          Text(
            text = ui.badgeText,
            fontWeight = FontWeight.Bold,
            color = style.contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Surface(
          color = MaterialTheme.colorScheme.surface,
          shape = RoundedCornerShape(999.dp),
        ) {
          Text(
            text = if (ui.outsideTriggerReady) "Outside Ready" else "Inside Only",
            color =
              if (ui.outsideTriggerReady) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      Text(
        text = ui.explanationBn,
        style = MaterialTheme.typography.bodySmall,
        color = style.contentColor,
      )

      if (!ui.missingIssueText.isNullOrBlank()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = ui.missingIssueText,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
          )
          if (ui.onFixIssueClick != null) {
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = ui.onFixIssueClick,
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = MaterialTheme.colorScheme.secondary,
                  contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
              modifier = Modifier.heightIn(min = 48.dp).testTag("clarity_fix_issue_button"),
            ) {
              Text("ঠিক করুন")
            }
          }
        }
      }
    }
  }
}
