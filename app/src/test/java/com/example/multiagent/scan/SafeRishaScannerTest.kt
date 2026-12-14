package com.example.multiagent.scan

import android.content.ContextWrapper
import android.content.pm.PackageManager
import com.example.multiagent.security.ActionGuard
import com.example.multiagent.security.GuardDecision
import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeRishaScannerTest {

  @Test
  fun scanDeviceOverviewListsOnlyLargeCandidateFilesAndNeverDeletesThem() {
    var now = 5_000L
    val guard = ActionGuard(clockMs = { now })
    val fakeContext =
      object : ContextWrapper(null) {
        override fun getPackageManager(): PackageManager? = null
      }
    val scanner = SafeRishaScanner(fakeContext, guard)

    val tempDir = createTempDirectory("risha_scan_test").toFile()
    try {
      val smallFile = File(tempDir, "notes.txt").apply { writeBytes(ByteArray(1024)) }
      val largeFile = File(tempDir, "big_archive.zip").apply { writeBytes(ByteArray(2 * 1024 * 1024)) }

      val report = scanner.scanDeviceOverview(minSizeBytes = 1024L * 1024L, targetDir = tempDir)
      assertEquals(2, report.downloadFileCount)
      assertEquals(1, report.candidateLargeOrOldFiles.size)
      assertTrue(report.candidateLargeOrOldFiles.first().contains("big_archive.zip"))
      assertTrue(smallFile.exists() && largeFile.exists())
    } finally {
      tempDir.deleteRecursively()
    }
  }

  @Test
  fun requestFileCleanupConfirmationRequiresApprovalAndRespectsKillSwitch() {
    var now = 5_000L
    val guard = ActionGuard(clockMs = { now })
    val fakeContext =
      object : ContextWrapper(null) {
        override fun getPackageManager(): PackageManager? = null
      }
    val scanner = SafeRishaScanner(fakeContext, guard)

    val decision = scanner.requestFileCleanupConfirmation("/tmp/big_archive.zip")
    assertTrue(decision is GuardDecision.RequireConfirmation)

    guard.isKillSwitchEnabled = true
    val blocked = scanner.requestFileCleanupConfirmation("/tmp/big_archive.zip")
    assertTrue(blocked is GuardDecision.Block)
  }
}
