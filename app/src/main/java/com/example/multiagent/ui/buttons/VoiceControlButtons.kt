package com.example.multiagent.ui.buttons

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class VoiceButtonUiState(
  val canListen: Boolean,
  val disabledReason: String? = null,
  val isListening: Boolean = false,
  val isBusyExecuting: Boolean = false,
  val hasActiveBackgroundOrAction: Boolean = false,
  val isKilled: Boolean = false,
  val hasPendingConfirm: Boolean = false,
  val isConfirmSubmitting: Boolean = false,
  val isOutsideControlActive: Boolean = false,
  val hasPermissionIssue: Boolean = false,
)

@Composable
fun ListenControlButton(
  state: VoiceButtonUiState,
  onToggleListen: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val view = LocalView.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val enabled = state.canListen && !state.isBusyExecuting && !state.isKilled
  val containerColor =
    when {
      !enabled -> MaterialTheme.colorScheme.surfaceVariant
      isPressed -> MaterialTheme.colorScheme.primaryContainer
      state.isListening -> MaterialTheme.colorScheme.tertiary
      else -> MaterialTheme.colorScheme.primary
    }
  val contentColor =
    when {
      !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
      isPressed -> MaterialTheme.colorScheme.onPrimaryContainer
      else -> MaterialTheme.colorScheme.onPrimary
    }

  val mainLabel =
    when {
      !state.canListen -> "Listen (বন্ধ)"
      state.isKilled -> "Listen (Kill চালু)"
      state.isBusyExecuting -> "কাজ চলছে..."
      state.isListening -> "Listening..."
      else -> "Listen"
    }
  val subHint = if (!enabled) state.disabledReason ?: "এখন অনুপযোগী" else null

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Button(
      onClick = {
        if (!enabled) return@Button
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        onToggleListen()
      },
      enabled = enabled,
      interactionSource = interactionSource,
      shape = RoundedCornerShape(18.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = containerColor,
          contentColor = contentColor,
          disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
          disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
      modifier =
        Modifier.fillMaxWidth()
          .height(if (isPressed) 62.dp else 64.dp)
          .testTag("listen_control_button")
          .semantics {
            contentDescription = "$mainLabel${subHint?.let { ", কারণ: $it" } ?: ""}"
          },
    ) {
      Icon(Icons.Filled.Mic, contentDescription = null)
      Spacer(Modifier.width(8.dp))
      Text(text = mainLabel, fontWeight = FontWeight.Bold)
    }
    if (subHint != null) {
      Text(
        text = "কারণ: $subHint",
        color = MaterialTheme.colorScheme.secondary,
        style = MaterialTheme.typography.labelMedium,
      )
    }
  }
}

@Composable
fun KillSwitchControlButton(
  state: VoiceButtonUiState,
  onKillAll: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val view = LocalView.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val isUrgentActive =
    state.isListening || state.isBusyExecuting || state.hasActiveBackgroundOrAction
  val containerColor =
    when {
      isPressed || isUrgentActive -> MaterialTheme.colorScheme.error
      else -> MaterialTheme.colorScheme.errorContainer
    }
  val contentColor =
    when {
      isUrgentActive || isPressed -> MaterialTheme.colorScheme.onError
      else -> MaterialTheme.colorScheme.onErrorContainer
    }
  val label =
    when {
      state.isKilled -> "STOPPED / KILLED"
      isUrgentActive -> "STOP / KILL"
      else -> "Kill Switch"
    }

  Button(
    onClick = {
      view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
      onKillAll()
    },
    interactionSource = interactionSource,
    shape = RoundedCornerShape(16.dp),
    colors =
      ButtonDefaults.buttonColors(
        containerColor = containerColor,
        contentColor = contentColor,
      ),
    modifier =
      modifier
        .fillMaxWidth()
        .height(54.dp)
        .testTag("kill_switch_control_button")
        .semantics { contentDescription = "$label, জরুরি থামানোর বাটন" },
  ) {
    Icon(Icons.Filled.Stop, contentDescription = null)
    Spacer(Modifier.width(8.dp))
    Text(text = label, fontWeight = FontWeight.ExtraBold)
  }
}

