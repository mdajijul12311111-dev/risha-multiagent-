package com.example.multiagent

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.multiagent.security.VoiceAcousticProfiler
import com.example.multiagent.security.VoiceAcousticSample
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Modular wrapper around Android's on-device/system [SpeechRecognizer] for voice commands.
 * Must be invoked on the main thread after RECORD_AUDIO runtime permission is granted.
 */
class VoiceCommandRecognizer(context: Context) {

  private val appContext = context.applicationContext
  private var recognizer: SpeechRecognizer? = null

  private val _isListening = MutableStateFlow(false)
  val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

  fun startListening(
    onResult: (String, VoiceAcousticSample) -> Unit,
    onError: (String) -> Unit,
  ) {
    if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
      _isListening.value = false
      onError("এই ডিভাইসে স্পিচ রিকগনিশন সাপোর্ট নেই।")
      return
    }

    stopListening()
    val instance =
      runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
    if (instance == null) {
      _isListening.value = false
      onError("ভয়েস রিকগনিশন চালু করা যায়নি।")
      return
    }

    val rmsSamples = mutableListOf<Float>()
    var speechBeginMs = 0L
    var speechEndMs = 0L

    recognizer = instance
    instance.setRecognitionListener(
      object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
          rmsSamples.clear()
          speechBeginMs = 0L
          speechEndMs = 0L
          _isListening.value = true
        }

        override fun onBeginningOfSpeech() {
          speechBeginMs = SystemClock.elapsedRealtime()
          _isListening.value = true
        }

        override fun onRmsChanged(rmsdB: Float) {
          if (rmsSamples.size < 400) {
            rmsSamples.add(rmsdB)
          }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
          speechEndMs = SystemClock.elapsedRealtime()
          _isListening.value = false
        }

        override fun onError(error: Int) {
          _isListening.value = false
          val reason =
            when (error) {
              SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "আগে মাইক্রোফোন পারমিশন Allow করুন।"
              SpeechRecognizer.ERROR_NO_MATCH,
              SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                "কোনো কথা শোনা যায়নি। আবার চেষ্টা করুন।"
              else -> "ভয়েস ইনপুট ত্রুটি (code=$error)।"
            }
          onError(reason)
        }

        override fun onResults(results: Bundle?) {
          _isListening.value = false
          val now = SystemClock.elapsedRealtime()
          val endMs = if (speechEndMs > 0L) speechEndMs else now
          val durationMs = if (speechBeginMs > 0L) (endMs - speechBeginMs).coerceAtLeast(0L) else 0L
          val confidence =
            results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)?.firstOrNull()
          val acousticSample =
            VoiceAcousticProfiler.analyzeRmsTelemetry(
              rmsSamplesDb = rmsSamples.toList(),
              durationMs = durationMs,
              confidenceScore = confidence,
            )

          val text =
            results
              ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
              ?.firstOrNull()
              ?.trim()
              .orEmpty()
          if (text.isNotEmpty()) {
            onResult(text, acousticSample)
          } else {
            onError("কমান্ড বোঝা যায়নি। আবার বলুন।")
          }
        }

        override fun onPartialResults(partialResults: Bundle?) = Unit

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
      }
    )

    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
      }

    _isListening.value = true
    runCatching { instance.startListening(intent) }.onFailure {
      _isListening.value = false
      onError("ভয়েস ইনপুট শুরু করা যায়নি।")
    }
  }

  fun stopListening() {
    _isListening.value = false
    runCatching {
      recognizer?.stopListening()
      recognizer?.destroy()
    }
    recognizer = null
  }
}
