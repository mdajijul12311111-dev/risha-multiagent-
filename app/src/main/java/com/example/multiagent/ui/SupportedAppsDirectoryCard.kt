package com.example.multiagent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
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

private data class SupportedAppGroup(
  val titleBn: String,
  val appsBn: String,
  val supportNoteBn: String,
)

@Composable
fun SupportedAppsDirectoryCard(modifier: Modifier = Modifier) {
  val groups =
    listOf(
      SupportedAppGroup(
        titleBn = "যোগাযোগ ও মেসেজিং",
        appsBn = "WhatsApp • Messenger • Telegram • Phone • SMS • Gmail",
        supportNoteBn = "নিরাপদ প্রিফিল ড্রাফট/ডায়ালার ও Confirm ডায়ালগসহ চলে; সরাসরি অটো-সেন্ড বন্ধ।",
      ),
      SupportedAppGroup(
        titleBn = "বিনোদন ও মিডিয়া",
        appsBn = "YouTube • Spotify / Music Player",
        supportNoteBn = "YouTube সরাসরি সার্চ Intent দিয়ে খোলে; Spotify কন্ট্রোলে মিডিয়া/OAuth API লাগে।",
      ),
      SupportedAppGroup(
        titleBn = "দৈনন্দিন ও নেভিগেশন",
        appsBn = "Google Maps • Clock • Calendar • Camera • Gallery",
        supportNoteBn = "সবগুলো zero-permission Android Intent দিয়ে দ্রুত ও নিরাপদে খোলে।",
      ),
      SupportedAppGroup(
        titleBn = "ব্রাউজার ও সিস্টেম সেটিংস",
        appsBn = "Google Chrome • Wi-Fi • Bluetooth • Torchlight • Volume • Brightness • DND",
        supportNoteBn = "Android System Settings API / Panel ও Torch API দিয়ে নিয়ন্ত্রিত হয়।",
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
          imageVector = Icons.Filled.Apps,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = "Elena / Ethan — সমর্থিত অ্যাপসমূহ (Supported Apps)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      groups.forEach { group ->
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
              text = group.titleBn,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = group.appsBn,
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.Medium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = group.supportNoteBn,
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
            "দ্রষ্টব্য: বিকাশ, নগদ, রকেট বা ব্যাংকিং অ্যাপের Screen Security ও আর্থিক নিরাপত্তার কারণে Elena / Ethan কখনোই ভেতরে ঢুকে পিন কোড দেওয়া বা টাকা লেনদেন করে না।",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.padding(10.dp),
        )
      }
    }
  }
}
