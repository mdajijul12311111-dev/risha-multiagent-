package com.example.multiagent

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CharacterKilledFace
import com.example.ui.theme.CharacterLockedFace
import com.example.ui.theme.CharacterOutlineDark
import com.example.ui.theme.CharacterOutlineError
import com.example.ui.theme.CharacterRomanticFace
import com.example.ui.theme.CharacterScoutFace
import com.example.ui.theme.CharacterStrategistFace
import com.example.ui.theme.CharacterVillainFace

@Composable
fun CartoonAgentCharacter(
  persona: AgentPersona,
  isAuthenticated: Boolean,
  killSwitchActive: Boolean,
  isSpeaking: Boolean,
  isBusy: Boolean,
  modifier: Modifier = Modifier,
) {
  val activeMotion = isSpeaking || isBusy
  val transition = rememberInfiniteTransition(label = "cartoonMotion")

  val bounceOffsetY by
    transition.animateFloat(
      initialValue = 0f,
      targetValue =
        when {
          killSwitchActive -> 0f
          persona == AgentPersona.ENERGETIC_SCOUT -> -8f
          activeMotion -> -6f
          else -> -2f
        },
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis =
                when (persona) {
                  AgentPersona.ENERGETIC_SCOUT -> 360
                  AgentPersona.VILLAIN -> 780
                  else -> 580
                },
              easing = FastOutSlowInEasing,
            ),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "bounceY",
    )

  val eyeOpenFactor by
    transition.animateFloat(
      initialValue = 1f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation =
            keyframes {
              durationMillis = 3200
              1f at 0
              1f at 2950
              0.08f at 3060
              1f at 3200
            },
          repeatMode = RepeatMode.Restart,
        ),
      label = "blink",
    )

  val mouthOpenFactor by
    transition.animateFloat(
      initialValue = 0.25f,
      targetValue = if (activeMotion && !killSwitchActive) 1.0f else 0.25f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 260, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "mouth",
    )

  val faceColor by
    animateColorAsState(
      targetValue =
        when {
          killSwitchActive -> CharacterKilledFace
          !isAuthenticated -> CharacterLockedFace
          persona == AgentPersona.VILLAIN -> CharacterVillainFace
          persona == AgentPersona.CUTE_ROMANTIC -> CharacterRomanticFace
          persona == AgentPersona.ENERGETIC_SCOUT -> CharacterScoutFace
          else -> CharacterStrategistFace
        },
      label = "faceColor",
    )

  val outlineColor by
    animateColorAsState(
      targetValue = if (killSwitchActive) CharacterOutlineError else CharacterOutlineDark,
      label = "outlineColor",
    )

  val headScale by
    animateFloatAsState(
      targetValue = if (killSwitchActive) 0.94f else 1.0f,
      label = "headScale",
    )

  val accessibilityLabel = "${persona.displayName} avatar"

  Canvas(
    modifier =
      modifier
        .size(84.dp)
        .semantics { contentDescription = accessibilityLabel }
        .testTag("cartoon_agent_character")
  ) {
    val w = size.width
    val h = size.height
    val cx = w / 2f
    val cy = (h / 2f) + bounceOffsetY
    val radius = (minOf(w, h) * 0.42f) * headScale

    drawCircle(
      color = faceColor,
      radius = radius,
      center = Offset(cx, cy),
    )
    drawCircle(
      color = outlineColor,
      radius = radius,
      center = Offset(cx, cy),
      style = Stroke(width = 3.dp.toPx()),
    )

    val eyeOffsetX = radius * 0.36f
    val eyeY = cy - radius * 0.14f
    val eyeRadius = radius * 0.12f

    if (killSwitchActive) {
      val s = eyeRadius * 0.9f
      listOf(cx - eyeOffsetX, cx + eyeOffsetX).forEach { ex ->
        drawLine(
          color = outlineColor,
          start = Offset(ex - s, eyeY - s),
          end = Offset(ex + s, eyeY + s),
          strokeWidth = 2.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawLine(
          color = outlineColor,
          start = Offset(ex + s, eyeY - s),
          end = Offset(ex - s, eyeY + s),
          strokeWidth = 2.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
    } else {
      val currentEyeH = (eyeRadius * 2f * eyeOpenFactor).coerceAtLeast(2.dp.toPx())
      listOf(cx - eyeOffsetX, cx + eyeOffsetX).forEach { ex ->
        drawOval(
          color = outlineColor,
          topLeft = Offset(ex - eyeRadius, eyeY - currentEyeH / 2f),
          size = Size(eyeRadius * 2f, currentEyeH),
        )
      }
    }

    val browY = eyeY - eyeRadius * 1.45f
    when (persona) {
      AgentPersona.VILLAIN -> {
        drawLine(
          color = outlineColor,
          start = Offset(cx - eyeOffsetX * 1.35f, browY - 4.dp.toPx()),
          end = Offset(cx - eyeOffsetX * 0.55f, browY + 4.dp.toPx()),
          strokeWidth = 2.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawLine(
          color = outlineColor,
          start = Offset(cx + eyeOffsetX * 1.35f, browY - 4.dp.toPx()),
          end = Offset(cx + eyeOffsetX * 0.55f, browY + 4.dp.toPx()),
          strokeWidth = 2.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
      AgentPersona.ENERGETIC_SCOUT -> {
        drawLine(
          color = outlineColor,
          start = Offset(cx - eyeOffsetX * 1.3f, browY + 2.dp.toPx()),
          end = Offset(cx - eyeOffsetX * 0.55f, browY - 5.dp.toPx()),
          strokeWidth = 2.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawLine(
          color = outlineColor,
          start = Offset(cx + eyeOffsetX * 1.3f, browY + 2.dp.toPx()),
          end = Offset(cx + eyeOffsetX * 0.55f, browY - 5.dp.toPx()),
          strokeWidth = 2.5.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
      else -> {
        drawLine(
          color = outlineColor,
          start = Offset(cx - eyeOffsetX * 1.25f, browY),
          end = Offset(cx - eyeOffsetX * 0.65f, browY),
          strokeWidth = 2.2.dp.toPx(),
          cap = StrokeCap.Round,
        )
        drawLine(
          color = outlineColor,
          start = Offset(cx + eyeOffsetX * 0.65f, browY),
          end = Offset(cx + eyeOffsetX * 1.25f, browY),
          strokeWidth = 2.2.dp.toPx(),
          cap = StrokeCap.Round,
        )
      }
    }

    val mouthY = cy + radius * 0.34f
    val mouthWidth = radius * 0.55f
    val mouthHeight = (radius * 0.28f * mouthOpenFactor).coerceAtLeast(2.dp.toPx())

    if (killSwitchActive) {
      drawLine(
        color = outlineColor,
        start = Offset(cx - mouthWidth * 0.6f, mouthY + 2.dp.toPx()),
        end = Offset(cx + mouthWidth * 0.6f, mouthY + 2.dp.toPx()),
        strokeWidth = 2.5.dp.toPx(),
        cap = StrokeCap.Round,
      )
    } else {
      drawArc(
        color = outlineColor,
        startAngle = 15f,
        sweepAngle = 150f,
        useCenter = false,
        topLeft = Offset(cx - mouthWidth / 2f, mouthY - mouthHeight / 2f),
        size = Size(mouthWidth, mouthHeight),
        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
      )
    }
  }
}
