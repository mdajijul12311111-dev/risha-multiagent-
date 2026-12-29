package com.example.multiagent.firebase

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Dismissible confirmation banner shown when saved Firestore settings are auto-applied on sign-in,
 * allowing the user to keep them or undo back to their previous local settings.
 */
@Composable
fun CloudSettingsRestoredBanner(
  changedLabels: List<String>,
  onKeep: () -> Unit,
  onUndo: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.tertiaryContainer,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
    modifier = modifier.fillMaxWidth().testTag("cloud_settings_restored_banner"),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.CloudDone,
          contentDescription = "ক্লাউড সেটিংস রিস্টোর হয়েছে",
          tint = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = CloudSettingsSyncHelper.formatSummaryText(changedLabels),
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onTertiaryContainer,
          modifier = Modifier.weight(1f),
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
      ) {
        TextButton(
          onClick = onUndo,
          modifier = Modifier.heightIn(min = 48.dp).testTag("cloud_settings_restore_undo_button"),
        ) {
          Text(
            text = "আগেরটি রাখুন (Undo)",
            color = MaterialTheme.colorScheme.onTertiaryContainer,
          )
        }
        TextButton(
          onClick = onKeep,
          modifier = Modifier.heightIn(min = 48.dp).testTag("cloud_settings_restore_keep_button"),
        ) {
          Text(
            text = "ঠিক আছে",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
          )
        }
      }
    }
  }
}
