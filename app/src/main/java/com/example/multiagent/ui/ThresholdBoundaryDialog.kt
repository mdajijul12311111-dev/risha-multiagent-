package com.example.multiagent.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.multiagent.settings.AppPreferences
import com.example.multiagent.voice.ActionRisk
import com.example.multiagent.voice.ExecutionOutcome
import com.example.multiagent.voice.SecurityThresholds
import kotlin.math.roundToInt

data class RiskOutcomePreview(
  val risk: ActionRisk,
  val labelBn: String,
  val outcome: ExecutionOutcome,
  val outcomeLabelBn: String,
)

object ThresholdBoundarySimulator {
  fun snapPercent(value: Float, min: Float, max: Float): Float {
    val pct = (value * 100f).roundToInt() / 100f
    return pct.coerceIn(min, max)
  }

  fun evaluateRiskOutcome(
    similarityScore: Float,
    risk: ActionRisk,
    mediumTrust: Float,
    highTrust: Float,
  ): ExecutionOutcome {
    if (!similarityScore.isFinite() || similarityScore < mediumTrust) {
      return ExecutionOutcome.BLOCKED_UNVERIFIED
    }
    if (risk == ActionRisk.HIGH) {
      return ExecutionOutcome.PENDING_CONFIRMATION
    }
    if (risk == ActionRisk.MEDIUM && similarityScore < highTrust) {
      return ExecutionOutcome.PENDING_CONFIRMATION
    }
    return ExecutionOutcome.EXECUTED
  }

  fun evaluateAll(
    similarityScore: Float,
    mediumTrust: Float,
    highTrust: Float,
  ): List<RiskOutcomePreview> {
    val normalized = SecurityThresholds.normalize(mediumTrust, highTrust)
    return listOf(
      ActionRisk.LOW to "LOW (সাধারণ)",
      ActionRisk.MEDIUM to "MEDIUM (ড্রাফট/নোট)",
      ActionRisk.HIGH to "HIGH (কল/সেটিংস)",
    ).map { (risk, label) ->
      val outcome =
        evaluateRiskOutcome(
          similarityScore = similarityScore,
          risk = risk,
          mediumTrust = normalized.mediumTrust,
          highTrust = normalized.highTrust,
        )
      val outcomeLabel =
        when (outcome) {
          ExecutionOutcome.EXECUTED -> "সরাসরি চলবে"
          ExecutionOutcome.PENDING_CONFIRMATION -> "কনফার্মেশন চাইবে"
          ExecutionOutcome.BLOCKED_UNVERIFIED -> "ব্লকড"
          ExecutionOutcome.BLOCKED_BY_MODE -> "মোডে বন্ধ"
        }
      RiskOutcomePreview(
        risk = risk,
        labelBn = label,
        outcome = outcome,
        outcomeLabelBn = outcomeLabel,
      )
    }
  }
}

