package com.example.multiagent.today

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

enum class TodayCapabilityMode(val labelBn: String) {
  READY_DIRECT("সরাসরি প্রস্তুত"),
  CONFIRM_REQUIRED("Confirm আবশ্যক"),
  NEEDS_BRIDGE_OR_API("আলাদা ব্রিজ/API"),
  NOT_ALWAYS_ON("সর্বক্ষণ নয়"),
}

data class TodayFeatureSpec(
  val titleBn: String,
  val groupBn: String,
  val mode: TodayCapabilityMode,
  val noteBn: String,
)

object TodayRishaSpec {
  val features =
    listOf(
      TodayFeatureSpec(
        titleBn = "ভয়েস ট্রিগার",
        groupBn = "Voice & UI",
        mode = TodayCapabilityMode.NOT_ALWAYS_ON,
        noteBn = "Tap-to-Listen ও Floating বাটন; একটানা wake-word নয়।",
      ),
      TodayFeatureSpec(
        titleBn = "ইমেইল/মেসেজ ড্রাফট",
        groupBn = "Communication",
        mode = TodayCapabilityMode.CONFIRM_REQUIRED,
        noteBn = "সরাসরি না পাঠিয়ে ড্রাফট ও Confirm।",
      ),
      TodayFeatureSpec(
        titleBn = "অ্যাপ খোলা ও স্ক্রিন কন্ট্রোল",
        groupBn = "Device Control",
        mode = TodayCapabilityMode.READY_DIRECT,
        noteBn = "Accessibility ও Intent দিয়ে কাজ।",
      ),
      TodayFeatureSpec(
        titleBn = "অ্যালার্ম, টাইমার ও ভলিউম",
        groupBn = "Productivity",
        mode = TodayCapabilityMode.READY_DIRECT,
        noteBn = "AlarmClock ও AudioManager দিয়ে সেট।",
      ),
      TodayFeatureSpec(
        titleBn = "PC ফাইল / PDF / স্মার্ট হোম",
        groupBn = "Bridge & IoT",
        mode = TodayCapabilityMode.NEEDS_BRIDGE_OR_API,
        noteBn = "আলাদা Desktop ব্রিজ বা IoT API ছাড়া হবে না।",
      ),
    )
}

@Composable
fun TodayRishaSpecCard(
  modifier: Modifier = Modifier,
  features: List<TodayFeatureSpec> = TodayRishaSpec.features,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier.fillMaxWidth().testTag("today_risha_spec_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "আজকের বাস্তব ফিচার তালিকা",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )

      features.forEach { feature ->
        val badgeColor =
          when (feature.mode) {
            TodayCapabilityMode.READY_DIRECT -> MaterialTheme.colorScheme.tertiary
            TodayCapabilityMode.CONFIRM_REQUIRED -> MaterialTheme.colorScheme.secondary
            TodayCapabilityMode.NOT_ALWAYS_ON -> MaterialTheme.colorScheme.primary
            TodayCapabilityMode.NEEDS_BRIDGE_OR_API -> MaterialTheme.colorScheme.error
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
                text = "${feature.titleBn} · ${feature.groupBn}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = feature.mode.labelBn,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeColor,
              )
            }
            Text(
              text = feature.noteBn,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
