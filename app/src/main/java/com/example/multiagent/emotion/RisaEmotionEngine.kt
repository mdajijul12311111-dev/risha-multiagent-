package com.example.multiagent.emotion

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Calendar
import java.util.Locale

enum class RisaEmotion(
  val labelBn: String,
  val summaryBn: String,
  val pitchHint: Float,
  val rateHint: Float,
  val promptDirective: String,
) {
  EMPATHY(
    labelBn = "সহানুভূতি (Empathy)",
    summaryBn = "ক্লান্তি, কষ্ট বা ভয়ের কথা বুঝে শান্ত ও সান্ত্বনাদায়ক উত্তর।",
    pitchHint = 0.94f,
    rateHint = 0.90f,
    promptDirective = "Respond with gentle empathy, warmth, and reassuring calmness.",
  ),
  WIT(
    labelBn = "রসবোধ ও মজা (Wit & Sarcasm)",
    summaryBn = "হালকা বুদ্ধিদীপ্ত রসিকতা (যেমন গভীর রাতে বা কম ব্যাটারিতে মৃদু খোঁটা)।",
    pitchHint = 1.05f,
    rateHint = 1.02f,
    promptDirective =
      "Use tasteful, light-hearted wit and friendly humor (stay respectful and helpful).",
  ),
  ENTHUSIASM(
    labelBn = "উৎসাহ ও আনন্দ (Enthusiasm)",
    summaryBn = "সাফল্য বা ভালো খবরে প্রাণবন্ত কণ্ঠে অভিনন্দন।",
    pitchHint = 1.12f,
    rateHint = 1.08f,
    promptDirective = "Celebrate warmly with upbeat enthusiasm and encouraging energy.",
  ),
  PROFESSIONAL(
    labelBn = "গম্ভীর ও পেশাদারিত্ব (Professional)",
    summaryBn = "অফিস ইমেইল, কোডিং বা জরুরি কাজে রসিকতা ছাড়া নিখুঁত উত্তর।",
    pitchHint = 1.00f,
    rateHint = 0.98f,
    promptDirective = "Be strictly crisp, accurate, serious, and professional with zero jokes.",
  ),
  CAUTION(
    labelBn = "সতর্কতা ও উদ্বেগ (Caution / Alert)",
    summaryBn = "ব্যাটারি কম, ইন্টারনেট বিচ্ছিন্ন বা বিপজ্জনক কমান্ডে সতর্কবার্তা।",
    pitchHint = 0.96f,
    rateHint = 0.95f,
    promptDirective = "Prioritize clear, calm safety warnings and verify before risky actions.",
  ),
  INFINITE_PATIENCE(
    labelBn = "অসীম ধৈর্য (Infinite Patience)",
    summaryBn = "রাগারাগি বা একই প্রশ্ন বারবার করলেও বিরক্ত না হয়ে ভদ্র উত্তর।",
    pitchHint = 0.98f,
    rateHint = 0.94f,
    promptDirective =
      "Stay infinitely patient, polite, and non-defensive even if the user is upset or repeats questions.",
  ),
}

object RisaEmotionEngine {

  fun detectEmotion(
    context: Context?,
    rawText: String,
    repeatedQuestion: Boolean = false,
  ): RisaEmotion {
    val batteryPct = context?.let { readBatteryPercent(it) } ?: -1
    val isOffline = context?.let { isNetworkOffline(it) } ?: false
    val hourOfDay = runCatching { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }.getOrDefault(12)
    return detectEmotionFromSignals(
      rawText = rawText,
      repeatedQuestion = repeatedQuestion,
      batteryPercent = batteryPct,
      isOffline = isOffline,
      hourOfDay = hourOfDay,
    )
  }

