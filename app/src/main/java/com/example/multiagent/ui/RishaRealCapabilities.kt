package com.example.multiagent.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

data class CapabilityItem(
  val titleBn: String,
  val statusBn: String,
  val detailBn: String,
)

object RishaRealCapabilities {
  val items =
    listOf(
      CapabilityItem(
        titleBn = "ভয়েস কমান্ড ও লেখালেখি",
        statusBn = "সক্রিয়",
        detailBn = "বাংলা ও ইংরেজিতে কথা শুনে মেসেজ/ইমেইল ড্রাফট তৈরি, অনুবাদ এবং সংক্ষিপ্ত উত্তর দেওয়া।",
      ),
      CapabilityItem(
        titleBn = "অ্যাপ খোলা ও স্ক্রিন কন্ট্রোল",
        statusBn = "সক্রিয় (Accessibility)",
        detailBn = "অ্যাপ চালু করা, স্ক্রল, টেক্সট টাইপ, ব্যাক/হোম নেভিগেশন এবং দৃশ্যমান বাটনে ক্লিক।",
      ),
      CapabilityItem(
        titleBn = "নিরাপদ কল ও মেসেজ",
        statusBn = "Confirm আবশ্যক",
        detailBn = "সরাসরি কল বা মেসেজ না পাঠিয়ে আগে ডায়ালার/ড্রাফট ও Confirm প্রম্পট দেখানো।",
      ),
      CapabilityItem(
        titleBn = "সিস্টেম সেটিংস ও স্মার্ট হোম",
        statusBn = "সীমিত / পরোক্ষ",
        detailBn =
          "Wi-Fi বা Bluetooth সরাসরি বদলানোর বদলে সংশ্লিষ্ট Settings প্যানেল খুলে দেওয়া; পিসি বা স্মার্ট হোমের জন্য আলাদা ব্রিজ প্রয়োজন।",
      ),
    )
}

@Composable
fun RishaRealCapabilitiesCard(
  modifier: Modifier = Modifier,
  items: List<CapabilityItem> = RishaRealCapabilities.items,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier.fillMaxWidth().testTag("real_capabilities_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Elena ও Ethanের প্রকৃত সক্ষমতা",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )

      items.forEach { item ->
        val badgeColor =
          when {
            item.statusBn.contains("Confirm") -> MaterialTheme.colorScheme.secondary
            item.statusBn.contains("সীমিত") -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.tertiary
          }
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = item.titleBn,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = item.statusBn,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeColor,
              )
            }
            Text(
              text = item.detailBn,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
