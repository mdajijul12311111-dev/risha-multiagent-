package com.example.multiagent

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class TtsStatus {
  INITIALIZING,
  READY,
  SAFE_FALLBACK,
}

/**
 * Manages Android TextToSpeech synthesis with 4 distinct agent personas and
 * Boy/Girl voice selection, caching detected offline voices and falling back
 * gracefully to pitch-tuned default voice if gendered voices are unavailable.
 */
class TtsPersonaManager(context: Context) {

  private val appContext = context.applicationContext

  private val _status = MutableStateFlow(TtsStatus.INITIALIZING)
  val status: StateFlow<TtsStatus> = _status.asStateFlow()

  private val _activeVoiceLabel = MutableStateFlow("Initializing engine…")
  val activeVoiceLabel: StateFlow<String> = _activeVoiceLabel.asStateFlow()

  private val _isSpeaking = MutableStateFlow(false)
  val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

  private var currentPersona: AgentPersona = AgentPersona.CALM_STRATEGIST
  private var currentGender: VoiceGender = VoiceGender.GIRL
  private var pitchOverride: Float? = null
  private var rateOverride: Float? = null
  private var isEngineAvailable = false
  private var cachedMaleVoice: Voice? = null
  private var cachedFemaleVoice: Voice? = null

  private val tts: TextToSpeech =
    TextToSpeech(appContext) { initStatus ->
      if (initStatus == TextToSpeech.SUCCESS) {
        val localeResult = setBestLocale()
        if (localeResult) {
          isEngineAvailable = true
          attachUtteranceListener()
          detectVoices()
          applyVoiceConfig(currentPersona, currentGender)
          AuditLogger.log(
            source = "TtsPersonaManager",
            message = "TTS engine ready (${_activeVoiceLabel.value}).",
            severity = AuditSeverity.SUCCESS,
          )
        } else {
          isEngineAvailable = false
          _status.value = TtsStatus.SAFE_FALLBACK
          _activeVoiceLabel.value = "Locale unsupported (text-only fallback)"
          AuditLogger.log(
            source = "TtsPersonaManager",
            message = "TTS locale unsupported; using silent safe fallback.",
            severity = AuditSeverity.BLOCKED,
          )
        }
      } else {
        isEngineAvailable = false
        _status.value = TtsStatus.SAFE_FALLBACK
        _activeVoiceLabel.value = "No TTS engine (safe fallback)"
        AuditLogger.log(
          source = "TtsPersonaManager",
          message = "TTS initialization failed (code=$initStatus); safe fallback active.",
          severity = AuditSeverity.BLOCKED,
        )
      }
    }

  private fun setBestLocale(): Boolean {
    val candidates = listOf(Locale.forLanguageTag("bn-BD"), Locale.getDefault(), Locale.US)
    for (locale in candidates) {
      val res = tts.setLanguage(locale)
      if (res != TextToSpeech.LANG_MISSING_DATA && res != TextToSpeech.LANG_NOT_SUPPORTED) {
        return true
      }
    }
    return false
  }

  private fun detectVoices() {
    val voices = runCatching { tts.voices }.getOrNull().orEmpty()
    if (voices.isEmpty()) return

    val offlineCandidates =
      voices.filter { !it.isNetworkConnectionRequired }.ifEmpty { voices.toList() }
    val nonEspeakCandidates =
      offlineCandidates.filter { !it.name.contains("espeak", ignoreCase = true) }
        .ifEmpty { offlineCandidates }
    val targetLang = tts.voice?.locale?.language ?: Locale.getDefault().language
    val langMatched =
      nonEspeakCandidates
        .filter { it.locale.language == targetLang || it.locale.language == Locale.US.language }
        .ifEmpty { nonEspeakCandidates }

    val maleTokens = listOf("male", "-m-", "man", "boy", "iom", "iol", "tpd", "rjs", "gbd")
    val femaleTokens = listOf("female", "-f-", "woman", "girl", "sfg", "tpc", "tpf", "iob", "gba")

    cachedMaleVoice =
      langMatched.firstOrNull { v ->
        val name = v.name.lowercase(Locale.ROOT)
        val features = v.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()
        val haystack = "$name $features"
        (maleTokens.any { haystack.contains(it) } || name.endsWith("-m")) &&
          !haystack.contains("female")
      }

    cachedFemaleVoice =
      langMatched.firstOrNull { v ->
        val name = v.name.lowercase(Locale.ROOT)
        val features = v.features?.joinToString(" ")?.lowercase(Locale.ROOT).orEmpty()
        val haystack = "$name $features"
        (femaleTokens.any { haystack.contains(it) } || name.endsWith("-f")) &&
          !haystack.contains(" male")
      } ?: langMatched.firstOrNull()
  }

  fun configure(
    persona: AgentPersona,
    gender: VoiceGender,
    customPitch: Float? = pitchOverride,
    customRate: Float? = rateOverride,
  ) {
    currentPersona = persona
    currentGender = gender
    pitchOverride = customPitch
    rateOverride = customRate
    if (isEngineAvailable) {
      applyVoiceConfig(persona, gender)
    }
  }

