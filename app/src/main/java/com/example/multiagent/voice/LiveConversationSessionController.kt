package com.example.multiagent.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import java.util.Locale

enum class LiveSessionPhase {
  STANDBY,
  LIVE_LISTENING,
  LIVE_THINKING,
  LIVE_SPEAKING,
  LIVE_STOPPED,
}

data class LiveTurnUiState(
  val phase: LiveSessionPhase = LiveSessionPhase.STANDBY,
  val livePartial: String = "",
  val lastSpoken: String = "",
  val lastReply: String = "",
  val statusNoteBn: String = "Standby · লাইভ টার্ন শুরু করতে ট্রিগার চাপুন",
  val micRmsDb: Float = 0f,
)

class LiveConversationSessionController(
  private val context: Context,
  private val onStateChanged: (LiveTurnUiState) -> Unit,
  private val onUserTurnFinalized: (spokenText: String, onSpeakReply: (String) -> Unit) -> Unit,
  private val onStopAllVoiceAndActions: () -> Unit,
) {
  private val mainHandler: Handler? =
    runCatching { Looper.getMainLooper()?.let { Handler(it) } }.getOrNull()
  private var recognizer: SpeechRecognizer? = null
  private var hasStartedSpeaking = false
  private var uiState = LiveTurnUiState()

  // লাইভ কথোপকথনের সময়সীমা (মিলিসেকেন্ড)
  private val initialWaitMs = 5_000L // শুরুতে ৪-৬ সেকেন্ড (এখানে ৫ সেকেন্ড)
  private val pauseSilenceMs = 2_500L // কথা থামার পর ২-৩ সেকেন্ড (এখানে ২.৫ সেকেন্ড)
  private val maxLiveTurnMs = 20_000L // একটি লাইভ টার্নের সর্বোচ্চ সীমা ১৫-৩০ সেকেন্ড (এখানে ২০ সেকেন্ড)

  private val noInitialSpeechRunnable = Runnable {
    if (uiState.phase == LiveSessionPhase.LIVE_LISTENING && !hasStartedSpeaking) {
      returnToStandby("শুরুতে ৫ সেকেন্ডে কথা শুরু হয়নি; মাইক বন্ধ করে Standby-তে ফেরা হয়েছে।")
    }
  }

  private val maxTurnLimitRunnable = Runnable {
    if (uiState.phase == LiveSessionPhase.LIVE_LISTENING) {
      returnToStandby(
        "লাইভ টার্নের সর্বোচ্চ সময়সীমা শেষ; ব্যাটারি ও প্রাইভেসি রক্ষায় মাইক বন্ধ করা হয়েছে।"
      )
    }
  }

  fun startLiveTurn(languageTag: String = "bn-BD") {
    // নতুন টার্ন শুরুর আগে আগের কথা বলা বা অ্যাকশন বন্ধ করুন
    onStopAllVoiceAndActions()
    clearTimers()
    releaseRecognizerOnly()
    hasStartedSpeaking = false

    val hasMicPermission =
      runCatching {
          ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        }
        .getOrDefault(false)

    if (!hasMicPermission) {
      returnToStandby("মাইক্রোফোন অনুমতি দেওয়া নেই; Standby-তে আছে।")
      return
    }

    val recognitionAvailable =
      runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
    if (!recognitionAvailable) {
      returnToStandby("এই ডিভাইসে SpeechRecognizer সেবা পাওয়া যায়নি; Standby-তে আছে।")
      return
    }

    val sr =
      SpeechRecognizer.createSpeechRecognizer(context).apply {
        setRecognitionListener(
          object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
              publish(
                uiState.copy(
                  phase = LiveSessionPhase.LIVE_LISTENING,
                  livePartial = "",
                  statusNoteBn = "লাইভ শুনছে... স্বাভাবিক গতিতে কথা বলুন",
                )
              )
              mainHandler?.postDelayed(noInitialSpeechRunnable, initialWaitMs)
              mainHandler?.postDelayed(maxTurnLimitRunnable, maxLiveTurnMs)
            }

            override fun onBeginningOfSpeech() {
              hasStartedSpeaking = true
              mainHandler?.removeCallbacks(noInitialSpeechRunnable)
              publish(
                uiState.copy(
                  phase = LiveSessionPhase.LIVE_LISTENING,
                  statusNoteBn = "কথা চলছে...",
                )
              )
            }

            override fun onRmsChanged(rmsdB: Float) {
              if (uiState.phase == LiveSessionPhase.LIVE_LISTENING) {
                val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                if (kotlin.math.abs(normalized - uiState.micRmsDb) >= 0.06f) {
                  publish(uiState.copy(micRmsDb = normalized))
                }
              }
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
              mainHandler?.removeCallbacks(noInitialSpeechRunnable)
              publish(
                uiState.copy(
                  phase = LiveSessionPhase.LIVE_THINKING,
                  statusNoteBn = "কথা শেষ; উত্তর তৈরি হচ্ছে...",
                )
              )
            }

            override fun onError(error: Int) {
              clearTimers()
              releaseRecognizerOnly()
              val msg =
                when (error) {
                  SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    "নীরবতা বা সময়সীমা শেষ; লাইভ মাইক বন্ধ করে Standby-তে ফেরা হয়েছে।"
                  SpeechRecognizer.ERROR_NO_MATCH ->
                    "কথা স্পষ্ট বোঝা যায়নি; আবার শুরু করতে ট্রিগার চাপুন।"
                  else -> "লাইভ সেশন থেমেছে (কোড: $error); Standby-তে ফেরা হয়েছে।"
                }
              returnToStandby(msg)
            }

            override fun onResults(results: Bundle?) {
              val spoken =
                results
                  ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                  ?.firstOrNull()
                  ?.trim()
                  .orEmpty()

              // টার্নের কথা পাওয়ার সাথে সাথেই মাইক বন্ধ করা হয়
              clearTimers()
              releaseRecognizerOnly()

              if (spoken.isBlank()) {
                returnToStandby("কোনো কথা ধরা পড়েনি; Standby-তে ফেরা হয়েছে।")
                return
              }

              val lower = spoken.lowercase(Locale.ROOT)
              if (lower == "stop" || lower == "থামো" || lower.contains("সব বন্ধ")) {
                killLiveImmediately("ভয়েসে 'থামো / Stop' আসায় সাথে সাথে সব বন্ধ করা হয়েছে।")
                return
              }

              publish(
                uiState.copy(
                  phase = LiveSessionPhase.LIVE_THINKING,
                  livePartial = "",
                  lastSpoken = spoken,
                  statusNoteBn = "উত্তর প্রসেস হচ্ছে...",
                )
              )

              onUserTurnFinalized(spoken) { replyText ->
                publish(
                  uiState.copy(
                    phase = LiveSessionPhase.LIVE_SPEAKING,
                    lastReply = replyText,
                    statusNoteBn = "উত্তর দেওয়া হচ্ছে...",
                  )
                )
              }
            }

            override fun onPartialResults(partialResults: Bundle?) {
              val partial =
                partialResults
                  ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                  ?.firstOrNull()
                  ?.trim()
                  .orEmpty()
              if (partial.isNotBlank() && uiState.phase == LiveSessionPhase.LIVE_LISTENING) {
                hasStartedSpeaking = true
                mainHandler?.removeCallbacks(noInitialSpeechRunnable)
                publish(uiState.copy(livePartial = partial))
              }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
          }
        )
      }

    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(
          RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
          pauseSilenceMs,
        )
        putExtra(
          RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
          pauseSilenceMs,
        )
      }

    recognizer = sr
    sr.startListening(intent)
  }

  fun markTurnCompleteToStandby(note: String = "টার্ন শেষ; মাইক Standby-তে আছে।") {
    clearTimers()
    releaseRecognizerOnly()
    if (uiState.phase != LiveSessionPhase.LIVE_STOPPED) {
      returnToStandby(note)
    }
  }

  fun returnToStandby(note: String = "Standby · Tap to Listen") {
    clearTimers()
    releaseRecognizerOnly()
    publish(
      uiState.copy(
        phase = LiveSessionPhase.STANDBY,
        livePartial = "",
        statusNoteBn = note,
        micRmsDb = 0f,
      )
    )
  }

  fun killLiveImmediately(note: String = "Kill Switch চালু — ০ দেরিতে লাইভ মাইক ও ভয়েস বন্ধ।") {
    clearTimers()
    releaseRecognizerOnly()
    onStopAllVoiceAndActions()
    publish(
      uiState.copy(
        phase = LiveSessionPhase.LIVE_STOPPED,
        livePartial = "",
        statusNoteBn = note,
        micRmsDb = 0f,
      )
    )
  }

  fun currentUiState(): LiveTurnUiState = uiState

  private fun clearTimers() {
    mainHandler?.removeCallbacks(noInitialSpeechRunnable)
    mainHandler?.removeCallbacks(maxTurnLimitRunnable)
  }

  private fun releaseRecognizerOnly() {
    runCatching { recognizer?.cancel() }
    runCatching { recognizer?.destroy() }
    recognizer = null
  }

  private fun publish(next: LiveTurnUiState) {
    uiState = next
    onStateChanged(next)
  }

  fun destroy() {
    clearTimers()
    releaseRecognizerOnly()
  }
}
