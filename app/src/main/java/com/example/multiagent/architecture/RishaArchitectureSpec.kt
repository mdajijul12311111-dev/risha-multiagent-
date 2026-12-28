package com.example.multiagent.architecture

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

enum class LayerStatus(val labelBn: String) {
  IMPLEMENTED_ON_ANDROID("Android-এ সক্রিয়"),
  OPTIONAL_OR_FALLBACK("ঐচ্ছিক / ফলব্যাক"),
  REQUIRES_SEPARATE_LAYER("আলাদা লেয়ার প্রয়োজন"),
}

data class ArchitectureLayer(
  val layerName: String,
  val status: LayerStatus,
  val notesBn: String,
)

object RishaArchitectureSpec {
  val layers =
    listOf(
      ArchitectureLayer(
        layerName = "Speech-to-Text (STT)",
        status = LayerStatus.IMPLEMENTED_ON_ANDROID,
        notesBn = "bn-BD/en-US অন-ডিমান্ড ক্যাপচার, partial/final আলাদা করা এবং কল/মিডিয়া কনফ্লিক্ট ব্লক।",
      ),
      ArchitectureLayer(
        layerName = "LLM Brain & Guardrails",
        status = LayerStatus.OPTIONAL_OR_FALLBACK,
        notesBn = "কমান্ডে Step1Parser/Step1Guard অগ্রাধিকার; API না থাকলে বা ত্রুটি হলে লোকাল সংক্ষিপ্ত ফলব্যাক।",
      ),
      ArchitectureLayer(
        layerName = "OS Integration",
        status = LayerStatus.IMPLEMENTED_ON_ANDROID,
        notesBn = "Android-এ AccessibilityService, AlarmClock ও Settings Panel; Desktop নিয়ন্ত্রণে আলাদা এজেন্ট লাগে।",
      ),
      ArchitectureLayer(
        layerName = "TTS & Persona Mood",
        status = LayerStatus.IMPLEMENTED_ON_ANDROID,
        notesBn = "ছেলে/মেয়ে প্রোফাইল, মুড লক, Silent ফলব্যাক এবং তৎক্ষণাৎ stop()।",
      ),
      ArchitectureLayer(
        layerName = "Background Wake Word",
        status = LayerStatus.REQUIRES_SEPARATE_LAYER,
        notesBn = "ডিফল্ট Tap-to-Listen; সারাক্ষণ ওয়েক-ওয়ার্ড চালালে আলাদা লো-পাওয়ার মডিউল ও ব্যাটারি/নীতি যাচাই লাগে।",
      ),
    )

  data class ThreeLayerItem(
    val titleBn: String,
    val techBn: String,
    val status: LayerStatus,
    val detailBn: String,
  )

  val threeLayerBlueprint =
    listOf(
      ThreeLayerItem(
        titleBn = "১. ফ্রন্টএন্ড / UI Layer",
        techBn = "Jetpack Compose • Material 3",
        status = LayerStatus.IMPLEMENTED_ON_ANDROID,
        detailBn = "ঘূর্ণায়মান ও ডেসিবল-পালস ভয়েস অরব, Ask anything চ্যাট বক্স, ডিকটেশন, স্মার্ট রিপ্লাই, মেমোরি ও সেটিংস।",
      ),
      ThreeLayerItem(
        titleBn = "২. মিডলওয়্যার / OS Bridge & API Layer",
        techBn = "Android Intents • Services • AudioManager",
        status = LayerStatus.IMPLEMENTED_ON_ANDROID,
        detailBn = "AccessibilityService, নিরাপদ ACTION_DIAL/SENDTO, Wi-Fi/Bluetooth/Torch/Brightness সেটিংস, কল-কনফ্লিক্ট গার্ড ও ফোরগ্রাউন্ড মাইক্রোফোন সার্ভিস।",
      ),
      ThreeLayerItem(
        titleBn = "৩. ব্যাকএন্ড / Cloud Brain Layer",
        techBn = "Firebase AI (Gemini) • Local Fallbacks",
        status = LayerStatus.OPTIONAL_OR_FALLBACK,
        detailBn = "বাংলা/ইংরেজি/বাংলিশ উত্তর, ছবি Vision/OCR, ৬-ইমোশন ডাইরেক্টিভ, লোকাল প্রোফাইল মেমোরি এবং নেট না থাকলে অফলাইন ফলব্যাক।",
      ),
    )
}

@Composable
fun RishaArchitectureCard(
  modifier: Modifier = Modifier,
  layers: List<ArchitectureLayer> = RishaArchitectureSpec.layers,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    shape = MaterialTheme.shapes.medium,
    modifier = modifier.fillMaxWidth().testTag("architecture_spec_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = "Elena / Ethan — ৩-স্তরের আর্কিটেকচার ব্লুপ্রিন্ট",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )

      RishaArchitectureSpec.threeLayerBlueprint.forEach { tier ->
        val tierColor =
          when (tier.status) {
            LayerStatus.IMPLEMENTED_ON_ANDROID -> MaterialTheme.colorScheme.tertiary
            LayerStatus.OPTIONAL_OR_FALLBACK -> MaterialTheme.colorScheme.secondary
            LayerStatus.REQUIRES_SEPARATE_LAYER -> MaterialTheme.colorScheme.error
          }
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = tier.titleBn,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = tier.status.labelBn,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = tierColor,
              )
            }
            Text(
              text = tier.techBn,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = tier.detailBn,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }

      Text(
        text = "সাব-মডিউল আর্কিটেকচার স্ট্যাটাস",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )

      layers.forEach { layer ->
        val badgeColor =
          when (layer.status) {
            LayerStatus.IMPLEMENTED_ON_ANDROID -> MaterialTheme.colorScheme.tertiary
            LayerStatus.OPTIONAL_OR_FALLBACK -> MaterialTheme.colorScheme.secondary
            LayerStatus.REQUIRES_SEPARATE_LAYER -> MaterialTheme.colorScheme.error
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
                text = layer.layerName,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = layer.status.labelBn,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = badgeColor,
              )
            }
            Text(
              text = layer.notesBn,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
