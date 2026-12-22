package com.example.multiagent.flow

enum class ExecutionStage {
  TRIGGER_STANDBY,
  STT_CAPTURE,
  GUARD_AND_ROUTE,
  ACTION_OR_REPLY,
  TTS_AND_RETURN_STANDBY,
}

data class StageCheckResult(
  val allowed: Boolean,
  val nextStage: ExecutionStage,
  val messageBn: String,
)

object FlowStageGuard {
  fun checkBeforeExecution(
    isKillActive: Boolean,
    isRiskyAction: Boolean,
    userConfirmed: Boolean,
  ): StageCheckResult {
    if (isKillActive) {
      return StageCheckResult(
        allowed = false,
        nextStage = ExecutionStage.TRIGGER_STANDBY,
        messageBn = "Kill Switch সক্রিয়; ধাপ ৩ বন্ধ।",
      )
    }
    if (isRiskyAction && !userConfirmed) {
      return StageCheckResult(
        allowed = false,
        nextStage = ExecutionStage.GUARD_AND_ROUTE,
        messageBn = "আগে Confirm / Cancel নিন।",
      )
    }
    return StageCheckResult(
      allowed = true,
      nextStage = ExecutionStage.ACTION_OR_REPLY,
      messageBn = "ধাপ ৩ অনুমোদিত।",
    )
  }
}
