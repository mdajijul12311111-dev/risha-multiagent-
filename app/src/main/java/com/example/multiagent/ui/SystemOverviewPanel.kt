package com.example.multiagent.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class SystemOverviewState(
  val micModeLabel: String = "Always-on Mic: OFF (On-Demand Trigger)",
  val micCurrentState: String = "Standby",
  val insideReady: Boolean = true,
  val outsideServiceRunning: Boolean = false,
  val outsideTriggersReady: Boolean = false,
  val killSwitchActive: Boolean = false,
  val activeMoodLabel: String = "Friendly & Clear",
  val voiceProfileLabel: String = "Elena (Female)",
  val recentSummary: List<String> = emptyList(),
  val missingItems: List<Pair<String, () -> Unit>> = emptyList(),
)

@Composable
fun SystemOverviewPanel(
  overview: SystemOverviewState,
  onCloseOverview: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onCloseOverview)

  val isListeningState =
    overview.micCurrentState.contains("Listening", ignoreCase = true) ||
      overview.micCurrentState.contains("শুন", ignoreCase = true)

  val isEthanProfile = overview.voiceProfileLabel.contains("Ethan", ignoreCase = true)

  Column(
    modifier =
      modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "System Overview",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground,
      )
      OutlinedButton(
        onClick = onCloseOverview,
        modifier = Modifier.heightIn(min = 48.dp).testTag("overview_close_button"),
      ) {
        Text("In-App-এ ফিরুন")
      }
    }

    // ডিসপ্লে ওভারভিউ হোলোগ্রাফিক প্রিভিউ (৬টি রেন্ডার ইফেক্ট স্বয়ংক্রিয়ভাবে চালু)
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
      modifier = Modifier.fillMaxWidth().testTag("overview_holo_fx_card"),
    ) {
      Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
      ) {
        PremiumOrbView(
          isSpeaking = false,
          isListening = isListeningState && !overview.killSwitchActive,
          isThreatDetected = overview.killSwitchActive,
          isEthanProfile = isEthanProfile,
          modifier = Modifier.size(196.dp),
        )
      }
    }

    // ১. ভয়েস ও মাইক স্টেট কার্ড (Standby বনাম Listening)
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = if (isListeningState) Icons.Filled.Mic else Icons.Filled.MicOff,
            contentDescription = null,
            tint =
              if (isListeningState) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.primary,
          )
          Text(
            text = "মাইক অবস্থা: ${overview.micCurrentState}",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Text(
          text = overview.micModeLabel,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text =
            if (overview.killSwitchActive) "Kill Switch: ON (সব কাজ স্থগিত)"
            else "Kill Switch: OFF (স্বাভাবিক প্রস্তুত)",
          style = MaterialTheme.typography.bodySmall,
          color =
            if (overview.killSwitchActive) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.tertiary,
        )
      }
    }

    // ২. Inside বনাম Outside কন্ট্রোল স্ট্যাটাস
    Surface(
      color = MaterialTheme.colorScheme.surface,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = "Inside বনাম Outside কন্ট্রোল",
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text =
            "• Inside (অ্যাপের ভেতর): ${if (overview.insideReady) "রেডি (Listen চাপলে শুনবে)" else "প্রস্তুত নয়"}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "• Outside Service: ${if (overview.outsideServiceRunning) "চালু" else "বন্ধ"}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text =
            "• Notification ও Floating ট্রিগার: ${if (overview.outsideTriggersReady) "সক্রিয়" else "অসম্পূর্ণ"}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }

    // ৩. অনুমতি ও সার্ভিস চেক (শুধু ঘাটতি থাকলে অ্যালার্ট)
    if (overview.missingItems.isNotEmpty()) {
      Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Warning,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
            )
            Text(
              text = "প্রয়োজনীয় অনুমতি বা সার্ভিস বাকি",
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
          overview.missingItems.forEachIndexed { index, (label, onFix) ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
              )
              Button(
                onClick = onFix,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                  ),
                modifier =
                  Modifier.heightIn(min = 48.dp)
                    .testTag("overview_fix_permission_$index"),
              ) {
                Text("চালু করুন")
              }
            }
          }
        }
      }
    }

    // ৪. সর্বশেষ অ্যাকশন ও মুড/প্রোফাইল সারসংক্ষেপ
    Surface(
      color = MaterialTheme.colorScheme.surfaceVariant,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = "মুড: ${overview.activeMoodLabel} • ভয়েস: ${overview.voiceProfileLabel}",
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
        )
        if (overview.recentSummary.isEmpty()) {
          Text(
            text = "এখনো কোনো সাম্প্রতিক কাজ নেই।",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          overview.recentSummary.takeLast(3).reversed().forEach { item ->
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = item,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    }
  }
}