  internal fun detectEmotionFromSignals(
    rawText: String,
    repeatedQuestion: Boolean = false,
    batteryPercent: Int = -1,
    isOffline: Boolean = false,
    hourOfDay: Int = 12,
  ): RisaEmotion {
    val lower = rawText.trim().lowercase(Locale.ROOT)

    // ১. সতর্কতা (বিপজ্জনক কমান্ড / ইন্টারনেট বন্ধ / ব্যাটারি খুব কম)
    val riskyTokens =
      listOf(
        "সব ফাইল ডিলিট",
        "ফরম্যাট",
        "ফ্যাক্টরি রিসেট",
        "delete all",
        "format",
        "factory reset",
        "wipe",
      )
    if (riskyTokens.any { lower.contains(it) } || isOffline) {
      return RisaEmotion.CAUTION
    }

    // ২. অসীম ধৈর্য (রাগ বা একই প্রশ্ন পুনরাবৃত্তি)
    val angerTokens =
      listOf("রাগ", "বিরক্ত", "বোকা", "কিছুই হয়নি", "আবার বলছি", "stupid", "angry", "annoying", "useless")
    if (repeatedQuestion || angerTokens.any { lower.contains(it) }) {
      return RisaEmotion.INFINITE_PATIENCE
    }

    // ৩. সহানুভূতি (ক্লান্ত / কষ্ট / ভয় / মন ভালো নেই)
    val empathyTokens =
      listOf(
        "ক্লান্ত",
        "কষ্ট",
        "ভয়",
        "ভয়",
        "মন খারাপ",
        "মনটা ভালো নেই",
        "মন ভালো নেই",
        "ভালো নেই",
        "টেনশন",
        "অসুস্থ",
        "tired",
        "sad",
        "stressed",
        "scared",
      )
    if (empathyTokens.any { lower.contains(it) }) {
      return RisaEmotion.EMPATHY
    }

    // ৪. পেশাদারিত্ব (ইমেইল / কোডিং / আবেদন / জরুরি কাজ)
    val proTokens =
      listOf(
        "ইমেইল",
        "অফিস",
        "কোড",
        "দরখাস্ত",
        "application",
        "email",
        "code",
        "coding",
        "report",
        "জরুরি",
        "প্রফেশনাল",
      )
    if (proTokens.any { lower.contains(it) }) {
      return RisaEmotion.PROFESSIONAL
    }

    // ৫. উৎসাহ ও আনন্দ (সাফল্য / ভালো খবর)
    val joyTokens =
      listOf("সফল", "পাস করেছি", "জিতেছি", "দারুণ", "চাকরি পেয়েছি", "ভালো খবর", "won", "awesome", "passed", "great news")
    if (joyTokens.any { lower.contains(it) }) {
      return RisaEmotion.ENTHUSIASM
    }

    // ৬. রসবোধ ও মজা (হাসির কথা বা গভীর রাত + কম ব্যাটারি)
    val witTokens = listOf("মজা", "জোক", "হাসি", "বোরিং", "joke", "funny", "bored")
    if (witTokens.any { lower.contains(it) } || (hourOfDay in 1..4) || (batteryPercent in 1..19)) {
      return RisaEmotion.WIT
    }

    return RisaEmotion.INFINITE_PATIENCE
  }

  fun buildSystemEmotionDirective(emotion: RisaEmotion, batteryPercent: Int = -1): String {
    val batteryNote =
      if (emotion == RisaEmotion.WIT && batteryPercent in 1..19) {
        " You may lightly joke that the phone battery is under 20% ($batteryPercent%)."
      } else {
        ""
      }
    return "[Emotion: ${emotion.name}] ${emotion.promptDirective}$batteryNote"
  }

  fun readBatteryPercent(context: Context): Int {
    return runCatching {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
      }
      .getOrDefault(-1)
  }

  private fun isNetworkOffline(context: Context): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
          ?: return false
        val network = cm.activeNetwork ?: return true
        val caps = cm.getNetworkCapabilities(network) ?: return true
        !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      }
      .getOrDefault(false)
  }
}

@Composable
fun EmotionEngineCard(currentEmotion: RisaEmotion, modifier: Modifier = Modifier) {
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
        text = "Elena / Ethan — ৬টি আচরণগত ইমোশন ইঞ্জিন",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      RisaEmotion.entries.forEach { emotion ->
        val isActive = emotion == currentEmotion
        Surface(
          color =
            if (isActive) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
          shape = MaterialTheme.shapes.small,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = emotion.labelBn,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                color =
                  if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
                  else MaterialTheme.colorScheme.onSurface,
              )
              if (isActive) {
                Text(
                  text = "সক্রিয়",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
            Text(
              text = emotion.summaryBn,
              style = MaterialTheme.typography.bodySmall,
              color =
                if (isActive) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
