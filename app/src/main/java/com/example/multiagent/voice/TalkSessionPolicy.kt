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
}
