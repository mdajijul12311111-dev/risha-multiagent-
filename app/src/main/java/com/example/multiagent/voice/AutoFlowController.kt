package com.example.multiagent.voice

import com.example.multiagent.scan.DeviceScannerAndOrganizer
import com.example.multiagent.scan.ScanReport

sealed interface AutoActionState {
  data object Idle : AutoActionState

  data class ReadyWithReport(
    val report: ScanReport,
    val enrollment: EnrollmentStatus,
  ) : AutoActionState

  data class NeedsConfirmation(
    val summaryBn: String,
    val pendingCount: Int,
  ) : AutoActionState

  data class Blocked(
    val reasonBn: String,
  ) : AutoActionState
}

class AutoFlowController(
  private val enrollmentStore: VoiceEnrollmentStore,
  private val scanner: DeviceScannerAndOrganizer,
  private val executor: SafeVoiceExecutor,
) {
  private var lastReport: ScanReport? = null

  /**
   * অ্যাপ/স্ক্রিন খুললেই অটোমেটিক চলবে: ভেরিফাই ফাইল চেক + রিড-অনলি স্ক্যান।
   */
  fun onScreenOpened(): AutoActionState {
    val enroll = enrollmentStore.status()
    val report = scanner.scanDevice()
    lastReport = report
    return AutoActionState.ReadyWithReport(report = report, enrollment = enroll)
  }

  /**
   * কমান্ড এলে নিরাপদগুলো অটো চালায়; ফাইল গোছানো/HIGH রিস্ক আটকে কনফার্মেশন চায়।
   */
  fun onVoiceOrTextCommand(
    rawText: String,
    similarityScore: Float,
    isLiveSpeech: Boolean,
    isHangoutMode: Boolean,
    risk: ActionRisk,
    commandId: String,
  ): AutoActionState {
    val outcome =
      executor.submit(
        rawTranscript = rawText,
        similarityScore = similarityScore,
        isLiveSpeech = isLiveSpeech,
        isHangoutMode = isHangoutMode,
        risk = risk,
        commandId = commandId,
      )
    return when (outcome) {
      ExecutionOutcome.EXECUTED -> {
        val report = lastReport ?: scanner.scanDevice().also { lastReport = it }
        AutoActionState.ReadyWithReport(report, enrollmentStore.status())
      }
      ExecutionOutcome.PENDING_CONFIRMATION -> {
        val count = lastReport?.removableCandidates?.size ?: 0
        AutoActionState.NeedsConfirmation(
          summaryBn = "অটো-অ্যাকশন আটকে আছে; কনফার্ম করলে কাজটি চলবে।",
          pendingCount = count,
        )
      }
      ExecutionOutcome.BLOCKED_UNVERIFIED ->
        AutoActionState.Blocked("ভয়েস ভেরিফাই হয়নি; অটোমেশন বন্ধ।")
      ExecutionOutcome.BLOCKED_BY_MODE ->
        AutoActionState.Blocked("Hangout মোডে ডিভাইস অ্যাকশন বন্ধ।")
    }
  }

  /**
   * ইউজার কনফার্ম করার পরই শুধু ফাইলগুলো Organized_Review-তে সরানো হবে।
   */
  fun confirmAndOrganizeFiles(commandId: String): String {
    val approved =
      executor.confirmPending(commandId) ?: return "কনফার্ম করার মতো কোনো পেন্ডিং কমান্ড নেই।"
    val items = lastReport?.removableCandidates.orEmpty()
    val moved = scanner.organizeCandidatesSafely(items)
    lastReport = scanner.scanDevice()
    return "${approved.intent}: $moved টি ফাইল Organized_Review-তে সরানো হয়েছে।"
  }
}
