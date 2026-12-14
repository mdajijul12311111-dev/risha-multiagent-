package com.example.multiagent.character

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.theme.CharacterOutlineDark
import com.example.ui.theme.HumanoidFemaleHair
import com.example.ui.theme.HumanoidFemalePants
import com.example.ui.theme.HumanoidFemaleShirt
import com.example.ui.theme.HumanoidFemaleSkin
import com.example.ui.theme.HumanoidMaleHair
import com.example.ui.theme.HumanoidMalePants
import com.example.ui.theme.HumanoidMaleShirt
import com.example.ui.theme.HumanoidMaleSkin
import com.example.ui.theme.HumanoidMouthActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class VoiceGender(val label: String) {
  MALE("ছেলে ভয়েস"),
  FEMALE("মেয়ে ভয়েস"),
}

enum class CharacterActivity(val label: String) {
  IDLE("স্থির"),
  TALKING("কথা বলছে"),
  WALKING("ঘুরছে / হাঁটছে"),
  PLAYING("খেলছে"),
  EATING("খাচ্ছে"),
  FUN("মজা করছে"),
}

enum class RenderTier(val label: String, val detailStroke: Float, val animSpeedMs: Int) {
  ULTRA_4K("4K", detailStroke = 8f, animSpeedMs = 900),
  HIGH_2K("2K", detailStroke = 6.5f, animSpeedMs = 1150),
  LITE("Lite", detailStroke = 5f, animSpeedMs = 1500),
}

data class CharacterAppearance(
  val hairColor: Color,
  val shirtColor: Color,
  val pantsColor: Color,
  val skinColor: Color,
  val hasLongHairOrStyle: Boolean,
)

fun appearanceForGender(gender: VoiceGender): CharacterAppearance {
  return when (gender) {
    VoiceGender.MALE ->
      CharacterAppearance(
        hairColor = HumanoidMaleHair,
        shirtColor = HumanoidMaleShirt,
        pantsColor = HumanoidMalePants,
        skinColor = HumanoidMaleSkin,
        hasLongHairOrStyle = false,
      )
    VoiceGender.FEMALE ->
      CharacterAppearance(
        hairColor = HumanoidFemaleHair,
        shirtColor = HumanoidFemaleShirt,
        pantsColor = HumanoidFemalePants,
        skinColor = HumanoidFemaleSkin,
        hasLongHairOrStyle = true,
      )
  }
}

