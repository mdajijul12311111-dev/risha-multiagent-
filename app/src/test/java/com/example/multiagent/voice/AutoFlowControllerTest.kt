package com.example.multiagent.voice

import com.example.multiagent.scan.DeviceScannerAndOrganizer
import com.example.multiagent.scan.ScanCandidate
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoFlowControllerTest {

  @Test
  fun autoFlow_scansReadOnlyBlocksUnverifiedAndMovesOnlyAfterConfirm() {
    val tempRoot = Files.createTempDirectory("autoflow_test").toFile()
    val outsideDir = Files.createTempDirectory("autoflow_outside").toFile()
    try {
      val importsDir = File(tempRoot, "imports").apply { mkdirs() }
      val tmpFile = File(importsDir, "junk.tmp").apply { writeText("temp data") }
      val normalFile = File(importsDir, "notes.txt").apply { writeText("keep me") }
      val outsideFile = File(outsideDir, "secret.tmp").apply { writeText("outside") }

      val scanner = DeviceScannerAndOrganizer(rootDirs = listOf(importsDir), organizeBaseDir = tempRoot)
      val store = VoiceEnrollmentStore(context = null)
      store.recordEnrollmentSample(1234L)
      val controller = AutoFlowController(store, scanner, SafeVoiceExecutor())

      val opened = controller.onScreenOpened() as AutoActionState.ReadyWithReport
      assertTrue(opened.enrollment.isEnrolled)
      assertEquals(2, opened.report.totalFiles)
      assertEquals(1, opened.report.removableCandidates.size)
      assertEquals("junk.tmp", opened.report.removableCandidates[0].name)

      // Unverified voice must be blocked
      val blockedUnverified =
        controller.onVoiceOrTextCommand("organize files", 0.4f, true, false, ActionRisk.HIGH, "c1")
      assertTrue(blockedUnverified is AutoActionState.Blocked)

      // Hangout mode must block HIGH risk
      val blockedMode =
        controller.onVoiceOrTextCommand("organize files", 0.95f, true, true, ActionRisk.HIGH, "c2")
      assertTrue(blockedMode is AutoActionState.Blocked)

      // High-risk command waits for confirmation
      val pending =
        controller.onVoiceOrTextCommand("organize files", 0.95f, true, false, ActionRisk.HIGH, "c3")
      assertTrue(pending is AutoActionState.NeedsConfirmation)
      assertEquals(1, (pending as AutoActionState.NeedsConfirmation).pendingCount)
      assertTrue(tmpFile.exists())

      // Confirmation moves only approved candidate into Organized_Review
      val msg = controller.confirmAndOrganizeFiles("c3")
      assertTrue(msg.contains("1 টি ফাইল Organized_Review-তে সরানো হয়েছে"))
      assertFalse(tmpFile.exists())
      assertTrue(File(File(tempRoot, DeviceScannerAndOrganizer.REVIEW_DIR_NAME), "junk.tmp").exists())
      assertTrue(normalFile.exists())

      // Path traversal outside rootDirs must be rejected
      val movedOutside =
        scanner.organizeCandidatesSafely(
          listOf(ScanCandidate("secret.tmp", outsideFile.absolutePath, outsideFile.length(), "outside"))
        )
      assertEquals(0, movedOutside)
      assertTrue(outsideFile.exists())
    } finally {
      tempRoot.deleteRecursively()
      outsideDir.deleteRecursively()
    }
  }
}
