package com.example.multiagent.firebase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.multiagent.voice.ProtectedAction
import com.example.multiagent.voice.SpeechPhraseCaptureButton

/**
 * Dialog gating sensitive assistant actions (Outbound Call, SMS, Security Settings).
 * Supports both Android SpeechRecognizer capture and typed passphrase fallback, plus
 * guided Key Rotation & re-verification when synced from another device.
 */
@Composable
fun VoiceLockVerificationDialog(
  action: ProtectedAction,
  reasonBn: String,
  activePersonaKey: String,
  needsKeyRotation: Boolean,
  isLockedOut: Boolean,
  lockoutRemainingSec: Long,
  isSyncing: Boolean,
  onVerifyPhrase: (persona: String, phrase: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
  onRotateAndVerify: (persona: String, phrase: String, onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
  onUnlocked: () -> Unit,
  onDismiss: () -> Unit,
) {
  var phraseDraft by remember { mutableStateOf("") }
  var feedbackMsg by remember { mutableStateOf<String?>(null) }
  var isErrorFeedback by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = if (needsKeyRotation) Icons.Outlined.Key else Icons.Outlined.Lock,
        contentDescription = if (needsKeyRotation) "Key Rotation প্রয়োজন" else "Voice Lock যাচাই",
        tint = if (isLockedOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(28.dp),
      )
    },
    title = {
      Text(
        text =
          if (needsKeyRotation) "নতুন ডিভাইস Key Rotation"
          else "Voice Lock যাচাই (${action.techLabelEn})",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = reasonBn,
          style = MaterialTheme.typography.bodyMedium,
          color = if (isLockedOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (needsKeyRotation) {
          Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text = "আপনার এনরোল করা ফ্রেজ দিয়ে যাচাই করলেই এই ডিভাইসের Android Keystore কী (AES-256-GCM) স্বয়ংক্রিয়ভাবে রোটেট হবে।",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }

        if (isLockedOut) {
          Text(
            text = "লকআউট বাকি: ${lockoutRemainingSec}s। অনুগ্রহ করে অপেক্ষা করুন।",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error,
          )
        } else {
          SpeechPhraseCaptureButton(
            onPhraseCaptured = { spoken ->
              phraseDraft = spoken
              isErrorFeedback = false
            },
            onStatusMessage = { msg ->
              feedbackMsg = msg
              isErrorFeedback = msg.contains("ব্যর্থ") || msg.contains("এরর") || msg.contains("অনুমতি")
            },
            enabled = !isSyncing,
            modifier = Modifier.fillMaxWidth(),
            testTag = "voice_lock_dialog_mic_button",
          )

          OutlinedTextField(
            value = phraseDraft,
            onValueChange = {
              phraseDraft = it
              feedbackMsg = null
            },
            label = { Text("ভয়েস ফ্রেজ টাইপ করুন (Typed fallback)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("voice_lock_dialog_phrase_input"),
          )
        }

        feedbackMsg?.let { msg ->
          Text(
            text = msg,
            style = MaterialTheme.typography.bodySmall,
            color = if (isErrorFeedback) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.testTag("voice_lock_dialog_feedback"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val handler = if (needsKeyRotation) onRotateAndVerify else onVerifyPhrase
          handler(
            activePersonaKey,
            phraseDraft,
            {
              isErrorFeedback = false
              onUnlocked()
            },
            { err ->
              isErrorFeedback = true
              feedbackMsg = err
            },
          )
        },
        enabled = !isLockedOut && !isSyncing && phraseDraft.trim().length >= 3,
        modifier = Modifier.heightIn(min = 48.dp).testTag("voice_lock_dialog_confirm_button"),
      ) {
        Text(
          text = if (needsKeyRotation) "যাচাই ও Key Rotate" else "যাচাই করে এগিয়ে যান",
          fontWeight = FontWeight.SemiBold,
        )
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp).testTag("voice_lock_dialog_cancel_button"),
      ) {
        Text("বাতিল")
      }
    },
  )
}
