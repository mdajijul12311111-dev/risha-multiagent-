package com.example.multiagent.scan

import android.content.ContextWrapper
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticScannerTest {

  @Test
  fun countCandidateFiles_countsTmpLogAndApkOnly() {
    val dir = Files.createTempDirectory("diag_scan_test").toFile()
    try {
      File(dir, "cache.TMP").writeText("a")
      File(dir, "debug.log").writeText("b")
      File(dir, "app.apk").writeText("c")
      File(dir, "photo.jpg").writeText("d")
      File(dir, "nested.tmp").mkdirs()

      assertEquals(3, DiagnosticScanner.countCandidateFiles(dir.listFiles().orEmpty()))
    } finally {
      dir.deleteRecursively()
    }
  }

  @Test
  fun runDiagnostics_handlesMissingPackageManagerAndReadsDownloadsOverride() {
    val dir = Files.createTempDirectory("diag_dl_test").toFile()
    try {
      File(dir, "old.log").writeText("log")
      val scanner = DiagnosticScanner(ContextWrapper(null), downloadsDirOverride = dir)
      val report = scanner.runDiagnostics()

      assertTrue(report.connected)
      assertTrue(report.downloadsReadable)
      assertEquals(1, report.candidateFileCount)
      assertEquals(dir.absolutePath, report.downloadsPath)

      val missingDir = File(dir, "does_not_exist")
      val offlineReport =
        DiagnosticScanner(ContextWrapper(null), downloadsDirOverride = missingDir).runDiagnostics()
      assertFalse(offlineReport.connected)
      assertFalse(offlineReport.downloadsReadable)
      assertTrue(offlineReport.diagnosticsBn.isNotEmpty())
    } finally {
      dir.deleteRecursively()
    }
  }
}