@Composable
fun ConfirmAndCancelRow(
  state: VoiceButtonUiState,
  onConfirmOnce: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val view = LocalView.current
  val confirmInteraction = remember { MutableInteractionSource() }
  val isConfirmPressed by confirmInteraction.collectIsPressedAsState()

  // ডাবল-ট্যাপ প্রতিরোধের জন্য অভ্যন্তরীণ লক
  var localLock by remember { mutableStateOf(false) }
  LaunchedEffect(state.hasPendingConfirm, state.isConfirmSubmitting) {
    if (!state.hasPendingConfirm && !state.isConfirmSubmitting) {
      localLock = false
    }
  }

  val confirmEnabled =
    state.hasPendingConfirm && !state.isConfirmSubmitting && !localLock && !state.isKilled
  val confirmColor =
    when {
      !confirmEnabled -> MaterialTheme.colorScheme.surfaceVariant
      isConfirmPressed -> MaterialTheme.colorScheme.primaryContainer
      else -> MaterialTheme.colorScheme.tertiary
    }
  val confirmContentColor =
    when {
      !confirmEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
      isConfirmPressed -> MaterialTheme.colorScheme.onPrimaryContainer
      else -> MaterialTheme.colorScheme.onPrimary
    }

  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    // সেফ ডিফল্ট: Cancel আউটলাইন/নিরপেক্ষ স্টাইলে আলাদা রাখা হয়েছে
    OutlinedButton(
      onClick = {
        localLock = false
        onCancel()
      },
      shape = RoundedCornerShape(14.dp),
      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
      colors =
        ButtonDefaults.outlinedButtonColors(
          contentColor = MaterialTheme.colorScheme.onSurface
        ),
      modifier =
        Modifier.weight(1f)
          .height(52.dp)
          .testTag("confirm_row_cancel_button")
          .semantics { contentDescription = "বাতিল করুন, নিরাপদ বিকল্প" },
    ) {
      Text("Cancel", fontWeight = FontWeight.SemiBold)
    }

    Button(
      onClick = {
        if (!confirmEnabled) return@Button
        localLock = true
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        onConfirmOnce()
      },
      enabled = confirmEnabled,
      interactionSource = confirmInteraction,
      shape = RoundedCornerShape(14.dp),
      colors =
        ButtonDefaults.buttonColors(
          containerColor = confirmColor,
          contentColor = confirmContentColor,
          disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
          disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
      modifier =
        Modifier.weight(1f)
          .height(52.dp)
          .testTag("confirm_row_confirm_button")
          .semantics {
            contentDescription =
              if (state.isConfirmSubmitting || localLock) {
                "Executing, অনুমোদন প্রক্রিয়া চলছে"
              } else {
                "Confirm, ঝুঁকিপূর্ণ কাজ নিশ্চিত করুন"
              }
          },
    ) {
      Icon(Icons.Filled.CheckCircle, contentDescription = null)
      Spacer(Modifier.width(6.dp))
      Text(
        text = if (state.isConfirmSubmitting || localLock) "Executing..." else "Confirm",
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
fun OverviewNavigationChipButton(
  state: VoiceButtonUiState,
  onOpenOverview: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val statusBadge =
    when {
      state.hasPermissionIssue -> "Alert"
      state.isOutsideControlActive -> "Outside ON"
      else -> null
    }
  val borderColor =
    when {
      state.hasPermissionIssue -> MaterialTheme.colorScheme.secondary
      state.isOutsideControlActive -> MaterialTheme.colorScheme.primary
      else -> MaterialTheme.colorScheme.outline
    }

  OutlinedButton(
    onClick = onOpenOverview,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, borderColor),
    colors =
      ButtonDefaults.outlinedButtonColors(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
      ),
    modifier =
      modifier
        .heightIn(min = 48.dp)
        .testTag("overview_navigation_chip_button")
        .semantics {
          contentDescription = "Overview, সার্বিক অবস্থা${statusBadge?.let { ", $it" } ?: ""}"
        },
  ) {
    Icon(Icons.Filled.Dashboard, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(6.dp))
    Text("Overview", maxLines = 1)
    if (statusBadge != null) {
      Spacer(Modifier.width(6.dp))
      Surface(
        color = borderColor.copy(alpha = 0.22f),
        shape = RoundedCornerShape(8.dp),
      ) {
        Text(
          text = statusBadge,
          color = borderColor,
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
    }
  }
}
