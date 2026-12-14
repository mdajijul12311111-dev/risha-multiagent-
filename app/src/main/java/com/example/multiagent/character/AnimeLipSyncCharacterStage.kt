package com.example.multiagent.character

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AnimeEyePupilDark
import com.example.ui.theme.AnimeFemaleAccent
import com.example.ui.theme.AnimeFemaleStageBg
import com.example.ui.theme.AnimeMaleAccent
import com.example.ui.theme.AnimeMaleStageBg
import com.example.ui.theme.AnimeMouthClosedRed
import com.example.ui.theme.AnimeMouthOpenRed
import com.example.ui.theme.SlateTextPrimary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

internal fun computeLipSyncMouthOpenness(isSpeaking: Boolean, waveRadians: Float): Float {
  return if (isSpeaking) {
    abs(sin(waveRadians)).coerceIn(0.15f, 1.0f)
  } else {
    0f
  }
}

@Composable
fun AnimeLipSyncCharacterStage(
  gender: VoiceGender,
  activity: CharacterActivity,
  tier: RenderTier,
  isSpeaking: Boolean,
  modifier: Modifier = Modifier,
) {
  val appearance = remember(gender) { appearanceForGender(gender) }
  val transition = rememberInfiniteTransition(label = "lip_and_body_motion")

  // কথা বলার সময় দ্রুত মুখ নাড়ার ছন্দ
  val speechWave by
    transition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis = if (isSpeaking) 260 else tier.animSpeedMs,
              easing = LinearEasing,
            ),
          repeatMode = RepeatMode.Restart,
        ),
      label = "speech_wave",
    )

  val mouthOpenness = computeLipSyncMouthOpenness(isSpeaking = isSpeaking, waveRadians = speechWave)

  val bodyBob =
    when {
      isSpeaking -> abs(sin(speechWave)) * -4f
      activity == CharacterActivity.WALKING -> abs(sin(speechWave)) * -9f
      activity == CharacterActivity.PLAYING || activity == CharacterActivity.FUN ->
        sin(speechWave) * -12f
      activity == CharacterActivity.EATING -> abs(sin(speechWave)) * -3f
      else -> sin(speechWave) * -2f
    }

  val bgColor =
    when (gender) {
      VoiceGender.FEMALE -> AnimeFemaleStageBg
      VoiceGender.MALE -> AnimeMaleStageBg
    }

  val accentColor =
    when (gender) {
      VoiceGender.FEMALE -> AnimeFemaleAccent
      VoiceGender.MALE -> AnimeMaleAccent
    }

  val identity = remember(gender) { CharacterIdentity.fromGender(gender) }
  val stageLabel =
    "${identity.banglaName} (${gender.label}) • ${if (isSpeaking) "কথা বলছে (মুখ নড়ছে)" else activity.label} • ${tier.label}"

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .height(235.dp)
        .semantics { contentDescription = stageLabel }
        .testTag("anime_lipsync_character_stage"),
    shape = RoundedCornerShape(20.dp),
    color = bgColor,
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stageLabel,
        color = SlateTextPrimary,
        style = MaterialTheme.typography.labelMedium,
      )

      Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
        val cx = size.width / 2f
        val baseY = size.height * 0.88f + bodyBob
        val stroke = tier.detailStroke

        // ব্যাকগ্রাউন্ড রিং / অরা (কোয়ালিটি অনুযায়ী)
        if (tier != RenderTier.LITE) {
          drawCircle(
            color = accentColor.copy(alpha = if (tier == RenderTier.ULTRA_4K) 0.18f else 0.11f),
            radius = size.minDimension * 0.36f,
            center = Offset(cx, size.height * 0.50f),
          )
        }

        val hipY = baseY - 52f
        val shoulderY = hipY - 54f
        val neckY = shoulderY - 12f
        val headY = neckY - 26f

        // মেয়ে ক্যারেক্টারের লম্বা চুলের ফ্লো
        if (gender == VoiceGender.FEMALE) {
          drawRoundRect(
            color = appearance.hairColor,
            topLeft = Offset(cx - 32f, headY - 18f),
            size = Size(64f, 76f),
            cornerRadius = CornerRadius(26f, 26f),
          )
        }

        // পা ও প্যান্ট
        val legOffset =
          if (activity == CharacterActivity.WALKING || activity == CharacterActivity.PLAYING) {
            sin(speechWave) * 20f
          } else {
            0f
          }

        drawLine(
          color = appearance.pantsColor,
          start = Offset(cx - 11f, hipY),
          end = Offset(cx - 13f + legOffset, size.height * 0.92f),
          strokeWidth = stroke * 1.4f,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = appearance.pantsColor,
          start = Offset(cx + 11f, hipY),
          end = Offset(cx + 13f - legOffset, size.height * 0.92f),
          strokeWidth = stroke * 1.4f,
          cap = StrokeCap.Round,
        )

        // শরীর ও কাপড়
        drawRoundRect(
          color = appearance.shirtColor,
          topLeft = Offset(cx - 24f, shoulderY),
          size = Size(48f, hipY - shoulderY + 6f),
          cornerRadius = CornerRadius(14f, 14f),
        )

        // হাত ও কথা বলার/অ্যাকশনের ভঙ্গি
        val handLift =
          when {
            isSpeaking -> sin(speechWave) * 16f
            activity == CharacterActivity.EATING -> -28f
            activity == CharacterActivity.PLAYING || activity == CharacterActivity.FUN ->
              sin(speechWave) * 26f
            else -> sin(speechWave) * 5f
          }

        drawLine(
          color = appearance.skinColor,
          start = Offset(cx - 24f, shoulderY + 10f),
          end = Offset(cx - 38f, shoulderY + 34f + handLift),
          strokeWidth = stroke * 1.1f,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = appearance.skinColor,
          start = Offset(cx + 24f, shoulderY + 10f),
          end = Offset(cx + 38f, shoulderY + 34f - handLift),
          strokeWidth = stroke * 1.1f,
          cap = StrokeCap.Round,
        )

        // গলা ও মাথা
        drawLine(
          color = appearance.skinColor,
          start = Offset(cx, neckY + 4f),
          end = Offset(cx, shoulderY + 2f),
          strokeWidth = stroke * 1.15f,
          cap = StrokeCap.Round,
        )

        drawCircle(
          color = appearance.skinColor,
          radius = 25f,
          center = Offset(cx, headY),
        )

        // অ্যানিমে-স্টাইল বড় চোখ ও হাইলাইট
        val eyeY = headY - 2f
        listOf(cx - 9f, cx + 9f).forEach { ex ->
          drawCircle(Color.White, radius = 6.2f, center = Offset(ex, eyeY))
          drawCircle(accentColor, radius = 4.2f, center = Offset(ex, eyeY))
          drawCircle(AnimeEyePupilDark, radius = 2.2f, center = Offset(ex, eyeY))
          drawCircle(Color.White, radius = 1.4f, center = Offset(ex - 1.5f, eyeY - 1.8f))
        }

        // সামনের চুল / ফ্রিন্জ
        drawArc(
          color = appearance.hairColor,
          startAngle = 185f,
          sweepAngle = 170f,
          useCenter = true,
          topLeft = Offset(cx - 26f, headY - 26f),
          size = Size(52f, 26f),
          style =
            if (gender == VoiceGender.MALE) {
              Fill
            } else {
              Stroke(width = 9f, cap = StrokeCap.Round)
            },
        )

        // মুখ: কথা বলার সাথে সাথে ঠোঁট/মুখ খোলা-বন্ধ হবে
        val mouthY = headY + 11f
        if (isSpeaking && mouthOpenness > 0.16f) {
          val mouthW = 7f + mouthOpenness * 7f
          val mouthH = 3f + mouthOpenness * 8f
          drawOval(
            color = AnimeMouthOpenRed,
            topLeft = Offset(cx - mouthW / 2f, mouthY - mouthH / 2f),
            size = Size(mouthW, mouthH),
          )
        } else {
          drawLine(
            color = AnimeMouthClosedRed,
            start = Offset(cx - 5f, mouthY),
            end = Offset(cx + 5f, mouthY),
            strokeWidth = 2.4f,
            cap = StrokeCap.Round,
          )
        }
      }
    }
  }
}