  fun speak(
    text: String,
    persona: AgentPersona = currentPersona,
    gender: VoiceGender = currentGender,
    interruptCurrent: Boolean = true,
  ) {
    val cleanText = text.trim()
    if (cleanText.isEmpty()) return
    val spokenText =
      if (persona.prefix.isNotEmpty() && !cleanText.startsWith(persona.prefix)) {
        "${persona.prefix}$cleanText"
      } else {
        cleanText
      }

    currentPersona = persona
    currentGender = gender

    if (!isEngineAvailable) {
      AuditLogger.log(
        source = "TtsPersonaManager",
        message = "[${persona.displayName}/${gender.displayName} fallback] $spokenText",
        severity = AuditSeverity.INFO,
      )
      return
    }

    applyVoiceConfig(persona, gender)
    val queueMode = if (interruptCurrent) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
    val utteranceId = "ut_${System.currentTimeMillis()}"
    val result = tts.speak(spokenText, queueMode, null, utteranceId)
    if (result == TextToSpeech.ERROR) {
      _status.value = TtsStatus.SAFE_FALLBACK
      AuditLogger.log(
        source = "TtsPersonaManager",
        message = "TTS speak error; logged message in safe fallback mode.",
        severity = AuditSeverity.BLOCKED,
      )
    } else {
      AuditLogger.log(
        source = "TtsPersonaManager",
        message = "Spoke (${persona.displayName}, ${gender.displayName}): \"$spokenText\"",
        severity = AuditSeverity.INFO,
      )
    }
  }

  fun speakExcited(message: String) {
    val cleanText = message.trim()
    if (cleanText.isEmpty()) return

    if (!isEngineAvailable) {
      AuditLogger.log(
        source = "PlayfulExcitedSpeaker",
        message = "[Excited fallback] $cleanText",
        severity = AuditSeverity.INFO,
      )
      return
    }

    tts.setPitch(1.32f)
    tts.setSpeechRate(1.14f)
    val result = tts.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "excited_coach_tts")
    if (result == TextToSpeech.ERROR) {
      _status.value = TtsStatus.SAFE_FALLBACK
      AuditLogger.log(
        source = "PlayfulExcitedSpeaker",
        message = "TTS excited speak error; fallback active.",
        severity = AuditSeverity.BLOCKED,
      )
    } else {
      AuditLogger.log(
        source = "PlayfulExcitedSpeaker",
        message = "Coach: \"$cleanText\"",
        severity = AuditSeverity.INFO,
      )
    }
  }

  fun stop() {
    _isSpeaking.value = false
    runCatching { tts.stop() }
  }

  fun release() {
    _isSpeaking.value = false
    runCatching {
      tts.stop()
      tts.shutdown()
    }
  }

  private fun attachUtteranceListener() {
    tts.setOnUtteranceProgressListener(
      object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
          _isSpeaking.value = true
        }

        override fun onDone(utteranceId: String?) {
          _isSpeaking.value = false
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
          _isSpeaking.value = false
        }

        override fun onError(utteranceId: String?, errorCode: Int) {
          _isSpeaking.value = false
        }
      }
    )
  }

  private fun applyVoiceConfig(persona: AgentPersona, gender: VoiceGender) {
    val matchedVoice =
      when (gender) {
        VoiceGender.BOY -> cachedMaleVoice
        VoiceGender.GIRL -> cachedFemaleVoice
      }

    val basePitch = pitchOverride ?: persona.pitch
    val effectivePitch =
      if (pitchOverride != null) {
        basePitch.coerceIn(0.80f, 1.25f)
      } else {
        when (gender) {
          VoiceGender.BOY ->
            if (matchedVoice != null) (basePitch * 0.94f).coerceIn(0.80f, 1.25f)
            else (basePitch * 0.88f).coerceIn(0.80f, 1.25f)
          VoiceGender.GIRL ->
            if (matchedVoice != null) (basePitch * 1.05f).coerceIn(0.80f, 1.25f)
            else (basePitch * 1.12f).coerceIn(0.80f, 1.25f)
        }
      }

    val effectiveRate = (rateOverride ?: persona.speechRate).coerceIn(0.75f, 1.30f)
    tts.setPitch(effectivePitch)
    tts.setSpeechRate(effectiveRate)

    if (matchedVoice != null) {
      tts.voice = matchedVoice
      _status.value = TtsStatus.READY
      _activeVoiceLabel.value = "${gender.displayName} (${matchedVoice.name})"
    } else {
      runCatching { tts.defaultVoice?.let { tts.voice = it } }
      _status.value = TtsStatus.SAFE_FALLBACK
      _activeVoiceLabel.value =
        "${gender.displayName} fallback (${String.format(Locale.US, "%.2f", effectivePitch)}x)"
    }
  }
}
