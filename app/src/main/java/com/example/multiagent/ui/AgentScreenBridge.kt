package com.example.multiagent.ui

import android.content.Context
import com.example.multiagent.overlay.OverlayPermissionHelper
import com.example.multiagent.scan.DiagnosticScanReport
import com.example.multiagent.scan.DiagnosticScanner
import com.example.multiagent.voice.EnrollmentStatus
import com.example.multiagent.voice.VoiceEnrollmentStore

data class AgentAccessSnapshot(
  val overlayGranted: Boolean,
  val enrollment: EnrollmentStatus,
  val scan: DiagnosticScanReport,
)

class AgentScreenBridge(context: Context) {
  private val appContext = context.applicationContext
  private val enrollmentStore = VoiceEnrollmentStore(appContext)
  private val scanner = DiagnosticScanner(appContext)

  fun refreshAll(): AgentAccessSnapshot =
    AgentAccessSnapshot(
      overlayGranted = OverlayPermissionHelper.canDrawOverlays(appContext),
      enrollment = enrollmentStore.status(),
      scan = scanner.runDiagnostics(),
    )

  fun openOverlayPermission(): Boolean =
    OverlayPermissionHelper.openAppOverlaySettings(appContext)
}
