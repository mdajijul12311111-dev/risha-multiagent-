package com.example.multiagent.scan

import android.content.Context
import android.content.Intent
import android.os.Environment
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.AgentActionRequest
import com.example.multiagent.security.AgentActionType
import com.example.multiagent.security.GuardDecision
import com.example.multiagent.security.InputSource
import java.io.File

data class ScanReport(
  val installedAppCount: Int,
  val downloadFileCount: Int,
  val candidateLargeOrOldFiles: List<String>,
  val candidateFilePaths: List<String> = emptyList(),
)

class SafeRishaScanner(
  private val context: Context,
  private val actionGuard: ActionGuard,
) {
  /**
   * শুধুমাত্র ফাইল ও অ্যাপ বিশ্লেষণ করে রিপোর্ট দেয়; কোনো ফাইল নিজে নিজে ডিলিট করে না।
   */
  fun scanDeviceOverview(
    minSizeBytes: Long = 25L * 1024L * 1024L,
    targetDir: File? = null,
  ): ScanReport {
    val appsCount =
      runCatching {
          val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
          context.packageManager?.queryIntentActivities(mainIntent, 0)?.size ?: 0
        }
        .getOrDefault(0)

    val candidateDirs =
      if (targetDir != null) {
        listOf(targetDir)
      } else {
        buildList {
          runCatching {
              Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            }
            .getOrNull()
            ?.let(::add)
          runCatching { context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) }
            .getOrNull()
            ?.let(::add)
          runCatching { context.cacheDir }.getOrNull()?.let(::add)
        }
      }

    val files =
      candidateDirs
        .distinctBy { it.absolutePath }
        .flatMap { dir ->
          runCatching { dir.listFiles()?.filter { it.isFile }.orEmpty() }.getOrDefault(emptyList())
        }
        .distinctBy { it.absolutePath }

    val largeFiles =
      files.filter { it.length() >= minSizeBytes }.sortedByDescending { it.length() }.take(10)

    val candidates =
      largeFiles.map { file ->
        val sizeMb = (file.length() / (1024L * 1024L)).coerceAtLeast(1L)
        "${file.name} ($sizeMb MB)"
      }

    return ScanReport(
      installedAppCount = appsCount,
      downloadFileCount = files.size,
      candidateLargeOrOldFiles = candidates,
      candidateFilePaths = largeFiles.map { it.absolutePath },
    )
  }

  /**
   * কোনো ফাইল মুছতে হলে সরাসরি ডিলিট না করে ActionGuard-এর মাধ্যমে কনফার্মেশন চাইবে।
   */
  fun requestFileCleanupConfirmation(filePath: String): GuardDecision {
    val cleanPath = filePath.trim()
    val req =
      AgentActionRequest(
        type = AgentActionType.CLICK_UI,
        source = InputSource.USER_DIRECT,
        target = cleanPath,
        summary = "নির্বাচিত ফাইলটি মুছে ফেলার জন্য অনুমোদন প্রয়োজন: $cleanPath",
        requiresConfirmation = true,
      )
    return actionGuard.evaluate(req)
  }
}
