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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class SystemDoorItem(
  val icon: ImageVector,
  val title: String,
  val status: String,
  val detail: String,
)

@Composable
fun SystemDoorsStatusCard(modifier: Modifier = Modifier) {
  val doors =
    listOf(
      SystemDoorItem(
        icon = Icons.Filled.AccessibilityNew,
        title = "১. Accessibility Service",
        status = "সক্রিয় (অনুমতি দিলে)",
        detail =
          "Elena / Ethan স্ক্রিনের লেখা পড়তে, স্ক্রল করতে এবং নির্দিষ্ট X, Y অবস্থানে ট্যাপ/ক্লিক করতে পারে।",
      ),
      SystemDoorItem(
        icon = Icons.Filled.Settings,
        title = "২. System Settings API",
        status = "সক্রিয়",
        detail =
          "Wi-Fi প্যানেল, Bluetooth, টর্চলাইট, মিডিয়া ভলিউম এবং ডিসপ্লে/ব্রাইটনেস সেটিংস খোলে।",
      ),
      SystemDoorItem(
        icon = Icons.Filled.Notifications,
        title = "৩. Notification Listener",
        status = "সীমাবদ্ধ (যুক্ত নয়)",
        detail =
          "অন্য অ্যাপের সব নোটিফিকেশন অটো-পড়া ও রিপ্লাই দেওয়ার জন্য আলাদা স্পেশাল অনুমতি ও পার্সোনাল বিল্ড দরকার; বর্তমানে ক্লিপবোর্ড স্মার্ট রিপ্লাই নিরাপদভাবে কাজ করে।",
      ),
      SystemDoorItem(
        icon = Icons.Filled.Terminal,
        title = "৪. OS Terminal / Shell (PC)",
        status = "ডেস্কটপ ব্রিজ প্রয়োজন",
        detail =
          "Android অ্যাপ সরাসরি Windows বা Mac-এ সফটওয়্যার ইনস্টল, ফাইল ডিলিট বা শাটডাউন করতে পারে না; আলাদা PC এজেন্ট প্রয়োজন।",
      ),
    )

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Elena / Ethan — ৪টি সিস্টেম কন্ট্রোল দরজা",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      doors.forEach { door ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = door.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = door.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = door.status,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
              )
            }
            Text(
              text = door.detail,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      Text(
        text =
          "নোট: লাইভ কল বর্তমানে টার্ন-ভিত্তিক STT/TTS ও ইন্টারাপ্ট (নেটিভ WebRTC ফুল-ডুপ্লেক্স নয়) এবং মেমোরি ডিভাইসে লোকালি সেভ থাকে (ক্লাউড Vector DB নয়)।",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
