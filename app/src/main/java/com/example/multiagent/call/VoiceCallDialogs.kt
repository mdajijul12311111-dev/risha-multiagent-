package com.example.multiagent.call

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun OutboundCallConfirmDialog(
  confirmation: PendingCallConfirmation,
  onSelectCandidate: (Int) -> Unit,
  onToggleSpeaker: (Boolean) -> Unit,
  onGrantContacts: () -> Unit,
  onConfirm: () -> Unit,
  onCancel: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onCancel,
    icon = {
      Icon(
        imageVector = Icons.Filled.Call,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text =
          if (confirmation.isWhatsApp) "WhatsApp কল নিশ্চিতকরণ"
          else "ফোন কল নিশ্চিতকরণ",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "কমান্ড: \"${confirmation.query}\"",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )

        if (!confirmation.voiceVerified) {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = confirmation.voiceNoteBn,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
            }
          }
        }

        if (confirmation.missingContactsPermission) {
          Text(
            text = "নাম দিয়ে নম্বর খুঁজতে Contacts (READ_CONTACTS) অনুমতি প্রয়োজন।",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
          OutlinedButton(
            onClick = onGrantContacts,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("call_grant_contacts_button"),
          ) {
            Text("Contacts অনুমতি দিন")
          }
        } else if (confirmation.candidates.isEmpty()) {
          Text(
            text = "এই নামে কোনো কন্টাক্ট পাওয়া যায়নি। সরাসরি ডায়ালার থেকে নম্বর দিন।",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          Text(
            text =
              if (confirmation.candidates.size > 1)
                "একাধিক নম্বর পাওয়া গেছে—সঠিকটি বেছে নিন:"
              else "নিচের নম্বরে ডায়ালার খোলা হবে:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          confirmation.candidates.forEachIndexed { idx, candidate ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .clickable { onSelectCandidate(idx) }
                  .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              RadioButton(
                selected = idx == confirmation.selectedIndex,
                onClick = { onSelectCandidate(idx) },
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${candidate.name} (${candidate.label})",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                )
                Text(
                  text = candidate.number,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        if (!confirmation.isWhatsApp && confirmation.candidates.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("স্পিকার মোড অনুরোধ", style = MaterialTheme.typography.bodyMedium)
            Switch(
              checked = confirmation.useSpeaker,
              onCheckedChange = onToggleSpeaker,
              modifier = Modifier.testTag("call_speaker_toggle"),
            )
          }
        }

        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.Filled.Warning,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(8.dp))
            Text(
              text =
                if (confirmation.isWhatsApp)
                  "Play পলিসি ও UI নিরাপত্তার জন্য নিরাপদ WhatsApp লিংক খোলা হবে; কল বাটন নিজে ট্যাপ করবেন।"
                else
                  "Play পলিসি মেনে ACTION_DIAL ব্যবহার করা হয় (সরাসরি CALL_PHONE নয়)। ডুয়াল-সিম ডায়ালারে বেছে নিন।",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = confirmation.candidates.isNotEmpty() && confirmation.voiceVerified,
        modifier = Modifier.heightIn(min = 48.dp).testTag("call_confirm_dial_button"),
      ) {
        Text(if (confirmation.isWhatsApp) "WhatsApp খুলুন" else "ডায়ালার খুলুন")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onCancel,
        modifier = Modifier.heightIn(min = 48.dp).testTag("call_cancel_button"),
      ) {
        Text("বাতিল")
      }
    },
  )
}

@Composable
fun CallControlSpecCard(modifier: Modifier = Modifier) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.HeadsetMic,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = "লাইভ ভয়েস কল ও ফোন কন্ট্রোল স্ট্যাটাস",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Text(
        text = "• লাইভ AI কল: হ্যান্ডস-ফ্রি টার্ন লুপ, কথা বলার মাঝখানে ইন্টারাপ্ট (Stop TTS + Listen) ও ব্যাকগ্রাউন্ড মাইক্রোফোন সার্ভিস সক্রিয়।",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "• আউটবাউন্ড কল: READ_CONTACTS দিয়ে একাধিক নম্বর যাচাই, ভয়েস-লক গার্ড ও বাধ্যতামূলক Confirm ডায়ালগ শেষে নিরাপদ ACTION_DIAL খোলে।",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "• ইনকামিং কল সংঘর্ষ সুরক্ষা: সেলুলার/VoIP কল চললে AudioManager শনাক্ত করে লাইভ AI কল স্বয়ংক্রিয়ভাবে পজ হয়।",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "• সীমাবদ্ধতা (Play পলিসি): সরাসরি CALL_PHONE, ANSWER_PHONE_CALLS ও READ_PHONE_STATE পারমিশন বাদ দেওয়া হয়েছে; তাই স্বয়ংক্রিয় কল রিসিভ/রিজেক্ট শুধু আলাদা পার্সোনাল/সাইডলোড বিল্ডে সম্ভব।",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
      )
    }
  }
}
