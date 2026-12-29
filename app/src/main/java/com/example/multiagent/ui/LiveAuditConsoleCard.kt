package com.example.multiagent.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.GppBad
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Live Audit Console card highlighting high-risk commands and their corresponding security gate
 * status (Kill Switch, Voice Lock, Blocked, Awaiting Confirmation, or Allowed).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveAuditConsoleCard(
  logs: List<String>,
  modifier: Modifier = Modifier,
  securityGateBadgeText: String? = null,
  isSecurityGateAlert: Boolean = false,
  cloudAuditCount: Int = 0,
) {
  val context = LocalContext.current
  var activeFilter by remember { mutableStateOf(AuditConsoleFilter.ALL) }
  var selectedEntry by remember { mutableStateOf<AuditConsoleEntry?>(null) }
  var showExportMenu by remember { mutableStateOf(false) }

  val classifiedEntries =
    remember(logs) { logs.reversed().map { line -> LiveAuditClassifier.classify(line) } }
  val summary = remember(classifiedEntries) { LiveAuditClassifier.summarize(classifiedEntries) }
  val visibleEntries =
    remember(classifiedEntries, activeFilter) {
      LiveAuditClassifier.filter(classifiedEntries, activeFilter)
    }

  val shareExport: (String, String, String) -> Unit = { mimeType, title, payload ->
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, payload)
      }
    runCatching {
      context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
  }

  Surface(
    color = MaterialTheme.colorScheme.surfaceVariant,
    shape = MaterialTheme.shapes.medium,
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (isSecurityGateAlert || summary.highRiskCount > 0)
            MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
          else MaterialTheme.colorScheme.outline,
      ),
    modifier = modifier.fillMaxWidth().testTag("live_audit_console_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Header + live counters + JSON/CSV export menu
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.Security,
            contentDescription = "Live Audit Console",
            tint =
              if (isSecurityGateAlert || summary.highRiskCount > 0) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Live Audit Console",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          if (cloudAuditCount > 0) {
            AuditMiniPill(
              text = "CLOUD $cloudAuditCount",
              containerColor = MaterialTheme.colorScheme.tertiaryContainer,
              contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
              icon = Icons.Outlined.CloudDone,
              testTag = "audit_cloud_count_badge",
            )
          }
          if (summary.highRiskCount > 0) {
            AuditMiniPill(
              text = "HIGH ${summary.highRiskCount}",
              containerColor = MaterialTheme.colorScheme.errorContainer,
              contentColor = MaterialTheme.colorScheme.onErrorContainer,
              testTag = "audit_high_risk_count_badge",
            )
          }
          if (summary.blockedOrLockedCount > 0) {
            AuditMiniPill(
              text = "GATE ${summary.blockedOrLockedCount}",
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
              testTag = "audit_gate_count_badge",
            )
          }
          Box {
            IconButton(
              onClick = { showExportMenu = true },
              enabled = visibleEntries.isNotEmpty(),
              modifier = Modifier.testTag("audit_export_menu_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = "অডিট লগ Export করুন (JSON/CSV)",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
              )
            }
            DropdownMenu(
              expanded = showExportMenu,
              onDismissRequest = { showExportMenu = false },
            ) {
              DropdownMenuItem(
                text = { Text("Export JSON (Share)") },
                onClick = {
                  showExportMenu = false
                  shareExport(
                    "application/json",
                    "MultiAgent Audit Log (JSON)",
                    AuditExportFormatter.toJson(visibleEntries),
                  )
                },
                modifier = Modifier.testTag("audit_export_json_item"),
              )
              DropdownMenuItem(
                text = { Text("Export CSV (Share)") },
                onClick = {
                  showExportMenu = false
                  shareExport(
                    "text/csv",
                    "MultiAgent Audit Log (CSV)",
                    AuditExportFormatter.toCsv(visibleEntries),
                  )
                },
                modifier = Modifier.testTag("audit_export_csv_item"),
              )
            }
          }
        }
      }

      // Live security gate posture strip
      if (!securityGateBadgeText.isNullOrBlank()) {
        Surface(
          color =
            if (isSecurityGateAlert) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth().testTag("audit_live_gate_status_banner"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector =
                if (isSecurityGateAlert) Icons.Outlined.WarningAmber else Icons.Outlined.Shield,
              contentDescription = "Security Gate Status",
              tint =
                if (isSecurityGateAlert) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = securityGateBadgeText,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color =
                if (isSecurityGateAlert) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onTertiaryContainer,
            )
          }
        }
      }

      // Filter chips (48.dp min touch targets)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        AuditConsoleFilter.entries.forEach { option ->
          FilterChip(
            selected = activeFilter == option,
            onClick = { activeFilter = option },
            label = {
              Text(
                text = option.labelBn,
                style = MaterialTheme.typography.labelSmall,
              )
            },
            modifier = Modifier.heightIn(min = 48.dp).testTag(option.testTag),
          )
        }
      }

      // Log entries list
      if (visibleEntries.isEmpty()) {
        Column(
          modifier = Modifier.fillMaxSize().padding(16.dp),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            imageVector = Icons.Filled.GraphicEq,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Spacer(modifier = Modifier.height(6.dp))
          Text(
            text =
              if (logs.isEmpty()) "এখনও কোনো লাইভ লগ নেই। Listen চেপে কথা শুরু করুন।"
              else "এই ফিল্টারে কোনো এন্ট্রি নেই।",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxSize().testTag("audit_entries_list"),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(visibleEntries, key = { idx, item -> "${idx}_${item.rawText.hashCode()}" }) { _, entry ->
            AuditLogRow(entry = entry, onClick = { selectedEntry = entry })
          }
        }
      }
    }
  }

  val inspected = selectedEntry
  if (inspected != null) {
    val isPersisted =
      inspected.riskLevel == AuditRiskLevel.HIGH_RISK ||
        inspected.gateStatus != SecurityGateStatus.INFO
    AlertDialog(
      onDismissRequest = { selectedEntry = null },
      icon = {
        Icon(
          imageVector = resolveGateVisual(inspected.gateStatus).icon,
          contentDescription = inspected.gateStatus.labelBn,
          tint =
            if (inspected.riskLevel == AuditRiskLevel.HIGH_RISK) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.primary,
        )
      },
      title = {
        Text(
          text = "Audit Event Details",
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Risk Level: ${inspected.riskLevel.labelBn} (${inspected.riskLevel.badgeEn})",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color =
              if (inspected.riskLevel == AuditRiskLevel.HIGH_RISK) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Security Gate: ${inspected.gateStatus.labelBn} (${inspected.gateStatus.codeEn})",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          inspected.categoryLabel?.let { cat ->
            Text(
              text = "Category: $cat",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            text =
              if (isPersisted) "Storage: Firestore Synced (High-Risk / Gate)"
              else "Storage: Local Session Only",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = inspected.rawText,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Audit Event", inspected.rawText))
            selectedEntry = null
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("audit_detail_copy_button"),
        ) {
          Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Copy")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { selectedEntry = null },
          modifier = Modifier.heightIn(min = 48.dp).testTag("audit_detail_close_button"),
        ) {
          Text("বন্ধ")
        }
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuditLogRow(entry: AuditConsoleEntry, onClick: () -> Unit) {
  val accentColor: Color
  val containerColor: Color
  val borderColor: Color
  when (entry.riskLevel) {
    AuditRiskLevel.HIGH_RISK -> {
      accentColor = MaterialTheme.colorScheme.error
      containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.42f)
      borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
    }
    AuditRiskLevel.MEDIUM_RISK -> {
      accentColor = MaterialTheme.colorScheme.secondary
      containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
      borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
    }
    AuditRiskLevel.NORMAL -> {
      accentColor = MaterialTheme.colorScheme.outline
      containerColor = MaterialTheme.colorScheme.surface
      borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }
  }

  val gateVisual = resolveGateVisual(entry.gateStatus)
  val a11ySummary =
    "${entry.riskLevel.labelBn}, ${entry.gateStatus.labelBn}: ${entry.rawText}"

  Surface(
    color = containerColor,
    shape = MaterialTheme.shapes.small,
    border = BorderStroke(1.dp, borderColor),
    modifier =
      Modifier.fillMaxWidth()
        .heightIn(min = 48.dp)
        .clickable(onClick = onClick)
        .semantics { contentDescription = a11ySummary }
        .testTag(
          if (entry.riskLevel == AuditRiskLevel.HIGH_RISK) "audit_row_high_risk"
          else "audit_row_standard"
        ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Visual risk accent stripe
      Box(
        modifier =
          Modifier.width(if (entry.riskLevel == AuditRiskLevel.HIGH_RISK) 4.dp else 3.dp)
            .fillMaxHeight()
            .background(accentColor)
      )
      Column(
        modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        if (
          entry.riskLevel != AuditRiskLevel.NORMAL ||
            entry.gateStatus != SecurityGateStatus.INFO ||
            entry.categoryLabel != null
        ) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (entry.riskLevel != AuditRiskLevel.NORMAL) {
              AuditMiniPill(
                text = entry.riskLevel.badgeEn,
                containerColor =
                  if (entry.riskLevel == AuditRiskLevel.HIGH_RISK)
                    MaterialTheme.colorScheme.error
                  else MaterialTheme.colorScheme.secondary,
                contentColor =
                  if (entry.riskLevel == AuditRiskLevel.HIGH_RISK)
                    MaterialTheme.colorScheme.onError
                  else MaterialTheme.colorScheme.onSecondary,
                icon =
                  if (entry.riskLevel == AuditRiskLevel.HIGH_RISK) Icons.Outlined.WarningAmber
                  else Icons.Outlined.Info,
              )
            }
            if (entry.gateStatus != SecurityGateStatus.INFO) {
              AuditMiniPill(
                text = entry.gateStatus.codeEn,
                containerColor = gateVisual.containerColor,
                contentColor = gateVisual.contentColor,
                icon = gateVisual.icon,
              )
            }
            entry.categoryLabel?.let { cat ->
              AuditMiniPill(
                text = cat,
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        Text(
          text = entry.rawText,
          style = MaterialTheme.typography.bodySmall,
          fontWeight =
            if (entry.riskLevel == AuditRiskLevel.HIGH_RISK) FontWeight.SemiBold
            else FontWeight.Normal,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}

private data class GateVisualSpec(
  val icon: ImageVector,
  val containerColor: Color,
  val contentColor: Color,
)

@Composable
private fun resolveGateVisual(status: SecurityGateStatus): GateVisualSpec =
  when (status) {
    SecurityGateStatus.KILL_SWITCH ->
      GateVisualSpec(
        icon = Icons.Outlined.GppBad,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
      )
    SecurityGateStatus.LOCKED_VOICE_GATE ->
      GateVisualSpec(
        icon = Icons.Outlined.Lock,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
      )
    SecurityGateStatus.BLOCKED ->
      GateVisualSpec(
        icon = Icons.Outlined.GppBad,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
      )
    SecurityGateStatus.AWAITING_CONFIRM ->
      GateVisualSpec(
        icon = Icons.Outlined.WarningAmber,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
      )
    SecurityGateStatus.ALLOWED ->
      GateVisualSpec(
        icon = Icons.Outlined.VerifiedUser,
        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
      )
    SecurityGateStatus.INFO ->
      GateVisualSpec(
        icon = Icons.Outlined.Info,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      )
  }

@Composable
private fun AuditMiniPill(
  text: String,
  containerColor: Color,
  contentColor: Color,
  icon: ImageVector? = null,
  testTag: String? = null,
) {
  Surface(
    color = containerColor,
    shape = MaterialTheme.shapes.extraSmall,
    modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = contentColor,
          modifier = Modifier.size(12.dp),
        )
      }
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = contentColor,
      )
    }
  }
}
