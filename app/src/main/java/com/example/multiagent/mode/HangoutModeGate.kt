package com.example.multiagent.mode

enum class AssistantMode(val labelBn: String) {
  COMMAND_ONLY("কমান্ড মোড"),
  HANGOUT_CHAT("আড্ডা / চ্যাট মোড"),
}

data class ModeDecision(
  val allowDeviceActions: Boolean,
  val maxReplySentences: Int,
  val persistMemory: Boolean,
)

object HangoutModeGate {
  fun policyFor(mode: AssistantMode): ModeDecision =
    when (mode) {
      AssistantMode.COMMAND_ONLY ->
        ModeDecision(
          allowDeviceActions = true,
          maxReplySentences = 1,
          persistMemory = false,
        )
      AssistantMode.HANGOUT_CHAT ->
        ModeDecision(
          allowDeviceActions = false,
          maxReplySentences = 3,
          persistMemory = false,
        )
    }

  fun fromName(name: String?): AssistantMode {
    return AssistantMode.entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
      ?: AssistantMode.COMMAND_ONLY
  }

  /**
   * Trims a reply to at most [maxSentences] sentences (supporting Bangla '।' and English '.', '!', '?').
   */
  fun trimToMaxSentences(text: String, maxSentences: Int): String {
    val clean = text.trim()
    if (clean.isEmpty() || maxSentences <= 0) return ""
    val matches = Regex("[^।.!?]+[।.!?]*").findAll(clean).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()
    if (matches.size <= maxSentences) return clean
    return matches.take(maxSentences).joinToString(" ").trim()
  }
}
