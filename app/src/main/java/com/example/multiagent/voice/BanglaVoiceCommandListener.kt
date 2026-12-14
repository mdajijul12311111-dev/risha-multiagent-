package com.example.multiagent.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class BanglaVoiceCommandListener(
  private val context: Context,
  private val onListeningStateChanged: (isListening: Boolean, statusBangla: String) -> Unit,
  private val onSpokenCommand: (recognizedText: String) -> Unit,
  private val onErrorBangla: (errorMessage: String) -> Unit,
) {
  private val appContext = context.applicationContext
  private var speechRecognizer: SpeechRecognizer? = null
  private var isListening = false

  fun isAvailable(): Boolean =
    runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)

  fun startListeningBangla() {
    if (!isAvailable()) {
      onErrorBangla("এই ডিভাইসে SpeechRecognizer সাপোর্ট করছে না বা অফলাইনে আছে।")
      return
    }

    stopListening()

    val created =
      runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }.getOrNull()
    if (created == null) {
      onErrorBangla("ভয়েস রিকগনিশন চালু করা যায়নি।")
      return
    }

    created.setRecognitionListener(
      object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
          isListening = true
          onListeningStateChanged(true, "শুনছি... (বাংলা)")
        }

        override fun onBeginningOfSpeech() {
          onListeningStateChanged(true, "কথা শুনছি...")
        }

        override fun onRmsChanged(rmsdB: Float) = Unit

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
          isListening = false
          onListeningStateChanged(false, "প্রসেস করছি...")
        }

        override fun onError(error: Int) {
          isListening = false
          onListeningStateChanged(false, "অপেক্ষমাণ")
          onErrorBangla(mapErrorCodeToBangla(error))
        }

        override fun onResults(results: Bundle?) {
          isListening = false
          onListeningStateChanged(false, "অপেক্ষমাণ")
          val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
          val bestText = matches?.firstOrNull()?.trim().orEmpty()
          if (bestText.isNotEmpty()) {
            onSpokenCommand(bestText)
          } else {
            onErrorBangla("কোনো কথা শনাক্ত করা যায়নি।")
          }
        }

        override fun onPartialResults(partialResults: Bundle?) {
          val partial =
            partialResults
              ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
              ?.firstOrNull()
              ?.trim()
          if (!partial.isNullOrEmpty()) {
            onListeningStateChanged(true, "শুনছি: $partial")
          }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
      }
    )

    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "bn-BD")
        putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
      }

    speechRecognizer = created
    runCatching { created.startListening(intent) }.onFailure {
      isListening = false
      onListeningStateChanged(false, "অপেক্ষমাণ")
      onErrorBangla("ভয়েস ইনপুট শুরু করা যায়নি।")
    }
  }

  fun stopListening() {
    isListening = false
    runCatching {
      speechRecognizer?.stopListening()
      speechRecognizer?.destroy()
    }
    speechRecognizer = null
    onListeningStateChanged(false, "অপেক্ষমাণ")
  }

  companion object {
    fun mapErrorCodeToBangla(error: Int): String =
      when (error) {
        SpeechRecognizer.ERROR_AUDIO -> "অডিও রেকর্ডিংয়ে সমস্যা হয়েছে।"
        SpeechRecognizer.ERROR_CLIENT -> "ক্লায়েন্ট সাইড থেকে ভয়েস বন্ধ হয়েছে।"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
          "মাইক্রোফোন (RECORD_AUDIO) পারমিশন দেওয়া নেই।"
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "নেটওয়ার্কে সমস্যা হয়েছে।"
        SpeechRecognizer.ERROR_NO_MATCH -> "কোনো স্পষ্ট বাংলা কথা বোঝা যায়নি।"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ভয়েস রিকগনাইজার এখন ব্যস্ত।"
        SpeechRecognizer.ERROR_SERVER -> "সার্ভারে সমস্যা হয়েছে।"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কোনো কথা শোনা যায়নি, আবার চেষ্টা করুন।"
        else -> "ভয়েস ইনপুটে ত্রুটি (কোড: $error)।"
      }
  }
}
