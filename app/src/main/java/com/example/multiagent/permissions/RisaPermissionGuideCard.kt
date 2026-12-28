package com.example.multiagent.permissions

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class PermissionGuideRow(
  val titleBn: String,
  val modeBn: String,
  val detailBn: String,
)

@Composable
fun RisaPermissionGuideCard(modifier: Modifier = Modifier) {
  val rows =
    listOf(
      PermissionGuideRow(
        titleBn = "১. মাইক্রোফোন (RECORD_AUDIO)",
        modeBn = "সক্রিয় রানটাইম পারমিশন",
        detailBn = "Elena / Ethan-এর ভয়েস কমান্ড ও ডিকটেশন শোনার জন্য (ট্রিগার দিলে চালু হয়)।",
      ),
      PermissionGuideRow(
        titleBn = "২. অ্যাক্সেসিবিলিটি সার্ভিস",
        modeBn = "ম্যানুয়াল সেটিংস",
        detailBn = "স্ক্রিনে লেখা পড়া, টাচ, স্ক্রল ও টাইপ করার জন্য ইউজার নিজে চালু করবেন।",
      ),
      PermissionGuideRow(
        titleBn = "৩. ডিসপ্লে ওভার আদার অ্যাপস (Floating Icon)",
        modeBn = "ঐচ্ছিক / পলিসি সীমাবদ্ধ",
        detailBn = "বর্তমানে নিরাপদ Notification ট্রিগার সক্রিয়; ফ্লোটিং ওভারলে অনুমতি Play পলিসিতে সীমাবদ্ধ।",
      ),
      PermissionGuideRow(
        titleBn = "৪. কন্টাক্টস ও ফোন কল",
        modeBn = "READ_CONTACTS + নিরাপদ ACTION_DIAL",
        detailBn = "নম্বর খুঁজে Confirm শেষে ডায়ালার খোলে; CALL_PHONE/ANSWER_PHONE_CALLS বাদ দেওয়া হয়েছে।",
      ),
      PermissionGuideRow(
        titleBn = "৫. SMS ও নোটিফিকেশন অ্যাক্সেস",
        modeBn = "ACTION_SENDTO + ক্লিপবোর্ড রিপ্লাই",
        detailBn = "READ_SMS/SEND_SMS বা Notification Listener ছাড়াই নিরাপদ SMS ড্রাফট ও স্মার্ট রিপ্লাই চলে।",
      ),
      PermissionGuideRow(
        titleBn = "৬. লোকেশন (Weather / Maps)",
        modeBn = "পারমিশন ছাড়াই Maps Intent",
        detailBn = "Google Maps জায়গা খুঁজতে লোকেশন পারমিশন লাগে না; ব্যাকগ্রাউন্ড লোকেশন নেওয়া হয় না।",
      ),
      PermissionGuideRow(
        titleBn = "৭. ক্যামেরা ও স্টোরেজ/ফাইল",
        modeBn = "Zero-Permission Picker",
        detailBn = "ছবি নিতে Photo Picker, PDF/ফাইলে OpenDocument এবং ক্যামেরায় সিস্টেম Intent ব্যবহৃত হয়।",
      ),
    )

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
          imageVector = Icons.Filled.Security,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = "Elena / Ethan — ৭টি পারমিশন ও নিরাপত্তা নীতি",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      rows.forEach { row ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = row.titleBn,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = row.modeBn,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = row.detailBn,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text =
            "নিরাপত্তা টিপস: এই পারমিশনগুলো গভীর নিয়ন্ত্রণ দেয়; তাই সবসময় বিশ্বস্ত ও ভেরিফায়েড অ্যাপ ব্যবহার করুন এবং আর্থিক অ্যাপে অটো-ক্লিক বন্ধ রাখুন।",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.padding(10.dp),
        )
      }
    }
  }
}
