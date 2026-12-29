package com.example.multiagent.voice

enum class CanonicalOption {
  KILL_SWITCH,
  LISTEN,
  CONFIRM_ACTION,
  VOICE_VERIFY_STATUS,
  SCAN_DEVICE,
  PERSONA_ELENA,
  PERSONA_ETHAN,
}

object OptionConsolidator {
  private val aliasMap: Map<String, CanonicalOption> =
    mapOf(
      // Stop / Kill Switch
      "kill_switch" to CanonicalOption.KILL_SWITCH,
      "stop" to CanonicalOption.KILL_SWITCH,
      "সব বন্ধ" to CanonicalOption.KILL_SWITCH,
      "থামো" to CanonicalOption.KILL_SWITCH,
      // Listen
      "listen" to CanonicalOption.LISTEN,
      "mic" to CanonicalOption.LISTEN,
      "শুনছে" to CanonicalOption.LISTEN,
      // Confirm
      "confirm" to CanonicalOption.CONFIRM_ACTION,
      "approve" to CanonicalOption.CONFIRM_ACTION,
      "কনফার্ম" to CanonicalOption.CONFIRM_ACTION,
      // Voice status
      "voice_verify" to CanonicalOption.VOICE_VERIFY_STATUS,
      "enroll" to CanonicalOption.VOICE_VERIFY_STATUS,
      "ভয়েস ভেরিফাই" to CanonicalOption.VOICE_VERIFY_STATUS,
      "ভয়েস ভেরিফাই" to CanonicalOption.VOICE_VERIFY_STATUS,
      // Scan
      "scan" to CanonicalOption.SCAN_DEVICE,
      "audit" to CanonicalOption.SCAN_DEVICE,
      "স্ক্যান" to CanonicalOption.SCAN_DEVICE,
      // Personas (Elena & Ethan + legacy aliases)
      "elena" to CanonicalOption.PERSONA_ELENA,
      "এলেনা" to CanonicalOption.PERSONA_ELENA,
      "risha" to CanonicalOption.PERSONA_ELENA,
      "রিসা" to CanonicalOption.PERSONA_ELENA,
      "রিশা" to CanonicalOption.PERSONA_ELENA,
      "ethan" to CanonicalOption.PERSONA_ETHAN,
      "ইথান" to CanonicalOption.PERSONA_ETHAN,
      "rihad" to CanonicalOption.PERSONA_ETHAN,
      "রিহাদ" to CanonicalOption.PERSONA_ETHAN,
    )

  fun resolve(rawKey: String): CanonicalOption? {
    val normalized = rawKey.trim().lowercase()
    return aliasMap[normalized]
  }

  fun labelBn(option: CanonicalOption): String =
    when (option) {
      CanonicalOption.KILL_SWITCH -> "Kill Switch"
      CanonicalOption.LISTEN -> "Listen"
      CanonicalOption.CONFIRM_ACTION -> "Confirm"
      CanonicalOption.VOICE_VERIFY_STATUS -> "ভয়েস স্ট্যাটাস"
      CanonicalOption.SCAN_DEVICE -> "ডিভাইস স্ক্যান"
      CanonicalOption.PERSONA_ELENA -> AssistantPersona.ELENA.displayName
      CanonicalOption.PERSONA_ETHAN -> AssistantPersona.ETHAN.displayName
    }
}
