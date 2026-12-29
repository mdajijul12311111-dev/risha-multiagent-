package com.example.multiagent.scan

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import java.io.File

data class DiagnosticScanReport(
  val connected: Boolean,
  val appCount: Int,
  val downloadsPath: String,
  val downloadsReadable: Boolean,
  val candidateFileCount: Int,
  val diagnosticsBn: List<String>,
)

/**
 * Play-policy safe diagnostic scanner that checks visible packages (via manifest <queries>)
 * and read-only accessibility of Downloads without requesting broad storage or package permissions.
 */
class DiagnosticScanner(
  private val context: Context,
  private val downloadsDirOverride: File? = null,
) {
  fun runDiagnostics(): DiagnosticScanReport {
    val notes = mutableListOf<String>()

    val apps =
      try {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.getInstalledApplications(0)
        }
      } catch (e: Exception) {
        notes.add("অ্যাপ লিস্ট পড়া যায়নি: ${e.message ?: "Permission/Visibility block"}")
        emptyList()
      }

    if (apps.size <= 1) {
      notes.add("অ্যাপ সংখ্যা খুব কম; Manifest-এ <queries> চেক করুন।")
    }

    val downloads =
      downloadsDirOverride
        ?: runCatching {
          Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        }.getOrNull()

    val downloadsPath = downloads?.absolutePath.orEmpty()
    val canReadDownloads = downloads != null && downloads.exists() && downloads.canRead()
    val files = if (canReadDownloads) downloads?.listFiles().orEmpty() else emptyArray()

    if (!canReadDownloads) {
      notes.add("Downloads ফোল্ডারে রিড অ্যাক্সেস নেই (Scoped Storage/SAF লাগবে)।")
    }

    val candidates = countCandidateFiles(files)
    val isConnected = apps.isNotEmpty() || canReadDownloads
    if (!isConnected) {
      notes.add("ডিভাইস স্ক্যান কানেক্ট হয়নি; পারমিশন বা পাথ যাচাই করুন।")
    }

    return DiagnosticScanReport(
      connected = isConnected,
      appCount = apps.size,
      downloadsPath = downloadsPath,
      downloadsReadable = canReadDownloads,
      candidateFileCount = candidates,
      diagnosticsBn = notes,
    )
  }

  companion object {
    fun countCandidateFiles(files: Array<out File>): Int {
      return files.count { f ->
        f.isFile &&
          (f.name.endsWith(".tmp", ignoreCase = true) ||
            f.name.endsWith(".log", ignoreCase = true) ||
            f.name.endsWith(".apk", ignoreCase = true))
      }
    }
  }
}