@Composable
fun ThresholdBoundaryDialog(
  initialMediumTrust: Float,
  initialHighTrust: Float,
  onDismiss: () -> Unit,
  onApply: (mediumTrust: Float, highTrust: Float) -> Unit,
  initialSimilarityScore: Float = 0.78f,
) {
  val initialNorm =
    remember(initialMediumTrust, initialHighTrust) {
      SecurityThresholds.normalize(initialMediumTrust, initialHighTrust)
    }
  var mediumTrust by remember(initialNorm) { mutableFloatStateOf(initialNorm.mediumTrust) }
  var highTrust by remember(initialNorm) { mutableFloatStateOf(initialNorm.highTrust) }
  var simulatedScore by remember(initialSimilarityScore) {
    mutableFloatStateOf(ThresholdBoundarySimulator.snapPercent(initialSimilarityScore, 0f, 1f))
  }

  val validationError = PersonaSettingsValidator.validateThresholds(mediumTrust, highTrust)
  val previews =
    remember(simulatedScore, mediumTrust, highTrust) {
      ThresholdBoundarySimulator.evaluateAll(simulatedScore, mediumTrust, highTrust)
    }

  val blockedColor = MaterialTheme.colorScheme.error
  val confirmColor = MaterialTheme.colorScheme.secondary
  val trustedColor = MaterialTheme.colorScheme.tertiary
  val markerColor = MaterialTheme.colorScheme.onSurface
  val trackBg = MaterialTheme.colorScheme.surfaceVariant

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
      tonalElevation = 6.dp,
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 24.dp)
          .testTag("threshold_boundary_dialog"),
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Tune,
            contentDescription = "থ্রেশহোল্ড টিউনার",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Similarity ও Risk থ্রেশহোল্ড টিউনার",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "রিয়েল-টাইমে ১% ধাপে সীমা ও সিমুলেটেড স্কোর পরীক্ষা করুন।",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Real-time visual boundary bar
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "ব্লকড: 0–${(mediumTrust * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = blockedColor,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "কনফার্ম: ${(mediumTrust * 100).roundToInt()}–${(highTrust * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelSmall,
                color = confirmColor,
                fontWeight = FontWeight.SemiBold,
              )
              Text(
                text = "ট্রাস্টেড: ${(highTrust * 100).roundToInt()}–100%",
                style = MaterialTheme.typography.labelSmall,
                color = trustedColor,
                fontWeight = FontWeight.SemiBold,
              )
            }
            Canvas(
              modifier =
                Modifier.fillMaxWidth()
                  .height(22.dp)
                  .testTag("threshold_dialog_spectrum_canvas")
            ) {
              val w = size.width
              val h = size.height
              val barY = h * 0.25f
              val barH = h * 0.5f
              val medX = (mediumTrust.coerceIn(0f, 1f)) * w
              val highX = (highTrust.coerceIn(0f, 1f)) * w
              val simX = (simulatedScore.coerceIn(0f, 1f)) * w

              drawRoundRect(
                color = trackBg,
                topLeft = Offset(0f, barY),
                size = Size(w, barH),
                cornerRadius = CornerRadius(barH / 2f, barH / 2f),
              )
              drawRect(
                color = blockedColor.copy(alpha = 0.78f),
                topLeft = Offset(0f, barY),
                size = Size(medX, barH),
              )
              drawRect(
                color = confirmColor.copy(alpha = 0.80f),
                topLeft = Offset(medX, barY),
                size = Size((highX - medX).coerceAtLeast(0f), barH),
              )
              drawRect(
                color = trustedColor.copy(alpha = 0.85f),
                topLeft = Offset(highX, barY),
                size = Size((w - highX).coerceAtLeast(0f), barH),
              )
              // Threshold boundary ticks
              drawLine(
                color = markerColor,
                start = Offset(medX, barY - 4f),
                end = Offset(medX, barY + barH + 4f),
                strokeWidth = 3f,
              )
              drawLine(
                color = markerColor,
                start = Offset(highX, barY - 4f),
                end = Offset(highX, barY + barH + 4f),
                strokeWidth = 3f,
              )
              // Live simulated similarity marker
              drawCircle(
                color = markerColor,
                radius = h * 0.42f,
                center = Offset(simX, h / 2f),
              )
              drawCircle(
                color = trustedColor,
                radius = h * 0.22f,
                center = Offset(simX, h / 2f),
              )
            }
          }
        }

        // 1. Simulated Similarity Score
        FineGrainedBoundaryControl(
          title = "সিমুলেটেড ভয়েস Similarity স্কোর",
          valueText = "${(simulatedScore * 100).roundToInt()}%",
          value = simulatedScore,
          valueRange = 0f..1f,
          steps = 99,
          onValueChange = {
            simulatedScore = ThresholdBoundarySimulator.snapPercent(it, 0f, 1f)
          },
          onStepMinus = {
            simulatedScore = ThresholdBoundarySimulator.snapPercent(simulatedScore - 0.01f, 0f, 1f)
          },
          onStepPlus = {
            simulatedScore = ThresholdBoundarySimulator.snapPercent(simulatedScore + 0.01f, 0f, 1f)
          },
          sliderTag = "threshold_dialog_sim_slider",
          minusTag = "threshold_dialog_sim_minus_btn",
          plusTag = "threshold_dialog_sim_plus_btn",
        )

        // 2. Medium Trust Boundary
        FineGrainedBoundaryControl(
          title = "মাঝারি ট্রাস্ট সীমা (Block বনাম Confirm)",
          valueText = "${(mediumTrust * 100).roundToInt()}%",
          value = mediumTrust,
          valueRange = PersonaSettingsValidator.MIN_MEDIUM_TRUST..PersonaSettingsValidator.MAX_MEDIUM_TRUST,
          steps = 39,
          onValueChange = {
            val snapped =
              ThresholdBoundarySimulator.snapPercent(
                it,
                PersonaSettingsValidator.MIN_MEDIUM_TRUST,
                PersonaSettingsValidator.MAX_MEDIUM_TRUST,
              )
            val norm = SecurityThresholds.normalize(medium = snapped, high = highTrust)
            mediumTrust = norm.mediumTrust
            highTrust = norm.highTrust
          },
          onStepMinus = {
            val next =
              ThresholdBoundarySimulator.snapPercent(
                mediumTrust - 0.01f,
                PersonaSettingsValidator.MIN_MEDIUM_TRUST,
                PersonaSettingsValidator.MAX_MEDIUM_TRUST,
              )
            val norm = SecurityThresholds.normalize(medium = next, high = highTrust)
            mediumTrust = norm.mediumTrust
            highTrust = norm.highTrust
          },
          onStepPlus = {
            val next =
              ThresholdBoundarySimulator.snapPercent(
                mediumTrust + 0.01f,
                PersonaSettingsValidator.MIN_MEDIUM_TRUST,
                PersonaSettingsValidator.MAX_MEDIUM_TRUST,
              )
            val norm = SecurityThresholds.normalize(medium = next, high = highTrust)
            mediumTrust = norm.mediumTrust
            highTrust = norm.highTrust
          },
          sliderTag = "threshold_dialog_medium_slider",
          minusTag = "threshold_dialog_medium_minus_btn",
          plusTag = "threshold_dialog_medium_plus_btn",
        )

        // 3. High Trust Boundary
        FineGrainedBoundaryControl(
          title = "উচ্চ ট্রাস্ট সীমা (Medium অটো-অনুমোদন)",
          valueText = "${(highTrust * 100).roundToInt()}%",
          value = highTrust,
          valueRange = PersonaSettingsValidator.MIN_HIGH_TRUST..PersonaSettingsValidator.MAX_HIGH_TRUST,
          steps = 27,
          onValueChange = {
            val snapped =
              ThresholdBoundarySimulator.snapPercent(
                it,
                PersonaSettingsValidator.MIN_HIGH_TRUST,
                PersonaSettingsValidator.MAX_HIGH_TRUST,
              )
            val norm = SecurityThresholds.normalize(medium = mediumTrust, high = snapped)
            mediumTrust = norm.mediumTrust
            highTrust = norm.highTrust
          },
          onStepMinus = {
            val next =
              ThresholdBoundarySimulator.snapPercent(
                highTrust - 0.01f,
                PersonaSettingsValidator.MIN_HIGH_TRUST,
                PersonaSettingsValidator.MAX_HIGH_TRUST,
              )
            val norm = SecurityThresholds.normalize(medium = mediumTrust, high = next)
            mediumTrust = norm.mediumTrust
            highTrust = norm.highTrust
          },
          onStepPlus = {
            val next =
              ThresholdBoundarySimulator.snapPercent(
                highTrust + 0.01f,
                PersonaSettingsValidator.MIN_HIGH_TRUST,
                PersonaSettingsValidator.MAX_HIGH_TRUST,
              )
            val norm = SecurityThresholds.normalize(medium = mediumTrust, high = next)
            mediumTrust = norm.mediumTrust
            highTrust = norm.highTrust
          },
          sliderTag = "threshold_dialog_high_slider",
          minusTag = "threshold_dialog_high_minus_btn",
          plusTag = "threshold_dialog_high_plus_btn",
        )

        // Live risk outcome preview cards
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "রিয়েল-টাইম ফলাফল (${(simulatedScore * 100).roundToInt()}% স্কোরে):",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          previews.forEach { preview ->
            val targetBg =
              when (preview.outcome) {
                ExecutionOutcome.EXECUTED -> MaterialTheme.colorScheme.tertiaryContainer
                ExecutionOutcome.PENDING_CONFIRMATION -> MaterialTheme.colorScheme.secondaryContainer
                ExecutionOutcome.BLOCKED_UNVERIFIED,
                ExecutionOutcome.BLOCKED_BY_MODE -> MaterialTheme.colorScheme.errorContainer
              }
            val targetFg =
              when (preview.outcome) {
                ExecutionOutcome.EXECUTED -> MaterialTheme.colorScheme.onTertiaryContainer
                ExecutionOutcome.PENDING_CONFIRMATION -> MaterialTheme.colorScheme.onSecondaryContainer
                ExecutionOutcome.BLOCKED_UNVERIFIED,
                ExecutionOutcome.BLOCKED_BY_MODE -> MaterialTheme.colorScheme.onErrorContainer
              }
            val animatedBg by animateColorAsState(
              targetValue = targetBg,
              animationSpec = tween(durationMillis = 220),
              label = "risk_bg_${preview.risk.name}",
            )
            Surface(
              color = animatedBg,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().testTag("threshold_preview_${preview.risk.name.lowercase()}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = preview.labelBn,
                  style = MaterialTheme.typography.bodySmall,
                  fontWeight = FontWeight.Medium,
                  color = targetFg,
                )
                Text(
                  text = preview.outcomeLabelBn,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                  color = targetFg,
                )
              }
            }
          }
        }

        if (validationError != null) {
          Text(
            text = validationError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag("threshold_dialog_error_text"),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(
            onClick = {
              mediumTrust = AppPreferences.DEFAULT_MEDIUM_TRUST
              highTrust = AppPreferences.DEFAULT_HIGH_TRUST
              simulatedScore = 0.78f
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag("threshold_dialog_reset_btn"),
          ) {
            Text("ডিফল্ট")
          }
          Spacer(modifier = Modifier.weight(1f))
          OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier.heightIn(min = 48.dp).testTag("threshold_dialog_cancel_btn"),
          ) {
            Text("বাতিল")
          }
          Button(
            onClick = {
              val norm = SecurityThresholds.normalize(mediumTrust, highTrust)
              onApply(norm.mediumTrust, norm.highTrust)
            },
            enabled = validationError == null,
            modifier = Modifier.heightIn(min = 48.dp).testTag("threshold_dialog_apply_btn"),
          ) {
            Text("প্রয়োগ", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun FineGrainedBoundaryControl(
  title: String,
  valueText: String,
  value: Float,
  valueRange: ClosedFloatingPointRange<Float>,
  steps: Int,
  onValueChange: (Float) -> Unit,
  onStepMinus: () -> Unit,
  onStepPlus: () -> Unit,
  sliderTag: String,
  minusTag: String,
  plusTag: String,
) {
  Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.weight(1f).padding(end = 8.dp),
      )
      Text(
        text = valueText,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(
        onClick = onStepMinus,
        modifier = Modifier.testTag(minusTag),
      ) {
        Icon(
          imageVector = Icons.Outlined.Remove,
          contentDescription = "১% কমান",
          modifier = Modifier.size(18.dp),
        )
      }
      Slider(
        value = value.coerceIn(valueRange.start, valueRange.endInclusive),
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        modifier = Modifier.weight(1f).testTag(sliderTag),
      )
      IconButton(
        onClick = onStepPlus,
        modifier = Modifier.testTag(plusTag),
      ) {
        Icon(
          imageVector = Icons.Outlined.Add,
          contentDescription = "১% বাড়ান",
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}
