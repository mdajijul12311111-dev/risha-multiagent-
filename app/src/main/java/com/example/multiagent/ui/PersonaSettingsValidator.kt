package com.example.multiagent.ui

import com.example.multiagent.voice.RealisticVoiceProtocol

data class SettingsValidationResult(
  val proxyUrlError: String? = null,
  val timeoutError: String? = null,
  val thresholdError: String? = null,
) {
  val isValid: Boolean
    get() = proxyUrlError == null && timeoutError == null && thresholdError == null
}

object PersonaSettingsValidator {
  const val MIN_COMMAND_TIMEOUT_SEC = 3
  const val MAX_COMMAND_TIMEOUT_SEC = 30
  const val MIN_HANGOUT_TIMEOUT_SEC = 30
  const val MAX_HANGOUT_TIMEOUT_SEC = 600
  const val MIN_LIVE_TIMEOUT_SEC = 60
  const val MAX_LIVE_TIMEOUT_SEC = 1_800

  const val MIN_MEDIUM_TRUST = 0.50f
  const val MAX_MEDIUM_TRUST = 0.90f
  const val MIN_HIGH_TRUST = 0.70f
  const val MAX_HIGH_TRUST = 0.98f
  const val MIN_TRUST_GAP = 0.05f

  fun validateProxyUrl(rawUrl: String): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    if (trimmed.any { it.isWhitespace() }) {
      return "URL-এ ফাঁকা স্পেস রাখা যাবে না।"
    }
    if (!trimmed.startsWith("https://", ignoreCase = true)) {
      return "শুধু বৈধ https:// URL ব্যবহার করুন (http:// অনুমোদিত নয়)।"
    }
    if (!RealisticVoiceProtocol.isValidHttpsEndpoint(trimmed)) {
      return "সঠিক HTTPS ডোমেইন দিন (যেমন: https://api.example.com/speak)।"
    }
    return null
  }

  fun validateTimeouts(
    commandSec: Int,
    hangoutSec: Int,
    liveCallSec: Int,
  ): String? {
    return when {
      commandSec !in MIN_COMMAND_TIMEOUT_SEC..MAX_COMMAND_TIMEOUT_SEC ->
        "Command টাইমআউট ${MIN_COMMAND_TIMEOUT_SEC}–${MAX_COMMAND_TIMEOUT_SEC} সেকেন্ডের মধ্যে হতে হবে।"
      hangoutSec !in MIN_HANGOUT_TIMEOUT_SEC..MAX_HANGOUT_TIMEOUT_SEC ->
        "Hangout টাইমআউট ${MIN_HANGOUT_TIMEOUT_SEC}–${MAX_HANGOUT_TIMEOUT_SEC} সেকেন্ডের মধ্যে হতে হবে।"
      liveCallSec !in MIN_LIVE_TIMEOUT_SEC..MAX_LIVE_TIMEOUT_SEC ->
        "Live Call টাইমআউট ${MIN_LIVE_TIMEOUT_SEC}–${MAX_LIVE_TIMEOUT_SEC} সেকেন্ডের মধ্যে হতে হবে।"
      else -> null
    }
  }

  fun validateThresholds(medium: Float, high: Float): String? {
    if (!medium.isFinite() || !high.isFinite()) {
      return "থ্রেশহোল্ড মান বৈধ সংখ্যা হতে হবে।"
    }
    if (medium < MIN_MEDIUM_TRUST - 0.001f || medium > MAX_MEDIUM_TRUST + 0.001f) {
      return "মাঝারি ট্রাস্ট ৫০%–৯০% এর মধ্যে হতে হবে।"
    }
    if (high < MIN_HIGH_TRUST - 0.001f || high > MAX_HIGH_TRUST + 0.001f) {
      return "উচ্চ ট্রাস্ট ৭০%–৯৮% এর মধ্যে হতে হবে।"
    }
    if (medium > high - MIN_TRUST_GAP + 0.001f) {
      return "মাঝারি ট্রাস্ট অবশ্যই উচ্চ ট্রাস্ট থেকে কমপক্ষে ৫% কম হতে হবে।"
    }
    return null
  }

  fun validate(state: PersonaSecuritySettingsState): SettingsValidationResult {
    return SettingsValidationResult(
      proxyUrlError = validateProxyUrl(state.ttsProxyUrl),
      timeoutError =
        validateTimeouts(
          commandSec = state.commandTimeoutSec,
          hangoutSec = state.hangoutTimeoutSec,
          liveCallSec = state.liveCallTimeoutSec,
        ),
      thresholdError =
        validateThresholds(
          medium = state.mediumTrustThreshold,
          high = state.highTrustThreshold,
        ),
    )
  }

  fun defaults(): PersonaSecuritySettingsState = PersonaSecuritySettingsState()
}
