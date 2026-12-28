package com.example.multiagent.voice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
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
import com.example.multiagent.patch.PatchProposal
import com.example.multiagent.ui.AssistantControlBar

/**
 * Dashboard card uniting AutoFlowController read-only scan, SafeVoiceExecutor confirmation,
 * TalkSessionPolicy timing, SelfPatchPlanner status, and the animated AssistantControlBar.
 */
@Composable
fun AutoFlowSafetyCard(
  autoState: AutoActionState,
  activeTalkMode: TalkMode,
  isListening: Boolean,
  hasPendingConfirmation: Boolean,
  pendingSummaryBn: String?,
  lastStatusNote: String?,
  lastPatchProposal: PatchProposal?,
  onRescan: () -> Unit,
  onRequestOrganize: () -> Unit,
  onListenClick: () -> Unit,
  onConfirmClick: () -> Unit,
  onKillClick: () -> Unit,
  modifier: Modifier = Modifier,
  talkTimeoutSecOverride: Int? = null,
) {
  val timing =
    if (talkTimeoutSecOverride != null) {
      TalkSessionPolicy.timingWithOverride(activeTalkMode, talkTimeoutSecOverride)
    } else {
      TalkSessionPolicy.timingFor(activeTalkMode)
    }
  val modeLabel =
    when (activeTalkMode) {
      TalkMode.COMMAND_ONLY -> "Command (${timing.maxSessionSeconds}s)"
      TalkMode.HANGOUT_CHAT ->
        if (timing.maxSessionSeconds < 60) "Hangout (${timing.maxSessionSeconds}s)"
        else "Hangout (${timing.maxSessionSeconds / 60}m)"
      TalkMode.LIVE_CALL -> "Live Call (${timing.maxSessionSeconds / 60}m)"
    }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    modifier = modifier.fillMaxWidth().testTag("autoflow_safety_card"),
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
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Outlined.Security,
            contentDescription = "সিকিউরিটি ও অটো-ফ্লো",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
          Text(
            text = "অটো-ফ্লো ও সিকিউরিটি কন্ট্রোল",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.small,
        ) {
          Text(
            text = modeLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      when (autoState) {
        AutoActionState.Idle -> {
          Text(
            text = "স্ক্যান শুরু হয়নি। রিড-অনলি স্ক্যান চালাতে নিচের বাটনে চাপুন।",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        is AutoActionState.ReadyWithReport -> {
          val enrollLabel =
            if (autoState.enrollment.isEnrolled)
              "ভয়েস এনরোল্ড (${autoState.enrollment.sampleCount})"
            else "ভয়েস এনরোল বাকি"
          Text(
            text =
              "অটো রিড-অনলি স্ক্যান সম্পন্ন • ফোল্ডার: ${autoState.report.scannedDirs} • ফাইল: ${autoState.report.totalFiles} • রিভিউ ক্যান্ডিডেট: ${autoState.report.removableCandidates.size} • $enrollLabel",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        is AutoActionState.NeedsConfirmation -> {
          Text(
            text = "${autoState.summaryBn} (${autoState.pendingCount} টি ফাইল অপেক্ষমাণ)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.SemiBold,
          )
        }
        is AutoActionState.Blocked -> {
          Text(
            text = autoState.reasonBn,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }

      pendingSummaryBn?.let { summary ->
        Text(
          text = "কনফার্মেশন অপেক্ষমাণ: $summary",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.secondary,
        )
      }

      lastStatusNote?.let { note ->
        Text(
          text = note,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.tertiary,
        )
      }

      lastPatchProposal?.let { proposal ->
        Text(
          text = "প্যাচ প্ল্যানার: ${proposal.summaryBn}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onRescan,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("autoflow_rescan_button"),
        ) {
          Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("স্ক্যান")
        }
        val candidateCount =
          (autoState as? AutoActionState.ReadyWithReport)?.report?.removableCandidates?.size ?: 0
        Button(
          onClick = onRequestOrganize,
          enabled = candidateCount > 0 && !hasPendingConfirmation,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("autoflow_organize_button"),
        ) {
          Icon(Icons.Outlined.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text("গোছান ($candidateCount)")
        }
      }

      AssistantControlBar(
        isListening = isListening,
        hasPendingConfirmation = hasPendingConfirmation,
        onListenClick = onListenClick,
        onConfirmClick = onConfirmClick,
        onKillClick = onKillClick,
      )
    }
  }
}
