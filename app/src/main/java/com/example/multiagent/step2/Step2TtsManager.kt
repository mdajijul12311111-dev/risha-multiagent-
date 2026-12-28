package com.example.multiagent.step2

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

enum class VoiceProfile(val labelBn: String) {
  FEMALE("মেয়ে ভয়েস"),
  MALE("ছেলে ভয়েস"),
}

enum class MoodState(val labelBn: String) {
  FRIENDLY_CLEAR("Friendly & Clear"),
  ENERGETIC("Energetic"),
  FOCUSED_URGENT("Focused/Urgent"),
  TIRED_STRESSED("Tired/Stressed"),
}

enum class AvatarState(val label: String) {
  IDLE("Idle"),
  LISTENING("Listening"),
  SPEAKING("Speaking"),
  EXECUTING("Executing"),
  STOPPED("Stopped"),
}

data class VoiceMoodConfig(
  val voiceProfile: VoiceProfile = VoiceProfile.FEMALE,
  val mood: MoodState = MoodState.FRIENDLY_CLEAR,
  val lockMood: Boolean = false,
  val silentMode: Boolean = false,
  val speechRateMultiplier: Float = 1.0f,
)

class Step2TtsManager(
  context: Context,
  private val onSpeakingStateChanged: ((Boolean) -> Unit)? = null,
) {
  private var tts: TextToSpeech? = null
  @Volatile private var ready = false

  init {
    val appCtx = runCatching { context.applicationContext ?: context }.getOrNull()
    if (appCtx != null) {
      tts =
        runCatching {
          TextToSpeech(appCtx) { status ->
            if (status == TextToSpeech.SUCCESS) {
              val banglaLocale = Locale.Builder().setLanguage("bn").setRegion("BD").build()
              val r = tts?.setLanguage(banglaLocale)
              ready =
                r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
              if (!ready) {
                tts?.language = Locale.getDefault()
                ready = true
              }
              tts?.setOnUtteranceProgressListener(
                object : UtteranceProgressListener() {
                  override fun onStart(utteranceId: String?) {
                    onSpeakingStateChanged?.invoke(true)
                  }

                  override fun onDone(utteranceId: String?) {
                    onSpeakingStateChanged?.invoke(false)
                  }

                  @Deprecated("Deprecated in Java")
                  override fun onError(utteranceId: String?) {
                    onSpeakingStateChanged?.invoke(false)
                  }

                  override fun onError(utteranceId: String?, errorCode: Int) {
                    onSpeakingStateChanged?.invoke(false)
                  }
                }
              )
            }
          }
        }.getOrNull()
    }
  }

  fun inferMood(text: String, current: MoodState, locked: Boolean): MoodState {
    if (locked) return current
    val lower = text.lowercase(Locale.ROOT)
    return when {
      lower.contains("দ্রুত") ||
        lower.contains("জরুরি") ||
        lower.contains("urgent") ||
        lower.contains("stop") -> MoodState.FOCUSED_URGENT
      lower.contains("ক্লান্ত") ||
        lower.contains("চাপ") ||
        lower.contains("tired") ||
        lower.contains("stressed") -> MoodState.TIRED_STRESSED
      lower.contains("দারুণ") || lower.contains("চমৎকার") || lower.endsWith("!") ->
        MoodState.ENERGETIC
      else -> MoodState.FRIENDLY_CLEAR
    }
  }

  internal fun computePitchAndRate(config: VoiceMoodConfig): Pair<Float, Float> {
    val pitch =
      when (config.voiceProfile) {
        VoiceProfile.FEMALE -> 1.08f
        VoiceProfile.MALE -> 0.88f
      }.coerceIn(0.70f, 1.40f)
    val baseRate =
      when (config.mood) {
        MoodState.FOCUSED_URGENT -> 1.06f
        MoodState.TIRED_STRESSED -> 0.90f
        else -> 0.98f
      }
    val userSpeed = config.speechRateMultiplier.coerceIn(0.9f, 1.2f)
    val rate = (baseRate * userSpeed).coerceIn(0.75f, 1.30f)
    return pitch to rate
  }

  private fun applyVoiceGender(engine: TextToSpeech, profile: VoiceProfile) {
    runCatching {
      val currentLocale = engine.language ?: Locale.getDefault()
      val voices = engine.voices ?: return
      val matchingLocaleVoices =
        voices.filter { it.locale?.language == currentLocale.language && !it.isNetworkConnectionRequired }
      val pool = if (matchingLocaleVoices.isNotEmpty()) matchingLocaleVoices else voices.toList()
      val wantFemale = profile == VoiceProfile.FEMALE
      val picked =
        pool.firstOrNull { v ->
          val n = v.name.lowercase(Locale.ROOT)
          if (wantFemale) n.contains("female") || n.contains("#female") || n.contains("-f") || n.contains("wavenet-a") || n.contains("wavenet-c")
          else n.contains("male") && !n.contains("female") || n.contains("#male") || n.contains("-m") || n.contains("wavenet-b") || n.contains("wavenet-d")
        }
      if (picked != null) {
        engine.voice = picked
      }
    }
  }

  fun speak(message: String, config: VoiceMoodConfig) {
    if (config.silentMode || message.isBlank() || !ready) return
    val engine = tts ?: return

    applyVoiceGender(engine, config.voiceProfile)
    val (pitch, rate) = computePitchAndRate(config)
    engine.setPitch(pitch)
    engine.setSpeechRate(rate)
    engine.speak(message, TextToSpeech.QUEUE_FLUSH, null, "step2_tts")
  }

  fun speakWithTone(
    message: String,
    config: VoiceMoodConfig,
    pitchOverride: Float,
    rateOverride: Float,
  ) {
    if (config.silentMode || message.isBlank() || !ready) return
    val engine = tts ?: return

    applyVoiceGender(engine, config.voiceProfile)
    val profilePitchOffset = if (config.voiceProfile == VoiceProfile.MALE) -0.15f else 0.04f
    val blendedPitch = (pitchOverride + profilePitchOffset).coerceIn(0.75f, 1.30f)
    val blendedRate = (rateOverride * config.speechRateMultiplier.coerceIn(0.9f, 1.2f)).coerceIn(0.80f, 1.30f)

    engine.setPitch(blendedPitch)
    engine.setSpeechRate(blendedRate)
    engine.speak(message, TextToSpeech.QUEUE_FLUSH, null, "step2_tts_emotion")
  }

  fun stopSpeaking() {
    runCatching { tts?.stop() }
    onSpeakingStateChanged?.invoke(false)
  }

  fun release() {
    runCatching { tts?.stop() }
    runCatching { tts?.shutdown() }
    tts = null
    ready = false
    onSpeakingStateChanged?.invoke(false)
  }
}
