package com.example.multiagent.voice

enum class AssistantPersona(
  val displayName: String,
  val displayNameBn: String,
  val voiceModelId: String,
  val styleHint: String,
) {
  ELENA(
    displayName = "Elena",
    displayNameBn = "এলেনা",
    voiceModelId = "gemini-live-female-natural",
    styleHint = "warm, natural, expressive",
  ),
  ETHAN(
    displayName = "Ethan",
    displayNameBn = "ইথান",
    voiceModelId = "gemini-live-male-natural",
    styleHint = "calm, clear, conversational",
  ),
}
