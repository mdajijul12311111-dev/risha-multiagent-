package com.example.multiagent.call

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.TelecomManager
import androidx.core.content.ContextCompat
import com.example.multiagent.master.ContactResolver
import java.util.Locale

enum class CallIntentType {
  OUTBOUND_DIAL,
  WHATSAPP_CALL,
  INCOMING_ANSWER,
  INCOMING_REJECT,
}

data class CallCommandRequest(
  val type: CallIntentType,
  val rawTarget: String = "",
  val useSpeaker: Boolean = false,
)

data class ContactCandidate(
  val name: String,
  val number: String,
  val label: String,
)

data class PendingCallConfirmation(
  val query: String,
  val candidates: List<ContactCandidate>,
  val selectedIndex: Int = 0,
  val useSpeaker: Boolean = false,
  val isWhatsApp: Boolean = false,
  val voiceVerified: Boolean = true,
  val voiceNoteBn: String = "",
  val missingContactsPermission: Boolean = false,
)

object VoiceCallControlManager {

  private val wakePrefixes =
    listOf(
      "hey elena",
      "hey ethan",
      "হেই এলেনা",
      "হেই ইথান",
      "elena",
      "ethan",
      "এলেনা",
      "ইথান",
      "হেই রিশা",
      "হেই রিহাদ",
      "hey risha",
      "hey rihad",
      "hey risa",
      "রিশা",
      "রিহাদ",
      "risha",
      "risa",
      "rihad",
      "rishad",
    )

  private fun stripLeadingWake(text: String): String {
    var out = text.trim()
    for (prefix in wakePrefixes) {
      if (out.lowercase(Locale.ROOT).startsWith(prefix)) {
        out = out.substring(prefix.length).trim().trimStart(',', '।', '-', ':').trim()
        break
      }
    }
    return out
  }

  fun parseCallCommand(rawText: String): CallCommandRequest? {
    val cleaned = stripLeadingWake(rawText)
    if (cleaned.isBlank()) return null
    val lower = cleaned.lowercase(Locale.ROOT)
    val useSpeaker = lower.contains("স্পিকার") || lower.contains("speaker")

    // Incoming answer
    if (
      lower == "answer" ||
        lower.contains("answer call") ||
        lower.contains("রিসিভ করো") ||
        lower.contains("কল ধরো") ||
        lower.contains("ফোন ধরো")
    ) {
      return CallCommandRequest(type = CallIntentType.INCOMING_ANSWER, useSpeaker = true)
    }

    // Incoming reject
    if (
      lower == "reject" ||
        lower.contains("reject call") ||
        lower.contains("decline") ||
        lower.contains("কেটে দাও") ||
        lower.contains("কল কাটো") ||
        lower.contains("ফোন কাটো")
    ) {
      return CallCommandRequest(type = CallIntentType.INCOMING_REJECT)
    }

    val isWhatsApp =
      lower.contains("whatsapp") ||
        lower.contains("হোয়াটসঅ্যাপ") ||
        lower.contains("হোয়াটসঅ্যাপ")

    val hasCallVerb =
      lower.contains("কল দাও") ||
        lower.contains("কল করো") ||
        lower.contains("ফোন দাও") ||
        lower.contains("ফোন করো") ||
        Regex("\\bcall\\b").containsMatchIn(lower)

    if (!hasCallVerb) return null

    val target =
      cleaned
        .replace(Regex("(?i)(whatsapp|হোয়াটসঅ্যাপে|হোয়াটসঅ্যাপে|হোয়াটসঅ্যাপ|হোয়াটসঅ্যাপ)"), "")
        .replace(Regex("(?i)(স্পিকারে|স্পিকার|on speaker|speaker)"), "")
        .replace(Regex("(?i)(কল দাও|কল করো|ফোন দাও|ফোন করো|\\bcall\\b)"), "")
        .replace(Regex("(কে|এ|-এ)\\s*$"), "")
        .trim()

    if (target.isBlank()) return null

    return CallCommandRequest(
      type = if (isWhatsApp) CallIntentType.WHATSAPP_CALL else CallIntentType.OUTBOUND_DIAL,
      rawTarget = target,
      useSpeaker = useSpeaker,
    )
  }

  fun hasContactsPermission(context: Context): Boolean {
    return runCatching {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
          PackageManager.PERMISSION_GRANTED
      }
      .getOrDefault(false)
  }

