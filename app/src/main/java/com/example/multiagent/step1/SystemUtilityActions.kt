package com.example.multiagent.step1

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import com.example.multiagent.system.SystemControlActions
import java.util.Locale

sealed class SystemUtilityRequest {
  data class AdjustVolume(val increase: Boolean) : SystemUtilityRequest()

  data object OpenInternetPanel : SystemUtilityRequest()

  data object OpenBluetoothSettings : SystemUtilityRequest()

  data class Search(val query: String, val onYoutube: Boolean) : SystemUtilityRequest()

  data class SetAlarm(val hour: Int, val minute: Int, val label: String) : SystemUtilityRequest()

  data class SetTimer(val seconds: Int, val label: String) : SystemUtilityRequest()

  data class ToggleTorch(val enabled: Boolean) : SystemUtilityRequest()

  data class OpenMaps(val query: String) : SystemUtilityRequest()

  data object OpenDisplaySettings : SystemUtilityRequest()

  data object OpenCamera : SystemUtilityRequest()

  data class OpenCalendarDraft(val title: String) : SystemUtilityRequest()

  data class OpenGmailDraft(val subject: String) : SystemUtilityRequest()

  data object OpenGallery : SystemUtilityRequest()

  data object OpenDndSettings : SystemUtilityRequest()
}

