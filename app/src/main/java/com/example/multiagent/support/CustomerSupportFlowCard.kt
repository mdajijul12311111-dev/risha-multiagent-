package com.example.multiagent.support

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.net.URLEncoder
import java.util.Locale

data class SupportOrderDraft(
  val customerName: String,
  val address: String,
  val phone: String,
  val itemDetails: String,
)

/**
 * Local Play-safe Customer Support Knowledge Base & 5-step Order Flow helper.
 */
object CustomerSupportManager {
  private const val PREFS_NAME = "risa_support_kb"
  private const val KEY_KB_TEXT = "kb_text"
  private const val KEY_ORDERS = "saved_orders"
  private const val ORDER_DELIMITER = "\u001E"

  fun isOrderIntent(text: String): Boolean {
    val lower = text.lowercase(Locale.ROOT)
    val orderTokens =
      listOf("অর্ডার", "কিনতে", "কিনব", "বুক", "ডেলিভারি", "order", "buy", "purchase", "book")
    return orderTokens.any { lower.contains(it) }
  }

  fun findAnswerInKb(query: String, kbText: String): String? {
    val qWords =
      query
        .lowercase(Locale.ROOT)
        .split(Regex("[\\s,?.!।]+"))
        .map { it.trim() }
        .filter { it.length >= 2 }
    if (qWords.isEmpty() || kbText.isBlank()) return null

    val lines = kbText.lines().map { it.trim() }.filter { it.isNotEmpty() }
    return lines
      .map { line ->
        val lower = line.lowercase(Locale.ROOT)
        val score = qWords.count { lower.contains(it) }
        line to score
      }
      .filter { it.second > 0 }
      .maxByOrNull { it.second }
      ?.first
  }

  fun formatOrderSummary(order: SupportOrderDraft): String {
    return buildString {
      appendLine("নতুন অর্ডার — Elena / Ethan Support")
      appendLine("নাম: ${order.customerName.trim()}")
      appendLine("ফোন: ${order.phone.trim()}")
      appendLine("ঠিকানা: ${order.address.trim()}")
      if (order.itemDetails.isNotBlank()) {
        appendLine("পণ্য/বিবরণ: ${order.itemDetails.trim()}")
      }
    }.trim()
  }

  fun loadKb(context: Context): String {
    return runCatching {
        context.applicationContext
          .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
          .getString(KEY_KB_TEXT, "")
          .orEmpty()
      }
      .getOrDefault("")
  }

  fun saveKb(context: Context, text: String) {
    runCatching {
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_KB_TEXT, text.trim())
        .apply()
    }
  }

  fun loadSavedOrders(context: Context): List<String> {
    val raw =
      runCatching {
          context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ORDERS, "")
            .orEmpty()
        }
        .getOrDefault("")
    if (raw.isBlank()) return emptyList()
    return raw.split(ORDER_DELIMITER).filter { it.isNotBlank() }
  }

  fun appendOrder(context: Context, summary: String) {
    val updated = (listOf(summary) + loadSavedOrders(context)).take(20)
    runCatching {
      context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_ORDERS, updated.joinToString(ORDER_DELIMITER))
        .apply()
    }
  }

  fun shareOrderToApps(context: Context, summary: String): Boolean {
    return runCatching {
      val intent =
        Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_SUBJECT, "Elena / Ethan Support — New Order")
          putExtra(Intent.EXTRA_TEXT, summary)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(
        Intent.createChooser(intent, "অর্ডার পাঠান (WhatsApp / Sheets / Email)").apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
    }.isSuccess
  }

  fun sendOrderViaWhatsApp(context: Context, summary: String): Boolean {
    return runCatching {
      val encoded = URLEncoder.encode(summary, "UTF-8")
      val intent =
        Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$encoded")).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(intent)
    }.isSuccess
  }
}

/**
 * Dashboard card implementing the 3-part Customer Interface overview & 5-step Support/Order flow.
 */
