package com.example.multiagent.voice

data class TurnBounds(
  val maxInputChars: Int,
  val maxOutputChars: Int,
  val maxContextMessages: Int,
  val requestTimeoutMs: Long,
)

enum class TurnStatus {
  OK,
  TRIMMED_CONTEXT,
  REJECTED_TOO_LONG,
  TIMED_OUT,
}

data class TurnCheckResult(
  val status: TurnStatus,
  val keptMessages: List<String>,
  val reasonBn: String? = null,
)

class ServerSessionGuard(
  private val bounds: TurnBounds =
    TurnBounds(
      maxInputChars = 2_000,
      maxOutputChars = 4_000,
      maxContextMessages = 12,
      requestTimeoutMs = 25_000L,
    ),
) {
  fun evaluateTurn(
    prompt: String,
    history: List<String>,
    elapsedMs: Long,
  ): TurnCheckResult {
    if (elapsedMs > bounds.requestTimeoutMs) {
      return TurnCheckResult(
        status = TurnStatus.TIMED_OUT,
        keptMessages = emptyList(),
        reasonBn = "রিকোয়েস্ট টাইমআউট হয়েছে; সেশন রিসেট করুন।",
      )
    }
    if (prompt.length > bounds.maxInputChars) {
      return TurnCheckResult(
        status = TurnStatus.REJECTED_TOO_LONG,
        keptMessages = emptyList(),
        reasonBn = "ইনপুট খুব বড়; সংক্ষেপে বলুন।",
      )
    }
    val maxHistory = bounds.maxContextMessages.coerceAtLeast(0)
    val trimmed =
      if (history.size > maxHistory) {
        history.takeLast(maxHistory)
      } else {
        history
      }
    val status =
      if (trimmed.size < history.size) {
        TurnStatus.TRIMMED_CONTEXT
      } else {
        TurnStatus.OK
      }
    return TurnCheckResult(status = status, keptMessages = trimmed)
  }

  fun clampOutput(rawOutput: String): String {
    val maxChars = bounds.maxOutputChars.coerceAtLeast(0)
    return if (rawOutput.length <= maxChars) rawOutput else rawOutput.take(maxChars) + "…"
  }
}
