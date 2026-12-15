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

enum class MicSessionState {
  STANDBY,
  LISTENING,
  PROCESSING,
  STOPPED,
}

class MicTimeoutController(
  private val context: Context,
  private val onStateChange: (MicSessionState, String) -> Unit,
  private val onPartialText: (String) -> Unit,
  private val onCommandCaptured: (String) -> Unit,
) {
  private val handler: Handler? =
    runCatching { Looper.getMainLooper()?.let { Handler(it) } }.getOrNull()
  private var speechRecognizer: SpeechRecognizer? = null
  private var currentState: MicSessionState = MicSessionState.STANDBY
  private var hasHeardSpeech = false

  // প্রস্তাবিত সময়সীমা (মিলিসেকেন্ড)
  private val initialSilenceTimeoutMs = 4_000L // শুরুতে কথা না বললে ৩-৫ সেকেন্ড (এখানে ৪ সেকেন্ড)
  private val maxCommandWindowMs = 10_000L // একটি কমান্ডের সর্বোচ্চ সীমা ৮-১৫ সেকেন্ড (এখানে ১০ সেকেন্ড)
  private val silenceAfterSpeechMs = 1_800L // কথা থামার পর ১.৫-২.৫ সেকেন্ড (এখানে ১.৮ সেকেন্ড)

  private val initialSilenceRunnable = Runnable {
    if (currentState == MicSessionState.LISTENING && !hasHeardSpeech) {
      closeMicToStandby("শুরুতে কোনো কথা শোনা যায়নি; মাইক Standby-তে ফেরা হয়েছে।")
    }
  }

  private val maxWindowRunnable = Runnable {
    if (currentState == MicSessionState.LISTENING) {
      closeMicToStandby("নির্ধারিত সর্বোচ্চ সময় শেষ; অযথা খোলা না রেখে মাইক বন্ধ করা হয়েছে।")
    }
  }

  fun startSession(languageCode: String = "bn-BD") {
    cancelTimers()
    releaseRecognizer()
    hasHeardSpeech = false

    val hasMicPermission =
      runCatching {
          ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        }
        .getOrDefault(false)

    if (!hasMicPermission) {
      setState(MicSessionState.STANDBY, "মাইক্রোফোন অনুমতি দেওয়া নেই; Standby অবস্থায় আছে।")
      return
    }

    val recognitionAvailable =
      runCatching { SpeechRecognizer.isRecognitionAvailable(context) }.getOrDefault(false)
    if (!recognitionAvailable) {
      setState(MicSessionState.STANDBY, "SpeechRecognizer পাওয়া যায়নি; Standby অবস্থায় আছে।")
      return
    }

    val sr =
      SpeechRecognizer.createSpeechRecognizer(context).apply {
        setRecognitionListener(
          object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
              setState(MicSessionState.LISTENING, "Listening... কথা বলুন")
              handler?.postDelayed(initialSilenceRunnable, initialSilenceTimeoutMs)
              handler?.postDelayed(maxWindowRunnable, maxCommandWindowMs)
            }

            override fun onBeginningOfSpeech() {
              hasHeardSpeech = true
              handler?.removeCallbacks(initialSilenceRunnable)
              setState(MicSessionState.LISTENING, "কথা ধরা হচ্ছে...")
            }

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
              handler?.removeCallbacks(initialSilenceRunnable)
              setState(MicSessionState.PROCESSING, "কথা শেষ; প্রসেস হচ্ছে...")
            }

            override fun onError(error: Int) {
              cancelTimers()
              releaseRecognizer()
              val msg =
                when (error) {
                  SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    "কথা শেষ হয়নি বা সময় পার হয়েছে; মাইক বন্ধ করে Standby-তে ফেরা হয়েছে।"
                  SpeechRecognizer.ERROR_NO_MATCH ->
                    "শব্দ স্পষ্ট বোঝা যায়নি; আবার Listen চেপে চেষ্টা করুন।"
                  else -> "মাইক সেশন থেমেছে (কোড: $error); Standby-তে ফেরা হয়েছে।"
                }
              setState(MicSessionState.STANDBY, msg)
            }

            override fun onResults(results: Bundle?) {
              val text =
                results
                  ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                  ?.firstOrNull()
                  ?.trim()
                  .orEmpty()

              // কমান্ড পাওয়ার সাথে সাথেই মাইক বন্ধ করা হয়
              cancelTimers()
              releaseRecognizer()

              if (text.isBlank()) {
                setState(
                  MicSessionState.STANDBY,
                  "কোনো কমান্ড পাওয়া যায়নি; Standby-তে ফেরা হয়েছে।",
                )
                return
              }

              setState(MicSessionState.PROCESSING, "কমান্ড পাওয়া গেছে: $text")
              onCommandCaptured(text)
            }

            override fun onPartialResults(partialResults: Bundle?) {
              val partial =
                partialResults
                  ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                  ?.firstOrNull()
                  ?.trim()
                  .orEmpty()
              if (partial.isNotBlank()) {
                hasHeardSpeech = true
                handler?.removeCallbacks(initialSilenceRunnable)
                onPartialText(partial)
              }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
          }
        )
      }

    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageCode)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(
          RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
          silenceAfterSpeechMs,
        )
        putExtra(
          RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
          silenceAfterSpeechMs,
        )
      }

    speechRecognizer = sr
    sr.startListening(intent)
  }

  fun finishCommandCycle(doneMessage: String = "কাজ শেষ; মাইক Standby-তে আছে।") {
    cancelTimers()
    releaseRecognizer()
    if (currentState != MicSessionState.STOPPED) {
      setState(MicSessionState.STANDBY, doneMessage)
    }
  }

  fun killImmediately(reason: String = "Kill Switch চালু — ০ দেরিতে মাইক ও সেশন বন্ধ।") {
    cancelTimers()
    releaseRecognizer()
    setState(MicSessionState.STOPPED, reason)
  }

  fun closeMicToStandby(message: String) {
    cancelTimers()
    releaseRecognizer()
    setState(MicSessionState.STANDBY, message)
  }

  fun currentSessionState(): MicSessionState = currentState

  private fun cancelTimers() {
    handler?.removeCallbacks(initialSilenceRunnable)
    handler?.removeCallbacks(maxWindowRunnable)
  }

  private fun releaseRecognizer() {
    runCatching { speechRecognizer?.cancel() }
    runCatching { speechRecognizer?.destroy() }
    speechRecognizer = null
  }

  private fun setState(next: MicSessionState, info: String) {
    currentState = next
    onStateChange(next, info)
  }

  fun destroy() {
    cancelTimers()
    releaseRecognizer()
  }
}