object SystemUtilityActions {
  fun parseRequest(rawText: String): SystemUtilityRequest? {
    val clean = rawText.trim().replace(Regex("\\s+"), " ")
    if (clean.isEmpty()) return null
    val lower = clean.lowercase(Locale.ROOT)

    if (lower.contains("ভলিউম") || lower.contains("volume")) {
      return when {
        lower.contains("বাড়া") ||
          lower.contains("বাড়া") ||
          lower.contains("বেশি") ||
          lower.contains("up") ||
          lower.contains("increase") -> SystemUtilityRequest.AdjustVolume(increase = true)
        lower.contains("কমা") ||
          lower.contains("কম") ||
          lower.contains("down") ||
          lower.contains("decrease") -> SystemUtilityRequest.AdjustVolume(increase = false)
        else -> null
      }
    }

    if (
      lower.contains("ওয়াই-ফাই") ||
        lower.contains("ওয়াইফাই") ||
        lower.contains("ওয়াইফাই") ||
        lower.contains("wifi") ||
        lower.contains("ইন্টারনেট প্যানেল")
    ) {
      return SystemUtilityRequest.OpenInternetPanel
    }

    if (lower.contains("ব্লুটুথ") || lower.contains("bluetooth")) {
      return SystemUtilityRequest.OpenBluetoothSettings
    }

    if (
      lower.contains("ব্রাইটনেস") ||
        lower.contains("আলো কমা") ||
        lower.contains("আলো বাড়া") ||
        lower.contains("আলো বাড়া") ||
        lower.contains("brightness") ||
        lower.contains("display settings")
    ) {
      return SystemUtilityRequest.OpenDisplaySettings
    }

    if (lower.contains("ক্যামেরা") || lower.contains("camera")) {
      return SystemUtilityRequest.OpenCamera
    }

    if (lower.contains("গ্যালারি") || lower.contains("gallery")) {
      return SystemUtilityRequest.OpenGallery
    }

    if (
      lower.contains("ডু নট ডিস্টার্ব") ||
        lower.contains("do not disturb") ||
        Regex("\\bdnd\\b").containsMatchIn(lower)
    ) {
      return SystemUtilityRequest.OpenDndSettings
    }

    if (lower.contains("জিমেইল") || lower.contains("gmail")) {
      return SystemUtilityRequest.OpenGmailDraft("Elena / Ethan Draft")
    }

    if (
      lower.contains("ক্যালেন্ডার") ||
        lower.contains("মিটিং সেট") ||
        lower.contains("calendar") ||
        lower.contains("schedule meeting")
    ) {
      val cleanTitle =
        clean
          .replace(Regex("(?i)(ক্যালেন্ডারে|ক্যালেন্ডার|মিটিং সেট করো|মিটিং সেট|calendar|schedule meeting|add event)"), " ")
          .replace(Regex("\\s+"), " ")
          .trim()
          .ifBlank { "Elena / Ethan Meeting" }
      return SystemUtilityRequest.OpenCalendarDraft(cleanTitle)
    }

    if (
      lower.contains("টর্চ") ||
        lower.contains("ফ্ল্যাশলাইট") ||
        lower.contains("torch") ||
        lower.contains("flashlight")
    ) {
      val turnOff =
        lower.contains("বন্ধ") || lower.contains("অফ") || lower.contains("off") || lower.contains("stop")
      return SystemUtilityRequest.ToggleTorch(enabled = !turnOff)
    }

    if (lower.contains("ম্যাপ") || lower.contains("maps") || lower.contains("রাস্তা দেখা")) {
      val query =
        clean
          .replace(Regex("(?i)(গুগল ম্যাপে|ম্যাপে|ম্যাপ|google maps|maps|রাস্তা দেখাও|রাস্তা দেখা|খোলো|দেখাও|খোঁজো|সার্চ করো)"), " ")
          .replace(Regex("\\s+"), " ")
          .trim()
      return if (query.isNotBlank()) SystemUtilityRequest.OpenMaps(query) else null
    }

    if (lower.contains("টাইমার") || lower.contains("timer")) {
      val digitsOnly = normalizeBanglaDigits(clean)
      val num = Regex("(\\d+)").find(digitsOnly)?.groupValues?.get(1)?.toIntOrNull() ?: 60
      val seconds =
        when {
          lower.contains("সেকেন্ড") || lower.contains("sec") -> num
          lower.contains("ঘণ্টা") || lower.contains("ঘন্টা") || lower.contains("hour") -> num * 3600
          else -> num * 60
        }.coerceAtLeast(1)
      return SystemUtilityRequest.SetTimer(seconds = seconds, label = "Risha Timer")
    }

    if (lower.contains("অ্যালার্ম") || lower.contains("alarm")) {
      val digitsOnly = normalizeBanglaDigits(clean)
      val timeMatch = Regex("(\\d{1,2})\\s*[:টা\\s]\\s*(\\d{1,2})").find(digitsOnly)
      val singleHourMatch = Regex("(\\d{1,2})").find(digitsOnly)
      val rawHour = timeMatch?.groupValues?.get(1)?.toIntOrNull()
        ?: singleHourMatch?.groupValues?.get(1)?.toIntOrNull()
        ?: 7
      val rawMinute = timeMatch?.groupValues?.get(2)?.toIntOrNull() ?: 0
      val isPm = lower.contains("pm") || lower.contains("রাত") || lower.contains("বিকাল") || lower.contains("সন্ধ্যা")
      val hour =
        if (isPm && rawHour in 1..11) rawHour + 12
        else rawHour.coerceIn(0, 23)
      val minute = rawMinute.coerceIn(0, 59)
      return SystemUtilityRequest.SetAlarm(hour = hour, minute = minute, label = "Risha Alarm")
    }

    if (
      (lower.contains("ইউটিউবে") || lower.contains("youtube")) &&
        (lower.contains("খোঁজ") || lower.contains("সার্চ") || lower.contains("search"))
    ) {
      val query =
        clean
          .replace(Regex("(?i)(ইউটিউবে|youtube|খোঁজো|খোঁজ|সার্চ করো|সার্চ|search)"), " ")
          .replace(Regex("\\s+"), " ")
          .trim()
      return if (query.isNotBlank()) SystemUtilityRequest.Search(query, onYoutube = true) else null
    }

    if (
      (lower.contains("গুগলে") || lower.contains("google")) &&
        (lower.contains("খোঁজ") || lower.contains("সার্চ") || lower.contains("search"))
    ) {
      val query =
        clean
          .replace(Regex("(?i)(গুগলে|google|খোঁজো|খোঁজ|সার্চ করো|সার্চ|search)"), " ")
          .replace(Regex("\\s+"), " ")
          .trim()
      return if (query.isNotBlank()) SystemUtilityRequest.Search(query, onYoutube = false) else null
    }

    return null
  }

