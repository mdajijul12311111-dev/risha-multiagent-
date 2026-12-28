package com.example.multiagent.voice

enum class TalkMode {
  COMMAND_ONLY,
  HANGOUT_CHAT,
  LIVE_CALL,
}

data class TalkTiming(
  val maxSessionSeconds: Int,
  val silencePauseSeconds: Int,
  val softWarningSeconds: Int,
)

object TalkSessionPolicy {
  fun timingFor(mode: TalkMode): TalkTiming =
    when (mode) {
      TalkMode.COMMAND_ONLY ->
        TalkTiming(
          maxSessionSeconds = 6,
          silencePauseSeconds = 2,
          softWarningSeconds = 5,
        )
      TalkMode.HANGOUT_CHAT ->
        TalkTiming(
          maxSessionSeconds = 180, // ৩ মিনিট
          silencePauseSeconds = 20,
          softWarningSeconds = 150,
        )
      TalkMode.LIVE_CALL ->
        TalkTiming(
          maxSessionSeconds = 600, // ১০ মিনিট
          silencePauseSeconds = 40,
          softWarningSeconds = 540,
        )
    }

  fun timingWithOverride(mode: TalkMode, maxSessionSecondsOverride: Int): TalkTiming {
    val base = timingFor(mode)
    val clampedMax = maxSessionSecondsOverride.coerceAtLeast(3)
    val scaledSilence =
      ((clampedMax.toFloat() / base.maxSessionSeconds) * base.silencePauseSeconds)
        .toInt()
        .coerceIn(1, (clampedMax - 1).coerceAtLeast(1))
    val scaledWarning =
      ((clampedMax.toFloat() / base.maxSessionSeconds) * base.softWarningSeconds)
        .toInt()
        .coerceIn(1, (clampedMax - 1).coerceAtLeast(1))
    return TalkTiming(
      maxSessionSeconds = clampedMax,
      silencePauseSeconds = scaledSilence,
      softWarningSeconds = scaledWarning,
    )
  }
}

data class SecurityThresholds(
  val mediumTrust: Float = 0.68f,
  val highTrust: Float = 0.85f,
) {
  companion object {
    fun normalize(medium: Float, high: Float): SecurityThresholds {
      val safeHigh =
        (if (high.isFinite()) high else 0.85f).coerceIn(0.70f, 0.98f)
      val maxMedium = (safeHigh - 0.05f).coerceIn(0.50f, 0.90f)
      val safeMedium =
        (if (medium.isFinite()) medium else 0.68f).coerceIn(0.50f, maxMedium)
      return SecurityThresholds(mediumTrust = safeMedium, highTrust = safeHigh)
    }
  }
}