@Composable
fun CustomerSupportFlowCard() {
  val context = LocalContext.current
  var kbText by remember { mutableStateOf(CustomerSupportManager.loadKb(context)) }
  var savedKbBanner by remember { mutableStateOf(false) }

  var custName by remember { mutableStateOf("") }
  var custPhone by remember { mutableStateOf("") }
  var custAddress by remember { mutableStateOf("") }
  var itemDetails by remember { mutableStateOf("") }
  var orderStatus by remember { mutableStateOf<String?>(null) }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().testTag("customer_support_flow_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.SupportAgent,
          contentDescription = "Elena / Ethan Support কাস্টমার ইন্টারফেস",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
        Text(
          text = "Elena / Ethan Support (৩-অংশ ও ৫-ধাপ)",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Text(
        text =
          "গ্রাহকের স্ক্রিন ৩টি অংশে সাজানো: (১) ওপরের Header — লোগো, Elena / Ethan Support ও সবুজ Online ব্যাজ, (২) মাঝের Conversation Area — চ্যাট বাবল ও ঘূর্ণায়মান Voice Orb, (৩) নিচের Input Bar — মাইক, কিবোর্ড ও ছবি/PDF বাটন।",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "৫ ধাপের কাস্টমার সার্ভিস ফ্লো:",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text =
              "১. গ্রহণ (বাংলা STT) • ২. তথ্য খোঁজা (আপনার Knowledge Base/PDF) • ৩. সিদ্ধান্ত (তথ্য উত্তর বা অর্ডারের নাম/ঠিকানা/ফোন সংগ্রহ) • ৪. ডেটা সেভ ও WhatsApp/Sheets শেয়ার • ৫. বাংলা TTS কণ্ঠে উত্তর শোনানো।",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
          imageVector = Icons.Outlined.Description,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.secondary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "লোকাল Knowledge Base (পণ্যের দাম ও নিয়ম)",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      OutlinedTextField(
        value = kbText,
        onValueChange = {
          kbText = it
          savedKbBanner = false
        },
        placeholder = { Text("উদাহরণ: টি-শার্ট দাম ৪৫০ টাকা | ডেলিভারি চার্জ ঢাকার ভিতরে ৬০ টাকা") },
        minLines = 2,
        modifier = Modifier.fillMaxWidth().testTag("support_kb_input"),
      )

      OutlinedButton(
        onClick = {
          CustomerSupportManager.saveKb(context, kbText)
          savedKbBanner = true
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("support_save_kb_button"),
      ) {
        Text(if (savedKbBanner) "Knowledge Base সেভ হয়েছে!" else "Knowledge Base সেভ করুন")
      }

      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
          imageVector = Icons.Outlined.ShoppingBag,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.tertiary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "দ্রুত অর্ডার ক্যাপচার → WhatsApp / Share",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      OutlinedTextField(
        value = custName,
        onValueChange = { custName = it },
        label = { Text("গ্রাহকের নাম") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("support_order_name_input"),
      )
      OutlinedTextField(
        value = custPhone,
        onValueChange = { custPhone = it },
        label = { Text("ফোন নম্বর") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("support_order_phone_input"),
      )
      OutlinedTextField(
        value = custAddress,
        onValueChange = { custAddress = it },
        label = { Text("ঠিকানা") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("support_order_address_input"),
      )
      OutlinedTextField(
        value = itemDetails,
        onValueChange = { itemDetails = it },
        label = { Text("পণ্য ও পরিমাণ") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("support_order_item_input"),
      )

      orderStatus?.let { msg ->
        Text(
          text = msg,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = {
            if (custName.isBlank() || custPhone.isBlank() || custAddress.isBlank()) {
              orderStatus = "নাম, ফোন ও ঠিকানা পূরণ করুন।"
              return@OutlinedButton
            }
            val summary =
              CustomerSupportManager.formatOrderSummary(
                SupportOrderDraft(custName, custAddress, custPhone, itemDetails)
              )
            CustomerSupportManager.appendOrder(context, summary)
            val sent = CustomerSupportManager.sendOrderViaWhatsApp(context, summary)
            orderStatus =
              if (sent) "অর্ডার সেভ হয়েছে ও WhatsApp খোলা হয়েছে।"
              else "অর্ডার লোকালি সেভ হয়েছে (WhatsApp পাওয়া যায়নি)।"
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("support_order_whatsapp_button"),
        ) {
          Text("WhatsApp-এ পাঠান")
        }

        Button(
          onClick = {
            if (custName.isBlank() || custPhone.isBlank() || custAddress.isBlank()) {
              orderStatus = "নাম, ফোন ও ঠিকানা পূরণ করুন।"
              return@Button
            }
            val summary =
              CustomerSupportManager.formatOrderSummary(
                SupportOrderDraft(custName, custAddress, custPhone, itemDetails)
              )
            CustomerSupportManager.appendOrder(context, summary)
            CustomerSupportManager.shareOrderToApps(context, summary)
            orderStatus = "অর্ডার সেভ হয়েছে এবং শেয়ার শিট খোলা হয়েছে।"
          },
          modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("support_order_share_button"),
        ) {
          Icon(
            imageVector = Icons.Outlined.Share,
            contentDescription = "অর্ডার শেয়ার করুন",
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text("শেয়ার/Sheets")
        }
      }

      Text(
        text =
          "নোট: Google Sheets-এ স্বয়ংক্রিয় ক্লাউড সিঙ্কের জন্য আলাদা ব্যাকএন্ড Webhook/OAuth প্রয়োজন; এই অ্যাপে অর্ডার লোকালি সেভ হয় এবং জিরো-পারমিশন শেয়ার/WhatsApp দিয়ে সাথে সাথে পাঠানো যায়।",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