@Composable
fun HumanoidCharacterStage(
  gender: VoiceGender,
  activity: CharacterActivity,
  tier: RenderTier,
  modifier: Modifier = Modifier,
) {
  val appearance = remember(gender) { appearanceForGender(gender) }
  val infiniteTransition = rememberInfiniteTransition(label = "humanoid_motion")

  val phase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = tier.animSpeedMs, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "motion_phase",
    )

  val wave = sin(phase)
  val bobOffset =
    when (activity) {
      CharacterActivity.WALKING -> abs(wave) * -10f
      CharacterActivity.PLAYING,
      CharacterActivity.FUN -> wave * -14f
      CharacterActivity.TALKING -> wave * -4f
      CharacterActivity.EATING -> abs(wave) * -3f
      CharacterActivity.IDLE -> wave * -2f
    }

  val walkShiftX =
    when (activity) {
      CharacterActivity.WALKING -> wave * 28f
      CharacterActivity.FUN -> wave * 18f
      else -> 0f
    }

  val legSwing =
    when (activity) {
      CharacterActivity.WALKING -> wave * 26f
      CharacterActivity.PLAYING,
      CharacterActivity.FUN -> wave * 32f
      else -> wave * 4f
    }

  val armSwing =
    when (activity) {
      CharacterActivity.TALKING -> wave * 28f
      CharacterActivity.WALKING -> -wave * 22f
      CharacterActivity.PLAYING,
      CharacterActivity.FUN -> wave * 38f
      CharacterActivity.EATING -> if (wave > 0f) -34f else -10f
      CharacterActivity.IDLE -> wave * 6f
    }

  val stageLabel = "${gender.label} • ${activity.label} (${tier.label})"
  val floorLineColor = MaterialTheme.colorScheme.outline

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .height(250.dp)
        .semantics { contentDescription = stageLabel }
        .testTag("humanoid_character_stage"),
    shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = stageLabel,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
      )

      Canvas(modifier = Modifier.fillMaxWidth().weight(1f)) {
        val centerX = size.width / 2f + walkShiftX
        val baseY = size.height * 0.84f + bobOffset
        val strokeW = tier.detailStroke

        drawLine(
          color = floorLineColor,
          start = Offset(size.width * 0.12f, size.height * 0.88f),
          end = Offset(size.width * 0.88f, size.height * 0.88f),
          strokeWidth = 3f,
          cap = StrokeCap.Round,
        )

        val hipY = baseY - 56f
        val torsoTopY = hipY - 58f
        val neckY = torsoTopY - 12f
        val headCenterY = neckY - 24f

        if (appearance.hasLongHairOrStyle) {
          drawRoundRect(
            color = appearance.hairColor,
            topLeft = Offset(centerX - 26f, headCenterY - 18f),
            size = Size(52f, 62f),
            cornerRadius = CornerRadius(22f, 22f),
          )
        }

        val leftFootX = centerX - 14f + legSwing
        val rightFootX = centerX + 14f - legSwing
        val footY = size.height * 0.87f

        drawLine(
          color = appearance.pantsColor,
          start = Offset(centerX - 10f, hipY),
          end = Offset(leftFootX, footY),
          strokeWidth = strokeW * 1.4f,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = appearance.pantsColor,
          start = Offset(centerX + 10f, hipY),
          end = Offset(rightFootX, footY),
          strokeWidth = strokeW * 1.4f,
          cap = StrokeCap.Round,
        )

        drawRoundRect(
          color = appearance.shirtColor,
          topLeft = Offset(centerX - 22f, torsoTopY),
          size = Size(44f, hipY - torsoTopY + 6f),
          cornerRadius = CornerRadius(14f, 14f),
        )

        drawLine(
          color = appearance.skinColor,
          start = Offset(centerX, neckY + 4f),
          end = Offset(centerX, torsoTopY + 2f),
          strokeWidth = strokeW * 1.2f,
          cap = StrokeCap.Round,
        )

        val leftHandX = centerX - 36f + (armSwing * 0.6f)
        val leftHandY = torsoTopY + 34f + (armSwing * 0.5f)
        val rightHandX = centerX + 36f - (armSwing * 0.6f)
        val rightHandY =
          when (activity) {
            CharacterActivity.EATING -> headCenterY + 6f
            CharacterActivity.TALKING -> torsoTopY + 14f + (wave * 14f)
            else -> torsoTopY + 34f - (armSwing * 0.5f)
          }

        drawLine(
          color = appearance.skinColor,
          start = Offset(centerX - 22f, torsoTopY + 10f),
          end = Offset(leftHandX, leftHandY),
          strokeWidth = strokeW * 1.15f,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = appearance.skinColor,
          start = Offset(centerX + 22f, torsoTopY + 10f),
          end = Offset(rightHandX, rightHandY),
          strokeWidth = strokeW * 1.15f,
          cap = StrokeCap.Round,
        )

        drawCircle(
          color = appearance.skinColor,
          radius = 22f,
          center = Offset(centerX, headCenterY),
        )

        drawArc(
          color = appearance.hairColor,
          startAngle = 180f,
          sweepAngle = 180f,
          useCenter = true,
          topLeft = Offset(centerX - 22f, headCenterY - 22f),
          size = Size(44f, 26f),
        )

        val eyeOffsetY = headCenterY - 2f
        drawCircle(CharacterOutlineDark, radius = 2.6f, center = Offset(centerX - 7f, eyeOffsetY))
        drawCircle(CharacterOutlineDark, radius = 2.6f, center = Offset(centerX + 7f, eyeOffsetY))

        val mouthY = headCenterY + 9f
        if (
          activity == CharacterActivity.TALKING ||
            activity == CharacterActivity.FUN ||
            activity == CharacterActivity.EATING
        ) {
          val mouthRadius =
            if (activity == CharacterActivity.TALKING || activity == CharacterActivity.EATING) {
              3f + abs(wave) * 4f
            } else {
              4f
            }
          drawCircle(
            color = HumanoidMouthActive,
            radius = mouthRadius,
            center = Offset(centerX, mouthY),
          )
        } else {
          drawArc(
            color = CharacterOutlineDark,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(centerX - 7f, mouthY - 3f),
            size = Size(14f, 8f),
            style = Stroke(width = 2.4f, cap = StrokeCap.Round),
          )
        }
      }
    }
  }
}

@Composable
fun CharacterControlBar(
  gender: VoiceGender,
  activity: CharacterActivity,
  tier: RenderTier,
  onGenderChange: (VoiceGender) -> Unit,
  onActivityChange: (CharacterActivity) -> Unit,
  onTierChange: (RenderTier) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      VoiceGender.entries.forEach { g ->
        FilterChip(
          selected = gender == g,
          onClick = { onGenderChange(g) },
          label = { Text(text = g.label, maxLines = 1) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("character_gender_${g.name.lowercase()}"),
        )
      }
      RenderTier.entries.forEach { t ->
        FilterChip(
          selected = tier == t,
          onClick = { onTierChange(t) },
          label = { Text(text = t.label, maxLines = 1) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("character_tier_${t.name.lowercase()}"),
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      listOf(
        CharacterActivity.IDLE,
        CharacterActivity.WALKING,
        CharacterActivity.PLAYING,
        CharacterActivity.EATING,
        CharacterActivity.FUN,
        CharacterActivity.TALKING,
      ).forEach { act ->
        FilterChip(
          selected = activity == act,
          onClick = { onActivityChange(act) },
          label = { Text(text = act.label, maxLines = 1) },
          modifier =
            Modifier.heightIn(min = 48.dp).testTag("character_activity_${act.name.lowercase()}"),
        )
      }
    }
  }
}
