package com.example.multiagent.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
private fun rememberPulseAlpha(enabled: Boolean): Float {
  if (!enabled) return 0f
  val transition = rememberInfiniteTransition(label = "graphic_btn_pulse")
  val alpha by
    transition.animateFloat(
      initialValue = 0.25f,
      targetValue = 0.75f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1_100),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "graphic_btn_pulse_alpha",
    )
  return alpha
}

@Composable
fun GraphicActionButton(
  label: String,
  icon: ImageVector,
  primaryColor: Color,
  secondaryColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  isActive: Boolean = false,
  isDanger: Boolean = false,
  contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
  val pulse = rememberPulseAlpha(enabled = isActive && !isDanger)
  val borderColor by
    animateColorAsState(
      targetValue =
        when {
          isDanger -> MaterialTheme.colorScheme.error.copy(alpha = 0.9f)
          isActive -> primaryColor.copy(alpha = 0.95f)
          else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        },
      label = "graphic_btn_border",
    )
  val shape = RoundedCornerShape(18.dp)

  Surface(
    onClick = onClick,
    modifier =
      modifier.heightIn(min = 56.dp).drawBehind {
        if (pulse > 0f) {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors = listOf(primaryColor.copy(alpha = pulse * 0.45f), Color.Transparent),
                center = Offset(size.width * 0.5f, size.height * 0.5f),
                radius = size.maxDimension * 0.75f,
              )
          )
        }
      },
    shape = shape,
    color = Color.Transparent,
    border = BorderStroke(if (isDanger) 1.5.dp else 1.dp, borderColor),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(
            Brush.horizontalGradient(
              colors =
                listOf(
                  primaryColor.copy(alpha = 0.92f),
                  secondaryColor.copy(alpha = 0.88f),
                )
            )
          )
          .padding(horizontal = 14.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = contentColor,
        )
        Text(
          text = label,
          color = contentColor,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun AssistantControlBar(
  isListening: Boolean,
  hasPendingConfirmation: Boolean,
  onListenClick: () -> Unit,
  onConfirmClick: () -> Unit,
  onKillClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      GraphicActionButton(
        label = if (isListening) "শুনছে..." else "Listen",
        icon = Icons.Rounded.Mic,
        primaryColor = MaterialTheme.colorScheme.primary,
        secondaryColor = MaterialTheme.colorScheme.tertiary,
        isActive = isListening,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        onClick = onListenClick,
        modifier = Modifier.weight(1f).testTag("graphic_listen_button"),
      )
      if (hasPendingConfirmation) {
        GraphicActionButton(
          label = "Confirm",
          icon = Icons.Rounded.CheckCircle,
          primaryColor = MaterialTheme.colorScheme.tertiary,
          secondaryColor = MaterialTheme.colorScheme.primary,
          isActive = true,
          contentColor = MaterialTheme.colorScheme.onTertiary,
          onClick = onConfirmClick,
          modifier = Modifier.weight(1f).testTag("graphic_confirm_button"),
        )
      }
    }
    GraphicActionButton(
      label = "Kill Switch (সব বন্ধ)",
      icon = Icons.Rounded.StopCircle,
      primaryColor = MaterialTheme.colorScheme.error,
      secondaryColor = MaterialTheme.colorScheme.errorContainer,
      isDanger = true,
      contentColor = MaterialTheme.colorScheme.onError,
      onClick = onKillClick,
      modifier = Modifier.fillMaxWidth().testTag("graphic_kill_switch_button"),
    )
  }
}
