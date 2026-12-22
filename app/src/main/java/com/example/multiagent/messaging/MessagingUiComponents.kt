package com.example.multiagent.messaging

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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

@Composable
fun OutboundMessageConfirmDialog(
  confirmation: PendingMessageConfirmation,
  onSelectCandidate: (Int) -> Unit,
  onEditBody: (String) -> Unit,
  onGrantContacts: () -> Unit,
  onConfirm: () -> Unit,
  onCancel: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onCancel,
    icon = {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.Reply,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = "${confirmation.platform.labelBn} মেসেজ নিশ্চিতকরণ",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "মেসেজটি কি ${confirmation.platform.labelBn}-এ প্রিভিউসহ খুলে দেব?",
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

        if (confirmation.platform != MessagePlatform.MESSENGER) {
          if (confirmation.missingContactsPermission) {
            Text(
              text = "প্রাপক খুঁজতে Contacts (READ_CONTACTS) অনুমতি প্রয়োজন।",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
            OutlinedButton(
              onClick = onGrantContacts,
              modifier =
                Modifier.fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .testTag("msg_grant_contacts_button"),
            ) {
              Text("Contacts অনুমতি দিন")
            }
          } else if (confirmation.candidates.isEmpty()) {
            Text(
              text = "\"${confirmation.targetQuery}\" নামে কন্টাক্ট পাওয়া যায়নি; ড্রাফট খুলে প্রাপক নিজে বেছে নিতে পারবেন।",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Text(
              text = "প্রাপক নিশ্চিত করুন:",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            confirmation.candidates.forEachIndexed { idx, candidate ->
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { onSelectCandidate(idx) },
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
        }

        OutlinedTextField(
          value = confirmation.bodyText,
          onValueChange = onEditBody,
          label = { Text("মেসেজ টেক্সট (এডিটযোগ্য)") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("msg_confirm_body_input"),
        )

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
              text = "নিরাপত্তা: ব্যাকগ্রাউন্ড অটো-সেন্ডের বদলে সংশ্লিষ্ট অ্যাপে প্রিফিল ড্রাফট খোলা হবে; চ্যাট দেখে Send চাপবেন।",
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
        enabled = confirmation.bodyText.isNotBlank() && confirmation.voiceVerified,
        modifier = Modifier.heightIn(min = 48.dp).testTag("msg_confirm_open_button"),
      ) {
        Text("${confirmation.platform.labelBn} খুলুন")
      }
    },
    dismissButton = {
      TextButton(
        onClick = onCancel,
        modifier = Modifier.heightIn(min = 48.dp).testTag("msg_cancel_button"),
      ) {
        Text("বাতিল")
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartReplyBottomSheet(
  suggestions: List<String>,
  isGenerating: Boolean,
  onPasteClipboard: () -> String,
  onGenerateReplies: (String) -> Unit,
  onCopyText: (String) -> Unit,
  onShareText: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var incomingText by remember { mutableStateOf("") }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "স্মার্ট রিপ্লাই জেনারেটর",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        OutlinedButton(
          onClick = {
            val pasted = onPasteClipboard()
            if (pasted.isNotBlank()) incomingText = pasted
          },
          modifier = Modifier.heightIn(min = 48.dp).testTag("smart_reply_paste_button"),
        ) {
          Icon(Icons.Filled.ContentPaste, contentDescription = "পেস্ট")
          Spacer(Modifier.width(6.dp))
          Text("পেস্ট")
        }
      }

      Text(
        text = "নিরাপত্তা গার্ড: এখানে দেওয়া মেসেজকে শুধু 'ডেটা' হিসেবে পড়া হয়, কোনো কমান্ড বা নির্দেশ হিসেবে নয় (Prompt Injection সুরক্ষা)।",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      OutlinedTextField(
        value = incomingText,
        onValueChange = { incomingText = it },
        placeholder = { Text("যেই মেসেজের রিপ্লাই চান তা এখানে পেস্ট বা লিখুন...") },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth().testTag("smart_reply_input"),
      )

      Button(
        onClick = { if (incomingText.isNotBlank()) onGenerateReplies(incomingText) },
        enabled = incomingText.isNotBlank() && !isGenerating,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("smart_reply_generate_button"),
      ) {
        Icon(Icons.Filled.AutoAwesome, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(if (isGenerating) "তৈরি হচ্ছে..." else "৩টি রিপ্লাই সাজিয়ে দাও")
      }

      suggestions.forEach { reply ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = reply,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onCopyText(reply) }) {
              Icon(
                imageVector = Icons.Filled.ContentCopy,
                contentDescription = "কপি করুন",
                tint = MaterialTheme.colorScheme.primary,
              )
            }
            IconButton(onClick = { onShareText(reply) }) {
              Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = "শেয়ার করুন",
                tint = MaterialTheme.colorScheme.secondary,
              )
            }
          }
        }
      }

      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
fun MessagingSpecCard(modifier: Modifier = Modifier) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = "টাইপিং, ডিকটেশন ও মেসেজিং নিরাপত্তা",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "• ইন-অ্যাপ চ্যাট ও বাংলিশ: 'Ask anything...' বক্সে বাংলা/ইংরেজি/বাংলিশ লিখলে AI উত্তর তৈরি করে; প্রতিটি উত্তরে এক-ট্যাপে Copy/Share বাটন আছে।",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "• ডিকটেশন বনাম কাস্টম কিবোর্ড: আলাদা InputMethodService বদলানোর ঝামেলা ও OTP ব্লক এড়াতে ইন-অ্যাপ ভয়েস ডিকটেশন + 'সাজান' (Polish) রাখা হয়েছে।",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "• মেসেজ প্রিভিউ ও Prompt Injection সুরক্ষা: WhatsApp/SMS/Messenger-এ প্রিফিল ড্রাফট খোলার আগে বাধ্যতামূলক Confirm ডায়ালগ দেখানো হয় এবং Smart Reply-তে ইনকামিং টেক্সটকে শুধু ডেটা হিসেবে ধরা হয়।",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
