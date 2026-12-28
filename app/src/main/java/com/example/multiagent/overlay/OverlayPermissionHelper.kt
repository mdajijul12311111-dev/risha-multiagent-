package com.example.multiagent.overlay

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Helper for checking and opening the system overlay permission screen on user request.
 *
 * Google Play Policy note: SYSTEM_ALERT_WINDOW is intentionally NOT declared in
 * AndroidManifest.xml by default; in-app UI and notification controls serve as the
 * Play-compliant fallback. Avoid launching this automatically from MainActivity.onCreate().
 */
object OverlayPermissionHelper {

  fun canDrawOverlays(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
    } else {
      true
    }
  }

  fun createAppOverlaySettingsIntent(context: Context): Intent {
    return Intent(
      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
      Uri.parse("package:${context.packageName}"),
    )
  }

  fun openAppOverlaySettings(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false
    val intent = createAppOverlaySettingsIntent(context).apply {
      if (context !is Activity) {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    }
    return runCatching {
      context.startActivity(intent)
      true
    }.getOrDefault(false)
  }
}
