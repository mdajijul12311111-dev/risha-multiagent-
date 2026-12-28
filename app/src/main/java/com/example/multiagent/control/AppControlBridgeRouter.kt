package com.example.multiagent.control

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
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Launch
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
import java.util.Locale

enum class AppControlBridge(
  val titleBn: String,
  val statusBn: String,
  val detailBn: String,
) {
  ACCESSIBILITY_SERVICE(
    titleBn = "১. Accessibility Service (স্ক্রিন টাচ ও স্ক্রল)",
    statusBn = "সক্রিয় (পারমিশনসহ)",
    detailBn =
      "নিজস্ব কমান্ড ছাড়া অ্যাপে (যেমন Facebook) ক্লিক, টাইপ ও স্ক্রল করে। বিকাশ/নগদের মতো আর্থিক অ্যাপে নিরাপত্তার জন্য স্বয়ংক্রিয় লেনদেন ব্লক রাখা হয়।",
  ),
  APP_INTENT_DEEP_LINK(
    titleBn = "২. App Intents & Deep Links",
    statusBn = "সক্রিয় (Android Native)",
    detailBn =
      "YouTube সার্চ, Google Maps, Camera, Calendar ইভেন্ট ড্রাফট, Alarm, Timer ও Settings প্যানেল মুহূর্তেই নিরাপদ Intent দিয়ে খোলে।",
  ),
  THIRD_PARTY_API(
    titleBn = "৩. Third-Party APIs (OAuth / Cloud)",
    statusBn = "আলাদা OAuth প্রয়োজন",
    detailBn =
      "Gmail, Spotify বা Google Calendar-এ ব্যাকগ্রাউন্ডে সরাসরি কাজ করতে সংশ্লিষ্ট অ্যাপের আলাদা OAuth অনুমতি ও ক্লাউড ব্যাকএন্ড সংযোগ দরকার।",
  ),
  OS_AUTOMATION_BRIDGE(
    titleBn = "৪. OS Automation (Windows / Mac / iOS)",
    statusBn = "ডেস্কটপ ব্রিজ প্রয়োজন",
    detailBn =
      "Windows (PyAutoGUI/CMD) বা macOS/iOS (Shortcuts/AppleScript)-এ নিয়ন্ত্রণের জন্য আলাদা কম্পিউটার এজেন্ট প্রয়োজন; Android অ্যাপ সরাসরি PC চালায় না।",
  ),
}

data class BridgeRouteDecision(
  val bridge: AppControlBridge,
  val isFinancialSafetyBlocked: Boolean = false,
  val noteBn: String,
)

object AppControlBridgeRouter {

  private val financialAppTokens = listOf("বিকাশ", "bkash", "নগদ", "nagad", "রকেট", "rocket", "bank", "ব্যাংক")

  fun classify(rawCommand: String): BridgeRouteDecision {
    val lower = rawCommand.trim().lowercase(Locale.ROOT)
    val isFinancial = financialAppTokens.any { lower.contains(it) }
    if (isFinancial) {
      return BridgeRouteDecision(
        bridge = AppControlBridge.ACCESSIBILITY_SERVICE,
        isFinancialSafetyBlocked = true,
        noteBn =
          "আর্থিক অ্যাপ (bKash/Nagad/ব্যাংক) নিরাপত্তা গার্ড: Elena / Ethan স্বয়ংক্রিয় পেমেন্ট বা পিন টাইপ করে না।",
      )
    }
    return when {
      lower.contains("windows") ||
        lower.contains("mac") ||
        lower.contains("pc") ||
        lower.contains("alt+f4") ||
        lower.contains("ctrl+c") ||
        lower.contains("সফটওয়্যার ইনস্টল") ||
        lower.contains("শাটডাউন") ->
        BridgeRouteDecision(
          bridge = AppControlBridge.OS_AUTOMATION_BRIDGE,
          noteBn = "পিসি/ম্যাক কন্ট্রোলের জন্য আলাদা ডেস্কটপ ব্রিজ প্রয়োজন।",
        )
      lower.contains("spotify") ||
        lower.contains("gmail api") ||
        lower.contains("google calendar api") ||
        lower.contains("ব্যাকগ্রাউন্ডে ইমেইল") ->
        BridgeRouteDecision(
          bridge = AppControlBridge.THIRD_PARTY_API,
          noteBn = "ব্যাকগ্রাউন্ড API কাজের জন্য আলাদা OAuth সংযোগ প্রয়োজন।",
        )
      lower.contains("ইউটিউব") ||
        lower.contains("youtube") ||
        lower.contains("ম্যাপ") ||
        lower.contains("maps") ||
        lower.contains("ক্যামেরা") ||
        lower.contains("camera") ||
        lower.contains("ক্যালেন্ডার") ||
        lower.contains("calendar") ||
        lower.contains("অ্যালার্ম") ||
        lower.contains("alarm") ||
        lower.contains("টাইমার") ||
        lower.contains("timer") ||
        lower.contains("ওয়াই-ফাই") ||
        lower.contains("wifi") ||
        lower.contains("ব্লুটুথ") ||
        lower.contains("bluetooth") ||
        lower.contains("টর্চ") ||
        lower.contains("torch") ||
        lower.contains("ব্রাইটনেস") ||
        lower.contains("brightness") ->
        BridgeRouteDecision(
          bridge = AppControlBridge.APP_INTENT_DEEP_LINK,
          noteBn = "Android Intent / Deep Link দিয়ে নিরাপদে চালু হবে।",
        )
      else ->
        BridgeRouteDecision(
          bridge = AppControlBridge.ACCESSIBILITY_SERVICE,
          noteBn = "প্রয়োজনে Accessibility Service (স্ক্রিন টাচ/টাইপ/স্ক্রল) ব্যবহার করবে।",
        )
    }
  }
}

@Composable
fun FourBridgeControlCard(modifier: Modifier = Modifier) {
  val icons: Map<AppControlBridge, ImageVector> =
    mapOf(
      AppControlBridge.ACCESSIBILITY_SERVICE to Icons.Filled.AccessibilityNew,
      AppControlBridge.APP_INTENT_DEEP_LINK to Icons.Filled.Launch,
      AppControlBridge.THIRD_PARTY_API to Icons.Filled.CloudQueue,
      AppControlBridge.OS_AUTOMATION_BRIDGE to Icons.Filled.DesktopWindows,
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
      Text(
        text = "Elena / Ethan — ৪টি অ্যাপ কন্ট্রোল সেতু (Control Bridges)",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      AppControlBridge.entries.forEach { bridge ->
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = icons[bridge] ?: Icons.Filled.Launch,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = bridge.titleBn,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
            }
            Text(
              text = bridge.statusBn,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = bridge.detailBn,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