  fun execute(context: Context, request: SystemUtilityRequest): String {
    return when (request) {
      is SystemUtilityRequest.AdjustVolume ->
        SystemControlActions.adjustMediaVolume(context, request.increase)
      SystemUtilityRequest.OpenInternetPanel -> SystemControlActions.openWifiPanel(context)
      SystemUtilityRequest.OpenBluetoothSettings ->
        SystemControlActions.openBluetoothSettings(context)
      is SystemUtilityRequest.Search -> searchWebOrYoutube(context, request.query, request.onYoutube)
      is SystemUtilityRequest.SetAlarm ->
        openAlarmSetter(context, request.hour, request.minute, request.label)
      is SystemUtilityRequest.SetTimer ->
        SystemControlActions.setTimer(context, request.seconds, request.label)
      is SystemUtilityRequest.ToggleTorch ->
        SystemControlActions.setTorchEnabled(context, request.enabled)
      is SystemUtilityRequest.OpenMaps -> SystemControlActions.openGoogleMaps(context, request.query)
      SystemUtilityRequest.OpenDisplaySettings ->
        SystemControlActions.openDisplayBrightnessSettings(context)
      SystemUtilityRequest.OpenCamera -> SystemControlActions.openCamera(context)
      is SystemUtilityRequest.OpenCalendarDraft ->
        SystemControlActions.openCalendarDraft(context, request.title)
      is SystemUtilityRequest.OpenGmailDraft ->
        SystemControlActions.openGmailDraft(context, request.subject)
      SystemUtilityRequest.OpenGallery -> SystemControlActions.openGallery(context)
      SystemUtilityRequest.OpenDndSettings -> SystemControlActions.openDndSettings(context)
    }
  }

  fun adjustMediaVolume(context: Context, increase: Boolean): String {
    val audio =
      runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
        ?: return "অডিও কন্ট্রোল পাওয়া যায়নি।"
    val direction = if (increase) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
    audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    return if (increase) "ভলিউম বাড়ানো হয়েছে।" else "ভলিউম কমানো হয়েছে।"
  }

  fun openQuickSettingsOrWifi(context: Context): String {
    val intent =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
          Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(intent)
        "ইন্টারনেট ও ওয়াই-ফাই প্যানেল খুলে দেওয়া হয়েছে।"
      }
      .getOrElse { "ইন্টারনেট বা ওয়াই-ফাই প্যানেল খোলা যায়নি।" }
  }

  fun searchWebOrYoutube(context: Context, query: String, onYoutube: Boolean): String {
    val clean = query.trim()
    if (clean.isBlank()) return "কী সার্চ করবেন তা স্পষ্ট বলুন।"
    return if (onYoutube) {
      val ytIntent =
        Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(clean)}"),
          )
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      runCatching {
          context.startActivity(ytIntent)
          "ইউটিউবে \"$clean\" খোঁজা হচ্ছে।"
        }
        .getOrElse { "ইউটিউব সার্চ খোলা যায়নি।" }
    } else {
      val webIntent =
        Intent(Intent.ACTION_WEB_SEARCH).apply {
          putExtra(SearchManager.QUERY, clean)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      runCatching {
          context.startActivity(webIntent)
          "গুগলে \"$clean\" খোঁজা হচ্ছে।"
        }
        .getOrElse { "গুগল সার্চ খোলা যায়নি।" }
    }
  }

  fun openAlarmSetter(context: Context, hour: Int, minute: Int, label: String): String {
    val safeHour = hour.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)
    val intent =
      Intent(AlarmClock.ACTION_SET_ALARM).apply {
        putExtra(AlarmClock.EXTRA_HOUR, safeHour)
        putExtra(AlarmClock.EXTRA_MINUTES, safeMinute)
        putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Risha Alarm" })
        putExtra(AlarmClock.EXTRA_SKIP_UI, false) // ইউজার যেন স্ক্রিনে দেখে নিশ্চিত করতে পারেন
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
        context.startActivity(intent)
        val formattedMinute = safeMinute.toString().padStart(2, '0')
        "$safeHour:$formattedMinute সময়ের অ্যালার্ম স্ক্রিন খুলে দেওয়া হয়েছে।"
      }
      .getOrElse { "এই ডিভাইসে সরাসরি অ্যালার্ম অ্যাপ খোলা যায়নি।" }
  }

  internal fun normalizeBanglaDigits(input: String): String {
    val map =
      mapOf(
        '০' to '0',
        '১' to '1',
        '২' to '2',
        '৩' to '3',
        '৪' to '4',
        '৫' to '5',
        '৬' to '6',
        '৭' to '7',
        '৮' to '8',
        '৯' to '9',
      )
    return buildString(input.length) {
      for (ch in input) append(map[ch] ?: ch)
    }
  }
}