  fun lookupMatchingContacts(context: Context, rawTarget: String, maxResults: Int = 6): List<ContactCandidate> {
    ContactResolver.extractDirectPhoneDigits(rawTarget)?.let { digits ->
      return listOf(ContactCandidate(name = digits, number = digits, label = "ডিরেক্ট নম্বর"))
    }
    if (!hasContactsPermission(context)) return emptyList()

    val queryName = ContactResolver.cleanQueryName(rawTarget)
    if (queryName.isBlank()) return emptyList()

    val seenNumbers = mutableSetOf<String>()
    val candidates = mutableListOf<ContactCandidate>()

    runCatching {
      context.contentResolver
        .query(
          ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
          arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE,
          ),
          "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
          arrayOf("%$queryName%"),
          "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
        )
        ?.use { cursor ->
          val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
          val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
          val typeIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)
          while (cursor.moveToNext() && candidates.size < maxResults) {
            val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
            val rawNum = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
            val cleanNum = rawNum.filterIndexed { i, c -> c.isDigit() || (c == '+' && i == 0) }
            if (cleanNum.length < 3 || !seenNumbers.add(cleanNum)) continue
            val typeLabel =
              if (typeIdx >= 0) {
                when (cursor.getInt(typeIdx)) {
                  ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE -> "মোবাইল"
                  ContactsContract.CommonDataKinds.Phone.TYPE_HOME -> "বাসা"
                  ContactsContract.CommonDataKinds.Phone.TYPE_WORK -> "অফিস"
                  else -> "ফোন"
                }
              } else {
                "ফোন"
              }
            candidates.add(
              ContactCandidate(
                name = name.ifBlank { cleanNum },
                number = cleanNum,
                label = typeLabel,
              )
            )
          }
        }
    }
    return candidates
  }

  /**
   * Google Play policy-compliant outbound call initiation using ACTION_DIAL (zero CALL_PHONE needed).
   * Passes Telecom speakerphone preference hint when requested.
   */
  fun openSafeDialer(context: Context, phoneNumber: String, useSpeaker: Boolean): String {
    val cleanDigits = phoneNumber.filterIndexed { i, c -> c.isDigit() || (c == '+' && i == 0) }
    if (cleanDigits.isBlank()) return "সঠিক ফোন নম্বর পাওয়া যায়নি।"
    val intent =
      Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanDigits")).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (useSpeaker) {
          putExtra(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true)
        }
      }
    return runCatching {
        context.startActivity(intent)
        val spk = if (useSpeaker) " (স্পিকার অনুরোধসহ)" else ""
        "নিরাপদ ডায়ালার খোলা হয়েছে: $cleanDigits$spk।"
      }
      .getOrElse { "ফোন ডায়ালার খোলা যায়নি।" }
  }

  /**
   * Opens WhatsApp chat deep-link safely without fragile blind Accessibility button tapping.
   */
  fun openWhatsAppDeepLink(context: Context, phoneNumber: String): String {
    val digitsOnly = phoneNumber.filter { it.isDigit() }
    if (digitsOnly.length < 6) return "WhatsApp-এর জন্য সঠিক নম্বর পাওয়া যায়নি।"
    val uri = Uri.parse("https://wa.me/$digitsOnly")
    val intent =
      Intent(Intent.ACTION_VIEW, uri).apply {
        setPackage("com.whatsapp")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
        context.startActivity(intent)
        "WhatsApp চ্যাট খোলা হয়েছে; UI পরিবর্তনের ঝুঁকি এড়াতে কল বাটন নিজে ট্যাপ করুন।"
      }
      .getOrElse {
        runCatching {
            context.startActivity(
              Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            "WhatsApp লিংক খোলা হয়েছে।"
          }
          .getOrElse { "WhatsApp অ্যাপ পাওয়া যায়নি।" }
      }
  }

  /**
   * Detects active cellular/VoIP ring or in-call audio state via AudioManager
   * without requiring restricted READ_PHONE_STATE permission.
   */
  fun isPhoneCallAudioActive(context: Context): Boolean {
    val audio =
      runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
        ?: return false
    return audio.mode == AudioManager.MODE_RINGTONE ||
      audio.mode == AudioManager.MODE_IN_CALL ||
      audio.mode == AudioManager.MODE_IN_COMMUNICATION
  }
}
