package com.example.multiagent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LockClock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.multiagent.voice.VoiceLockTtlOption

internal data class VoiceLockTimeoutMeta(
  val titleBn: String,
  val detailBn: String,
  val badgeLabel: String,
  val settingsTestTag: String,
)

internal fun voiceLockTimeoutMeta(option: VoiceLockTtlOption): VoiceLockTimeoutMeta =
  when (option) {
    VoiceLockTtlOption.EVERY_ACTION ->
      VoiceLockTimeoutMeta(
        titleBn = "প্রতিবার (Every action)",
        detailBn = "Call, SMS ও Security Settings-এ প্রতিবার আলাদাভাবে ভয়েস যাচাই আবশ্যক",
        badgeLabel = "প্রতিবার",
        settingsTestTag = "settings_voice_lock_ttl_0_option",
      )
    VoiceLockTtlOption.FIVE_MIN ->
      VoiceLockTimeoutMeta(
        titleBn = "৫ মিনিট (5m)",
        detailBn = "একবার যাচাই করলে ৫ মিনিট পর্যন্ত সুরক্ষিত কাজ খোলা থাকবে",
        badgeLabel = "5m",
        settingsTestTag = "settings_voice_lock_ttl_5_option",
      )
    VoiceLockTtlOption.FIFTEEN_MIN ->
      VoiceLockTimeoutMeta(
        titleBn = "১৫ মিনিট (15m • ডিফল্ট)",
        detailBn = "একবার যাচাই করলে ১৫ মিনিট পর্যন্ত সুরক্ষিত কাজ খোলা থাকবে",
        badgeLabel = "15m",
        settingsTestTag = "settings_voice_lock_ttl_15_option",
      )
    VoiceLockTtlOption.THIRTY_MIN ->
      VoiceLockTimeoutMeta(
        titleBn = "৩০ মিনিট (30m)",
        detailBn = "একবার যাচাই করলে ৩০ মিনিট পর্যন্ত সুরক্ষিত কাজ খোলা থাকবে",
        badgeLabel = "30m",
        settingsTestTag = "settings_voice_lock_ttl_30_option",
      )
  }

/**
 * Dedicated Material 3 settings picker card for choosing the Voice Lock session re-lock timeout
 * (Every action, 5m, 15m, or 30m).
 */
@Composable
fun VoiceLockTimeoutPickerCard(
  selectedTtlMinutes: Int,
  onSelectTtlMinutes: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val selectedOption = VoiceLockTtlOption.fromMinutes(selectedTtlMinutes)
  val selectedMeta = voiceLockTimeoutMeta(selectedOption)

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.fillMaxWidth().testTag("settings_voice_lock_timeout_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          modifier = Modifier.weight(1f).padding(end = 8.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.LockClock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
          Column {
            Text(
              text = "ভয়েস লক টাইমআউট (Voice Lock)",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Call, SMS ও Security Settings কতক্ষণ পর আবার লক হবে",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Surface(
          color =
            if (selectedOption == VoiceLockTtlOption.EVERY_ACTION) {
              MaterialTheme.colorScheme.secondaryContainer
            } else {
              MaterialTheme.colorScheme.primaryContainer
            },
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.testTag("settings_voice_lock_timeout_badge"),
        ) {
          Text(
            text = selectedMeta.badgeLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color =
              if (selectedOption == VoiceLockTtlOption.EVERY_ACTION) {
                MaterialTheme.colorScheme.onSecondaryContainer
              } else {
                MaterialTheme.colorScheme.onPrimaryContainer
              },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Column(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        VoiceLockTtlOption.entries.forEach { option ->
          val meta = voiceLockTimeoutMeta(option)
          val isSelected = selectedOption == option
          Surface(
            color =
              if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            shape = MaterialTheme.shapes.medium,
            border =
              BorderStroke(
                width = if (isSelected) 1.5.dp else 1.dp,
                color =
                  if (isSelected) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier =
              Modifier.fillMaxWidth()
                .heightIn(min = 56.dp)
                .selectable(
                  selected = isSelected,
                  onClick = { onSelectTtlMinutes(option.minutes) },
                  role = Role.RadioButton,
                )
                .testTag(meta.settingsTestTag),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              RadioButton(
                selected = isSelected,
                onClick = null,
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = meta.titleBn,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = meta.detailBn,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}
