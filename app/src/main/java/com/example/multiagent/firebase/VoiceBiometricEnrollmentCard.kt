package com.example.multiagent.firebase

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
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.multiagent.voice.BiometricSessionTier
import com.example.multiagent.voice.SpeechPhraseCaptureButton
import com.example.multiagent.voice.VoiceBiometricLinker
import com.example.multiagent.voice.VoiceLockTtlOption

@Composable
fun VoiceBiometricEnrollmentCard(
  userId: String,
  activePersonaKey: String,
  enrollmentState: CloudUiState<VoiceEnrollmentDoc?>,
  biometricStatusMessage: String?,
  isSyncing: Boolean,
  onEnrollSample: (persona: String, samplePhrase: String) -> Unit,
  onVerifySample: (persona: String, samplePhrase: String) -> Unit,
  onRevokeEnrollment: () -> Unit,
  verificationSyncStatus: VerificationSyncStatus = VerificationSyncStatus.NotSynced,
  onSyncVerificationState: ((persona: String) -> Unit)? = null,
  onRotateKeyAndVerify: ((persona: String, samplePhrase: String) -> Unit)? = null,
  selectedTtlMinutes: Int = 15,
  onSelectTtlMinutes: ((Int) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var selectedPersona by remember(activePersonaKey) {
    mutableStateOf(VoiceBiometricLinker.normalizePersona(activePersonaKey))
  }
  var sampleDraft by remember { mutableStateOf("") }
  var micFeedback by remember { mutableStateOf<String?>(null) }

  val enrollmentDoc = (enrollmentState as? CloudUiState.Success)?.data
  val status =
    remember(userId, enrollmentDoc) {
      VoiceBiometricLinker.evaluateSessionStatus(
        userId = userId,
        persona = enrollmentDoc?.persona ?: selectedPersona,
        sampleCount = enrollmentDoc?.sampleCount?.toInt() ?: 0,
        linkedToSession = enrollmentDoc?.linkedToSession ?: false,
      )
    }

  val shortUid = if (userId.length > 6) "••••${userId.takeLast(6)}" else userId
  val badgeBg =
    when (status.tier) {
      BiometricSessionTier.VERIFIED_LINKED -> MaterialTheme.colorScheme.tertiaryContainer
      BiometricSessionTier.PARTIAL -> MaterialTheme.colorScheme.secondaryContainer
      BiometricSessionTier.UNENROLLED -> MaterialTheme.colorScheme.surfaceVariant
    }
  val badgeFg =
    when (status.tier) {
      BiometricSessionTier.VERIFIED_LINKED -> MaterialTheme.colorScheme.onTertiaryContainer
      BiometricSessionTier.PARTIAL -> MaterialTheme.colorScheme.onSecondaryContainer
      BiometricSessionTier.UNENROLLED -> MaterialTheme.colorScheme.onSurfaceVariant
    }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
    modifier = modifier.fillMaxWidth().testTag("voice_bio_enrollment_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Fingerprint,
          contentDescription = "ভয়েস বায়োমেট্রিক এনরোলমেন্ট",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Firebase ভয়েস বায়োমেট্রিক লক",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "শুধু salted SHA-256 হ্যাশ সংরক্ষিত হয় — কাঁচা অডিও ক্লাউডে যায় না। (UID: $shortUid)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Surface(
        color = badgeBg,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.VerifiedUser,
            contentDescription = null,
            tint = badgeFg,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text =
              "${status.tier.labelBn} • ${status.sampleCount}/${status.requiredSamples} স্যাম্পল (${status.persona})",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = badgeFg,
          )
        }
      }

      val syncSummaryText =
        when (verificationSyncStatus) {
          VerificationSyncStatus.NotSynced -> "এনক্রিপ্টেড স্টেট: এখনও সিঙ্ক হয়নি (AES-256-GCM)"
          is VerificationSyncStatus.Synced -> {
            val stateLabel = if (verificationSyncStatus.payload.verified) "যাচাইকৃত" else "অযাচাইকৃত"
            "AES-256-GCM • rev #${verificationSyncStatus.revision} • ${verificationSyncStatus.payloadState} ($stateLabel • ব্যর্থ: ${verificationSyncStatus.payload.consecutiveFailures})"
          }
          is VerificationSyncStatus.KeyUnavailable ->
            "অন্য ডিভাইসের কী দিয়ে এনক্রিপ্টেড (rev #${verificationSyncStatus.revision} • ${verificationSyncStatus.payloadState})"
          is VerificationSyncStatus.IntegrityError ->
            "সিঙ্ক যাচাই ত্রুটি: ${verificationSyncStatus.reason}"
        }
      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth().testTag("voice_bio_encrypted_sync_badge"),
      ) {
        Row(
          modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = "এনক্রিপ্টেড ভেরিফিকেশন স্টেট",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = syncSummaryText,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
          )
          if (onSyncVerificationState != null) {
            IconButton(
              onClick = { onSyncVerificationState(selectedPersona) },
              enabled = !isSyncing,
              modifier = Modifier.testTag("voice_bio_sync_state_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Sync,
                contentDescription = "এনক্রিপ্টেড ভেরিফিকেশন স্টেট সিঙ্ক করুন",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      if (verificationSyncStatus is VerificationSyncStatus.KeyUnavailable && onRotateKeyAndVerify != null) {
        Surface(
          color = MaterialTheme.colorScheme.secondaryContainer,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth().testTag("voice_bio_key_rotation_banner"),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "অন্য ডিভাইসের এনক্রিপশন কী শনাক্ত হয়েছে। নিচে ফ্রেজ বলে বা লিখে এক ট্যাপে Key Rotation ও যাচাই করুন।",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Button(
              onClick = { onRotateKeyAndVerify(selectedPersona, sampleDraft) },
              enabled = !isSyncing && sampleDraft.trim().length >= 3 && status.sampleCount > 0,
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("voice_bio_rotate_key_button"),
            ) {
              Text("Key Rotate ও Re-verify করুন", fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }

      if (onSelectTtlMinutes != null) {
        Text(
          text = "সেশন আনলক টাইমআউট (Voice Lock TTL)",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          VoiceLockTtlOption.entries.forEach { option ->
            FilterChip(
              selected = selectedTtlMinutes == option.minutes,
              onClick = { onSelectTtlMinutes(option.minutes) },
              label = { Text(option.labelBn, style = MaterialTheme.typography.labelSmall) },
              modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(option.testTag),
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf("FEMALE" to "Elena", "MALE" to "Ethan", "BOTH" to "উভয়").forEach { (key, label) ->
          FilterChip(
            selected = selectedPersona == key,
            onClick = { selectedPersona = key },
            label = { Text(label) },
            modifier =
              Modifier.weight(1f)
                .heightIn(min = 48.dp)
                .testTag("voice_bio_persona_${key.lowercase()}_chip"),
          )
        }
      }

      SpeechPhraseCaptureButton(
        onPhraseCaptured = { spoken ->
          sampleDraft = spoken
          micFeedback = "মাইক থেকে ক্যাপচার হয়েছে — এখন এনরোল বা যাচাই চাপুন।"
        },
        onStatusMessage = { msg -> micFeedback = msg },
        enabled = !isSyncing,
        modifier = Modifier.fillMaxWidth(),
        testTag = "voice_bio_mic_capture_button",
      )

      OutlinedTextField(
        value = sampleDraft,
        onValueChange = {
          sampleDraft = it
          micFeedback = null
        },
        label = { Text("ভয়েস পাসফ্রেজ / Typed fallback (ন্যূনতম ৩ অক্ষর)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("voice_bio_sample_input"),
      )

      micFeedback?.let { hint ->
        Text(
          text = hint,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.testTag("voice_bio_mic_feedback"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = {
            onEnrollSample(selectedPersona, sampleDraft)
            sampleDraft = ""
          },
          enabled = !isSyncing && sampleDraft.trim().length >= 3,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("voice_bio_enroll_button"),
        ) {
          Text("স্যাম্পল এনরোল", fontWeight = FontWeight.SemiBold)
        }
        OutlinedButton(
          onClick = { onVerifySample(selectedPersona, sampleDraft) },
          enabled = !isSyncing && sampleDraft.trim().length >= 3 && status.sampleCount > 0,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("voice_bio_verify_button"),
        ) {
          Text("সেশন যাচাই")
        }
      }

      if (status.sampleCount > 0) {
        OutlinedButton(
          onClick = onRevokeEnrollment,
          enabled = !isSyncing,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("voice_bio_revoke_button"),
        ) {
          Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("ভয়েস এনরোলমেন্ট মুছে ফেলুন")
        }
      }

      if (enrollmentState is CloudUiState.Error) {
        Text(
          text = "ক্লাউড ত্রুটি: ${enrollmentState.message}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }

      if (!biometricStatusMessage.isNullOrBlank()) {
        Text(
          text = biometricStatusMessage,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.Medium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.testTag("voice_bio_status_text"),
        )
      }
    }
  }
}
