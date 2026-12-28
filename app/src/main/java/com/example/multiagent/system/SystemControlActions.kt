package com.example.multiagent.system

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings

object SystemControlActions {
  // ১. অ্যালার্ম সেট করা (যেমন: "সকাল ৭টায় অ্যালার্ম দাও")
  fun setAlarm(
    context: Context,
    hour: Int,
    minute: Int,
    message: String = "Risha & Rihad Alarm",
  ): String {
    val safeHour = hour.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)
    val intent =
      Intent(AlarmClock.ACTION_SET_ALARM).apply {
        putExtra(AlarmClock.EXTRA_HOUR, safeHour)
        putExtra(AlarmClock.EXTRA_MINUTES, safeMinute)
        putExtra(AlarmClock.EXTRA_MESSAGE, message)
        putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
        context.startActivity(intent)
        "$safeHour:${safeMinute.toString().padStart(2, '0')} সময়ের অ্যালার্ম সেট করা হয়েছে।"
      }
      .getOrElse { "অ্যালার্ম অ্যাপ পাওয়া যায়নি।" }
  }

  // ২. টাইমার সেট করা (যেমন: "১০ মিনিটের টাইমার দাও")
  fun setTimer(context: Context, seconds: Int, message: String = "Risha Timer"): String {
    val safeSeconds = seconds.coerceAtLeast(1)
    val intent =
      Intent(AlarmClock.ACTION_SET_TIMER).apply {
        putExtra(AlarmClock.EXTRA_LENGTH, safeSeconds)
        putExtra(AlarmClock.EXTRA_MESSAGE, message)
        putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
        context.startActivity(intent)
        "${safeSeconds / 60} মিনিট ${safeSeconds % 60} সেকেন্ডের টাইমার চালু হয়েছে।"
      }
      .getOrElse { "টাইমার চালু করা যায়নি।" }
  }

  // ৩. Wi-Fi বা ইন্টারনেট প্যানেল খোলা (Android 10+ নিরাপদ পদ্ধতি)
  fun openWifiPanel(context: Context): String {
    val intent =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
          Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(intent)
        "ইন্টারনেট ও Wi-Fi প্যানেল খোলা হয়েছে।"
      }
      .getOrElse { "ইন্টারনেট বা Wi-Fi প্যানেল খোলা যায়নি।" }
  }

  // ৪. Bluetooth সেটিংস খোলা
  fun openBluetoothSettings(context: Context): String {
    val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(intent)
        "Bluetooth সেটিংস খোলা হয়েছে।"
      }
      .getOrElse { "Bluetooth সেটিংস খোলা যায়নি।" }
  }

  // ৫. মিডিয়া ভলিউম বাড়ানো বা কমানো
  fun adjustMediaVolume(context: Context, increase: Boolean): String {
    val audioManager =
      runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
        ?: return "অডিও কন্ট্রোল পাওয়া যায়নি।"
    val direction = if (increase) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
    audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
    return if (increase) "ভলিউম বাড়ানো হয়েছে।" else "ভলিউম কমানো হয়েছে।"
  }

  // ৬. টর্চলাইট অন/অফ (Android 6+ এ CameraManager.setTorchMode)
  fun setTorchEnabled(context: Context, enabled: Boolean): String {
    val cameraManager =
      runCatching {
          context.getSystemService(Context.CAMERA_SERVICE) as?
            android.hardware.camera2.CameraManager
        }
        .getOrNull() ?: return "টর্চলাইট কন্ট্রোল পাওয়া যায়নি।"
    return runCatching {
        val cameraId =
          cameraManager.cameraIdList.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            chars.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
          } ?: return "এই ডিভাইসে ফ্ল্যাশলাইট পাওয়া যায়নি।"
        cameraManager.setTorchMode(cameraId, enabled)
        if (enabled) "টর্চলাইট চালু করা হয়েছে।" else "টর্চলাইট বন্ধ করা হয়েছে।"
      }
      .getOrElse { "টর্চলাইট পরিবর্তন করা যায়নি।" }
  }

  // ৭. Google Maps-এ জায়গা বা রাস্তা খোঁজা
  fun openGoogleMaps(context: Context, query: String): String {
    val clean = query.trim()
    if (clean.isBlank()) return "কোন জায়গার রাস্তা দেখবেন তা বলুন।"
    val mapsIntent =
      Intent(
          Intent.ACTION_VIEW,
          android.net.Uri.parse("geo:0,0?q=${android.net.Uri.encode(clean)}"),
        )
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(mapsIntent)
        "Google Maps-এ \"$clean\" খোঁজা হচ্ছে।"
      }
      .getOrElse { "Google Maps খোলা যায়নি।" }
  }

  // ৮. ডিসপ্লে / স্ক্রিন ব্রাইটনেস সেটিংস খোলা (অতিরিক্ত WRITE_SETTINGS অনুমতি ছাড়া নিরাপদ)
  fun openDisplayBrightnessSettings(context: Context): String {
    val intent = Intent(Settings.ACTION_DISPLAY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(intent)
        "ডিসপ্লে ও ব্রাইটনেস সেটিংস খোলা হয়েছে।"
      }
      .getOrElse { "ডিসপ্লে সেটিংস খোলা যায়নি।" }
  }

  // ৯. ক্যামেরা অ্যাপ খোলা (Intent / Deep Link — অতিরিক্ত CAMERA পারমিশন ছাড়া নিরাপদ)
  fun openCamera(context: Context): String {
    val intent =
      Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(intent)
        "ক্যামেরা অ্যাপ খোলা হয়েছে।"
      }
      .getOrElse { "ক্যামেরা অ্যাপ খোলা যায়নি।" }
  }

  // ১০. ক্যালেন্ডারে মিটিং/ইভেন্ট ড্রাফট খোলা (Intent.ACTION_INSERT — অতিরিক্ত WRITE_CALENDAR ছাড়া নিরাপদ)
  fun openCalendarDraft(context: Context, title: String = "Elena / Ethan Meeting"): String {
    val intent =
      Intent(Intent.ACTION_INSERT)
        .setData(android.provider.CalendarContract.Events.CONTENT_URI)
        .putExtra(android.provider.CalendarContract.Events.TITLE, title.ifBlank { "Meeting" })
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(intent)
        "ক্যালেন্ডারে \"$title\" ইভেন্ট ড্রাফট খোলা হয়েছে। সময় দেখে Save চাপুন।"
      }
      .getOrElse { "ক্যালেন্ডার অ্যাপ খোলা যায়নি।" }
  }

  // ১১. Gmail / ইমেইল ড্রাফট খোলা (Intent.ACTION_SENDTO mailto:)
  fun openGmailDraft(
    context: Context,
    subject: String = "Elena / Ethan Email",
    body: String = "",
  ): String {
    val intent =
      Intent(Intent.ACTION_SENDTO).apply {
        data = android.net.Uri.parse("mailto:")
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
        context.startActivity(intent)
        "ইমেইল ড্রাফট খোলা হয়েছে; প্রাপক ও লেখা দেখে Send চাপুন।"
      }
      .getOrElse { "Gmail বা ইমেইল অ্যাপ পাওয়া যায়নি।" }
  }

  // ১২. গ্যালারি অ্যাপ খোলা (অতিরিক্ত READ_MEDIA_IMAGES ছাড়া নিরাপদ Intent)
  fun openGallery(context: Context): String {
    val intent =
      Intent(Intent.ACTION_VIEW).apply {
        type = "image/*"
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    return runCatching {
        context.startActivity(intent)
        "গ্যালারি অ্যাপ খোলা হয়েছে।"
      }
      .getOrElse { "গ্যালারি অ্যাপ খোলা যায়নি।" }
  }

  // ১৩. Do Not Disturb (DND) সেটিংস খোলা
  fun openDndSettings(context: Context): String {
    val intent =
      Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        context.startActivity(intent)
        "Do Not Disturb সেটিংস খোলা হয়েছে।"
      }
      .getOrElse { "Do Not Disturb সেটিংস খোলা যায়নি।" }
  }
}
