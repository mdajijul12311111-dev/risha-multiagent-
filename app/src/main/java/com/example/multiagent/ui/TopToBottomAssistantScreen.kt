package com.example.multiagent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.multiagent.ui.buttons.ConfirmAndCancelRow
import com.example.multiagent.ui.buttons.KillSwitchControlButton
import com.example.multiagent.ui.buttons.ListenControlButton
import com.example.multiagent.ui.buttons.OverviewNavigationChipButton
import com.example.multiagent.ui.buttons.VoiceButtonUiState
import com.example.multiagent.ui.status.ClarityStatusBannerCard
import com.example.multiagent.ui.status.ClarityStatusUi

enum class ScreenModeBadge(val label: String) {
  IDLE("Idle"),
  LISTENING("Listening"),
  EXECUTING("Executing"),
  PAUSED("Paused"),
}

data class ShortActionEntry(
  val title: String,
  val detail: String,
)

@Composable
fun TopToBottomAssistantScreen(
  appTitle: String = "Risha & Rihad",
  modeBadge: ScreenModeBadge,
  characterLabel: String,
  characterActivityText: String,
  statusHintLine: String,
  liveTranscript: String,
  recentActions: List<ShortActionEntry>,
  missingPermissionText: String?,
  onFixPermissionClick: () -> Unit,
  onOpenHistoryClick: () -> Unit,
  onOpenSettingsClick: () -> Unit,
  onMicClick: () -> Unit,
  onKillSwitchClick: () -> Unit,
  voiceButtonState: VoiceButtonUiState =
    VoiceButtonUiState(
      canListen = modeBadge != ScreenModeBadge.PAUSED,
      isListening = modeBadge == ScreenModeBadge.LISTENING,
      isBusyExecuting = modeBadge == ScreenModeBadge.EXECUTING,
      hasActiveBackgroundOrAction =
        modeBadge == ScreenModeBadge.LISTENING || modeBadge == ScreenModeBadge.EXECUTING,
      isKilled = modeBadge == ScreenModeBadge.PAUSED,
      hasPermissionIssue = !missingPermissionText.isNullOrBlank(),
    ),
  onOpenOverviewClick: () -> Unit = onOpenSettingsClick,
  onConfirmPendingClick: () -> Unit = {},
  onCancelPendingClick: () -> Unit = {},
  clarityStatusUi: ClarityStatusUi? = null,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // ১. টপ বার: অ্যাপের নাম + মোড ব্যাজ + কুইক অ্যাক্সেস আইকন
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = appTitle,
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )

        val badgeBg =
          when (modeBadge) {
            ScreenModeBadge.IDLE -> MaterialTheme.colorScheme.surfaceVariant
            ScreenModeBadge.LISTENING -> MaterialTheme.colorScheme.tertiary
            ScreenModeBadge.EXECUTING -> MaterialTheme.colorScheme.primary
            ScreenModeBadge.PAUSED -> MaterialTheme.colorScheme.secondary
          }
        val badgeFg =
          when (modeBadge) {
            ScreenModeBadge.IDLE -> MaterialTheme.colorScheme.onSurface
            ScreenModeBadge.PAUSED -> MaterialTheme.colorScheme.onSecondary
            else -> MaterialTheme.colorScheme.onPrimary
          }

        Surface(
          color = badgeBg,
          shape = RoundedCornerShape(999.dp),
        ) {
          Text(
            text = modeBadge.label,
            color = badgeFg,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        IconButton(
          onClick = onOpenHistoryClick,
          modifier = Modifier.size(48.dp).testTag("top_open_history_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.History,
            contentDescription = "লগ ও হিস্ট্রি দেখুন",
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }
        IconButton(
          onClick = onOpenSettingsClick,
          modifier = Modifier.size(48.dp).testTag("top_open_settings_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = "সেটিংস খুলুন",
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }

    // ২. ক্যারেক্টার ও স্ট্যাটাস জোন (উপরের মাঝামাঝি)
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(
          modifier = Modifier.weight(1f).padding(end = 8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "$characterLabel • $characterActivityText",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = statusHintLine,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        OverviewNavigationChipButton(
          state = voiceButtonState,
          onOpenOverview = onOpenOverviewClick,
        )
      }
    }

    if (clarityStatusUi != null) {
      ClarityStatusBannerCard(ui = clarityStatusUi)
    }

    // ৩. কমান্ড ও অ্যাকশন লগ কার্ড (মাঝের অংশ: লাইভ ট্রান্সক্রিপ্ট + শেষ ৩টি কাজ)
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth().weight(1f),
    ) {
      Column(
        modifier = Modifier.fillMaxSize().padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "লাইভ কমান্ড",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = liveTranscript.ifBlank { "এখনো কোনো কথা শোনা যায়নি" },
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Text(
          text = "সাম্প্রতিক অ্যাকশন",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )

        recentActions.takeLast(3).reversed().forEach { entry ->
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = entry.title,
              style = MaterialTheme.typography.bodyMedium,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = entry.detail,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // ৪. পারমিশন অ্যালার্ট বার (শুধু clarityStatusUi না থাকলে ও প্রয়োজন হলে দেখা যাবে)
    if (clarityStatusUi == null && !missingPermissionText.isNullOrBlank()) {
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Warning,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
            )
            Text(
              text = missingPermissionText,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = onFixPermissionClick,
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
              ),
            modifier = Modifier.heightIn(min = 48.dp).testTag("fix_permission_button"),
          ) {
            Text("চালু করুন")
          }
        }
      }
    }

    // ৫. থাম্ব জোন / কন্ট্রোল বার (নিচের অংশ: কনফার্মেশন + ভয়েস বাটন ও Kill Switch)
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (voiceButtonState.hasPendingConfirm) {
        ConfirmAndCancelRow(
          state = voiceButtonState,
          onConfirmOnce = onConfirmPendingClick,
          onCancel = onCancelPendingClick,
        )
      }

      ListenControlButton(
        state = voiceButtonState,
        onToggleListen = onMicClick,
      )

      KillSwitchControlButton(
        state = voiceButtonState,
        onKillAll = onKillSwitchClick,
      )
    }
  }
}
