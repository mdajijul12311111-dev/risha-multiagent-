package com.example.multiagent.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.multiagent.step1.RishaAccessibilityService

enum class PermissionCategory {
  CORE_VOICE,
  CORE_SCREEN,
  OUTSIDE_CONTROL,
  RISKY_COMMUNICATION,
}

data class PermissionItemStatus(
  val id: String,
  val titleBn: String,
  val reasonBn: String,
  val category: PermissionCategory,
  val granted: Boolean,
  val requiresManualSettings: Boolean,
)

object FeaturePermissionController {

  fun getAllStatuses(context: Context): List<PermissionItemStatus> {
    val micGranted =
      runCatching {
          ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        }
        .getOrDefault(false)

    val accessibilityEnabled =
      runCatching { RishaAccessibilityService.isEnabled(context) }.getOrDefault(false)

    val notifGranted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        runCatching {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
              PackageManager.PERMISSION_GRANTED
          }
          .getOrDefault(false)
      } else {
        true
      }

    val overlayGranted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
      } else {
        true
      }

    val batteryUnrestricted =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        runCatching {
            val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isIgnoringBatteryOptimizations(context.packageName) == true
          }
          .getOrDefault(false)
      } else {
        true
      }

    val contactsGranted =
      runCatching {
          ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        }
        .getOrDefault(false)

    return listOf(
      PermissionItemStatus(
        id = "mic",
        titleBn = "Microphone (RECORD_AUDIO)",
        reasonBn = "ভয়েস কমান্ড শুনতে (শুধু ট্রিগার দিলে চালু হয়)।",
        category = PermissionCategory.CORE_VOICE,
        granted = micGranted,
        requiresManualSettings = false,
      ),
      PermissionItemStatus(
        id = "accessibility",
        titleBn = "Accessibility Service",
        reasonBn = "স্ক্রিনে ক্লিক, স্ক্রল, টাইপ ও ব্যাক/হোম অ্যাকশন চালাতে।",
        category = PermissionCategory.CORE_SCREEN,
        granted = accessibilityEnabled,
        requiresManualSettings = true,
      ),
      PermissionItemStatus(
        id = "notifications",
        titleBn = "Notifications (POST_NOTIFICATIONS)",
        reasonBn = "Outside সার্ভিস এবং দ্রুত Listen / Stop বাটন দেখাতে।",
        category = PermissionCategory.OUTSIDE_CONTROL,
        granted = notifGranted,
        requiresManualSettings = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
      ),
      PermissionItemStatus(
        id = "overlay",
        titleBn = "Display over other apps",
        reasonBn = "অন্য অ্যাপে ভাসমান বাটন দেখাতে (না দিলে Notification কাজ করবে)।",
        category = PermissionCategory.OUTSIDE_CONTROL,
        granted = overlayGranted,
        requiresManualSettings = true,
      ),
      PermissionItemStatus(
        id = "battery",
        titleBn = "Battery Optimization (Unrestricted)",
        reasonBn = "ব্যাকগ্রাউন্ডে সার্ভিস ও ট্রিগার হঠাৎ থেমে যাওয়া কমাতে।",
        category = PermissionCategory.OUTSIDE_CONTROL,
        granted = batteryUnrestricted,
        requiresManualSettings = true,
      ),
      PermissionItemStatus(
        id = "call",
        titleBn = "Phone Dialer (Confirm Required)",
        reasonBn = "ভয়েসে কল ডায়াল স্ক্রিন খুলতে (আগে Confirm প্রম্পট বাধ্যতামূলক)।",
        category = PermissionCategory.RISKY_COMMUNICATION,
        granted = true,
        requiresManualSettings = false,
      ),
      PermissionItemStatus(
        id = "contacts",
        titleBn = "Contacts (READ_CONTACTS)",
        reasonBn = "নাম বলে কন্টাক্ট খুঁজে কল/মেসেজ করতে (আগে Confirm বাধ্যতামূলক)।",
        category = PermissionCategory.RISKY_COMMUNICATION,
        granted = contactsGranted,
        requiresManualSettings = false,
      ),
    )
  }

  fun openAccessibilitySettings(context: Context) {
    runCatching {
      context.startActivity(
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      )
    }
  }

  fun openOverlaySettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      runCatching {
        context.startActivity(
          Intent(
              Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
              Uri.parse("package:${context.packageName}"),
            )
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
      }
    }
  }

  fun openNotificationSettings(context: Context) {
    runCatching {
      context.startActivity(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
          putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
    }
  }

  fun openBatteryOptimizationSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      runCatching {
        context.startActivity(
          Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
      }
    }
  }
}
