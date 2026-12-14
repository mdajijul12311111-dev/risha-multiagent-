package com.example.multiagent

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

enum class AiVisualState(val label: String) {
  IDLE("প্রস্তুত"),
  LISTENING("শুনছে..."),
  THINKING("প্রসেস করছে..."),
  SPEAKING("কথা বলছে..."),
  LOCKED("লকড"),
  KILLED("কিল সুইচ সক্রিয়"),
}

@Composable
fun AiStatusOrb(
  state: AiVisualState,
  modifier: Modifier = Modifier,
) {
  val isActiveLoop =
    state == AiVisualState.LISTENING ||
      state == AiVisualState.THINKING ||
      state == AiVisualState.SPEAKING

  val infiniteTransition = rememberInfiniteTransition(label = "aiOrbLoop")

  val pulseScale by
    infiniteTransition.animateFloat(
      initialValue = 1.0f,
      targetValue = if (isActiveLoop) 1.14f else 1.0f,
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis = if (state == AiVisualState.SPEAKING) 380 else 650,
              easing = FastOutSlowInEasing,
            ),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "pulseScale",
    )

  val ringRotation by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = if (state == AiVisualState.THINKING) 360f else 0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "ringRotation",
    )

  val staticScale by
    animateFloatAsState(
      targetValue =
        when (state) {
          AiVisualState.KILLED -> 0.92f
          AiVisualState.LOCKED -> 0.96f
          else -> 1.0f
        },
      label = "staticScale",
    )

  val containerColor: Color by
    animateColorAsState(
      targetValue =
        when (state) {
          AiVisualState.KILLED -> MaterialTheme.colorScheme.errorContainer
          AiVisualState.LOCKED -> MaterialTheme.colorScheme.secondaryContainer
          AiVisualState.LISTENING -> MaterialTheme.colorScheme.tertiaryContainer
          AiVisualState.THINKING -> MaterialTheme.colorScheme.primaryContainer
          AiVisualState.SPEAKING -> MaterialTheme.colorScheme.primaryContainer
          AiVisualState.IDLE -> MaterialTheme.colorScheme.surfaceVariant
        },
      label = "containerColor",
    )

  val borderColor: Color by
    animateColorAsState(
      targetValue =
        when (state) {
          AiVisualState.KILLED -> MaterialTheme.colorScheme.error
          AiVisualState.LISTENING -> MaterialTheme.colorScheme.tertiary
          AiVisualState.THINKING -> MaterialTheme.colorScheme.primary
          AiVisualState.SPEAKING -> MaterialTheme.colorScheme.primary
          else -> MaterialTheme.colorScheme.outlineVariant
        },
      label = "borderColor",
    )

  Box(
    modifier =
      modifier
        .size(64.dp)
        .scale(staticScale)
        .rotate(ringRotation)
        .scale(pulseScale)
        .clip(CircleShape)
        .background(containerColor)
        .border(width = 2.dp, color = borderColor, shape = CircleShape)
        .testTag("ai_status_orb"),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = Icons.Rounded.SmartToy,
      contentDescription = state.label,
      modifier = Modifier.size(34.dp),
      tint =
        if (state == AiVisualState.KILLED) {
          MaterialTheme.colorScheme.error
        } else {
          MaterialTheme.colorScheme.primary
        },
    )
  }
}
