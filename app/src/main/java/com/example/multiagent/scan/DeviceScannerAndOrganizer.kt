package com.example.multiagent.scan

import android.content.Context
import java.io.File

data class ScanCandidate(
  val name: String,
  val path: String,
  val sizeBytes: Long,
  val reasonBn: String,
)

data class ScanReport(
  val scannedDirs: Int,
  val totalFiles: Int,
  val totalBytes: Long,
  val removableCandidates: List<ScanCandidate>,
)

/**
 * Play-policy safe read-only scanner and organizer scoped strictly to app-private directories.
 * Never requests READ_EXTERNAL_STORAGE / MANAGE_EXTERNAL_STORAGE and never deletes files directly.
 */
class DeviceScannerAndOrganizer(
  private val rootDirs: List<File>,
  private val organizeBaseDir: File,
  private val largeFileThresholdBytes: Long = 1_048_576L, // 1 MB
) {
  constructor(context: Context) : this(
    rootDirs = listOfNotNull(context.cacheDir, File(context.filesDir, "imports")),
    organizeBaseDir = context.filesDir,
  )

  fun scanDevice(): ScanReport {
    val reviewCanonical = runCatching { File(organizeBaseDir, REVIEW_DIR_NAME).canonicalPath }.getOrNull()
    var scannedDirs = 0
    var totalFiles = 0
    var totalBytes = 0L
    val candidates = mutableListOf<ScanCandidate>()

    for (root in rootDirs) {
      if (!root.exists() || !root.isDirectory) continue
      scannedDirs++
      root.walkTopDown()
        .onEnter { dir ->
          val dirCanonical = runCatching { dir.canonicalPath }.getOrNull()
          reviewCanonical == null || dirCanonical != reviewCanonical
        }
        .filter { it.isFile }
        .forEach { file ->
          val size = file.length()
          totalFiles++
          totalBytes += size
          val lowerName = file.name.lowercase()
          val reason =
            when {
              lowerName.endsWith(".tmp") || lowerName.endsWith(".bak") -> "অস্থায়ী/ব্যাকআপ ফাইল"
              size == 0L -> "ফাঁকা ফাইল (0 বাইট)"
              size >= largeFileThresholdBytes -> "বড় ফাইল (রিভিউ ক্যান্ডিডেট)"
              else -> null
            }
          if (reason != null) {
            candidates.add(
              ScanCandidate(
                name = file.name,
                path = file.absolutePath,
                sizeBytes = size,
                reasonBn = reason,
              )
            )
          }
        }
    }

    return ScanReport(
      scannedDirs = scannedDirs,
      totalFiles = totalFiles,
      totalBytes = totalBytes,
      removableCandidates = candidates,
    )
  }

  /**
   * Moves approved candidate files into Organized_Review inside organizeBaseDir.
   * Rejects any path outside rootDirs to prevent path traversal.
   */
  fun organizeCandidatesSafely(items: List<ScanCandidate>): Int {
    if (items.isEmpty()) return 0
    val reviewDir = File(organizeBaseDir, REVIEW_DIR_NAME)
    if (!reviewDir.exists()) {
      reviewDir.mkdirs()
    }
    val allowedPrefixes =
      rootDirs.mapNotNull { dir ->
        runCatching { dir.canonicalPath + File.separator }.getOrNull()
      }
    var moved = 0

    for (item in items) {
      val source = File(item.path)
      if (!source.exists() || !source.isFile) continue
      val sourceCanonical = runCatching { source.canonicalPath }.getOrNull() ?: continue
      if (allowedPrefixes.none { sourceCanonical.startsWith(it) }) continue

      val target = uniqueDestination(reviewDir, source.name)
      val relocated =
        runCatching {
          if (source.renameTo(target)) {
            true
          } else {
            source.copyTo(target, overwrite = false)
            source.delete()
          }
        }.getOrDefault(false)
      if (relocated) moved++
    }
    return moved
  }

  private fun uniqueDestination(dir: File, originalName: String): File {
    var candidate = File(dir, originalName)
    if (!candidate.exists()) return candidate
    val dot = originalName.lastIndexOf('.')
    val base = if (dot > 0) originalName.substring(0, dot) else originalName
    val ext = if (dot > 0) originalName.substring(dot) else ""
    var counter = 1
    while (candidate.exists()) {
      candidate = File(dir, "${base}_$counter$ext")
      counter++
    }
    return candidate
  }

  companion object {
    const val REVIEW_DIR_NAME = "Organized_Review"
  }
}
