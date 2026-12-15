package com.example.multiagent.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

enum class CapturePhase {
  IDLE,
  LISTENING,
  PROCESSING,
  STOPPED,
  ERROR,
}

data class VoiceCaptureState(
  val phase: CapturePhase = CapturePhase.IDLE,
  val partialText: String = "",
  val finalText: String = "",
  val statusMessageBn: String = "প্রস্তুত",
  val canRetry: Boolean = false,
)

class RefinedVoiceCaptureManager(
  private val context: Context,
  private val onStateChanged: (VoiceCaptureState) -> Unit,
  private val onFinalCommandReady: (String) -> Unit,
) {
  private val mainHandler: Handler? =
    runCatching { Looper.getMainLooper()?.let { Handler(it) } }.getOrNull()
  private var recognizer: SpeechRecognizer? = null
  private var state = VoiceCaptureState()

  // সাইলেন্স ও সর্বোচ্চ শোনার সময়সীমা (মিলিসেকেন্ড)
  private val initialSilenceTimeoutMs = 4_000L
  private val maxListenWindowMs = 10_000L
  private val silenceCompleteMs = 1_800L
  private val possibleSilenceCompleteMs = 1_800L
  private var hasHeardSpeech = false

  private val initialSilenceRunnable = Runnable {
    if (state.phase == CapturePhase.LISTENING && !hasHeardSpeech) {
      stopMicImmediately(
        nextPhase = CapturePhase.IDLE,
        messageBn = "শুরুতে কোনো কথা শোনা যায়নি; মাইক Standby-তে ফেরা হয়েছে।",
        canRetry = true,
      )
    }
  }

  private val listenTimeoutRunnable = Runnable {
    if (state.phase == CapturePhase.LISTENING) {
      stopMicImmediately(
        nextPhase = CapturePhase.IDLE,
        messageBn = "নির্ধারিত সময়ে কথা শেষ হয়নি; মাইক বন্ধ করে Ready/Idle-এ ফেরা হয়েছে।",
        canRetry = true,
      )
    }
  }

  fun isAudioOrCallBusy(): Boolean {
    val hasPhoneStatePerm =
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE) ==
        PackageManager.PERMISSION_GRANTED
    val inCall =
      if (hasPhoneStatePerm) {
        runCatching {
          val telephony =
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
          @Suppress("DEPRECATION")
          val callState = telephony?.callState
          callState == TelephonyManager.CALL_STATE_OFFHOOK ||
            callState == TelephonyManager.CALL_STATE_RINGING
        }.getOrDefault(false)
      } else {
        false
      }

    val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    val audioModeBusy =
      audio?.mode == AudioManager.MODE_IN_CALL ||
        audio?.mode == AudioManager.MODE_IN_COMMUNICATION ||
        audio?.mode == AudioManager.MODE_RINGTONE
    val musicPlaying = audio?.isMusicActive == true

    return inCall || audioModeBusy || musicPlaying
  }

  fun startTriggeredListening(languageCode: String = "bn-BD") {
    cancelTimeouts()
    hasHeardSpeech = false

    if (
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      update(
        VoiceCaptureState(
          phase = CapturePhase.ERROR,
          statusMessageBn = "মাইক্রোফোন অনুমতি দেওয়া নেই।",
          canRetry = false,
        )
      )
      return
    }

    if (isAudioOrCallBusy()) {
      update(
        VoiceCaptureState(
          phase = CapturePhase.IDLE,
          statusMessageBn = "ফোন কল, রেকর্ডিং বা মিডিয়া চালু থাকায় মাইক পজ/ব্লক করা হয়েছে।",
          canRetry = true,
        )
      )
      return
    }

    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
      update(
        VoiceCaptureState(
          phase = CapturePhase.ERROR,
          statusMessageBn =
            "এই ডিভাইসে SpeechRecognizer সেবা পাওয়া যায়নি; ক্লাউড/টেক্সট ফলব্যাক ব্যবহার করুন।",
          canRetry = true,
        )
      )
      return
    }

    releaseRecognizerOnly()

    val sr =
      SpeechRecognizer.createSpeechRecognizer(context).apply {
        setRecognitionListener(
          object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
              update(
                state.copy(
                  phase = CapturePhase.LISTENING,
                  partialText = "",
                  statusMessageBn = "শুনছি... স্পষ্ট কমান্ড বলুন",
                  canRetry = false,
                )
              )
              mainHandler?.postDelayed(initialSilenceRunnable, initialSilenceTimeoutMs)
              mainHandler?.postDelayed(listenTimeoutRunnable, maxListenWindowMs)
            }

            override fun onBeginningOfSpeech() {
              hasHeardSpeech = true
              mainHandler?.removeCallbacks(initialSilenceRunnable)
              update(
                state.copy(
                  phase = CapturePhase.LISTENING,
                  statusMessageBn = "কথা ধরা হচ্ছে...",
                )
              )
            }

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
              mainHandler?.removeCallbacks(initialSilenceRunnable)
              mainHandler?.removeCallbacks(listenTimeoutRunnable)
              update(
                state.copy(
                  phase = CapturePhase.PROCESSING,
                  statusMessageBn = "কথা শেষ; প্রসেস করা হচ্ছে...",
                )
              )
            }

            override fun onError(error: Int) {
              cancelTimeouts()
              releaseRecognizerOnly()
              val (msg, phase, retry) = mapSpeechError(error)
              update(
                VoiceCaptureState(
                  phase = phase,
                  partialText = "",
                  finalText = state.finalText,
                  statusMessageBn = msg,
                  canRetry = retry,
                )
              )
            }

            override fun onResults(results: Bundle?) {
              cancelTimeouts()
              val matches =
                results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
              val finalSpoken = matches.firstOrNull()?.trim().orEmpty()
              val scores = results?.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES)
              val topConfidence = scores?.firstOrNull()

              releaseRecognizerOnly()

              if (finalSpoken.isEmpty()) {
                update(
                  VoiceCaptureState(
                    phase = CapturePhase.IDLE,
                    statusMessageBn = "শব্দ স্পষ্ট নয়; আবার চেষ্টা করুন।",
                    canRetry = true,
                  )
                )
                return
              }

              // কম-আস্থার অস্পষ্ট ট্রান্সক্রিপ্টে ঝুঁকিপূর্ণ অ্যাকশন ঠেকাতে সতর্কতা
              if (isLowConfidence(topConfidence)) {
                update(
                  VoiceCaptureState(
                    phase = CapturePhase.IDLE,
                    partialText = "",
                    finalText = finalSpoken,
                    statusMessageBn =
                      "কোলাহল বা অস্পষ্ট শব্দের কারণে কমান্ডটি নিশ্চিত করা যায়নি; আবার বলুন।",
                    canRetry = true,
                  )
                )
                return
              }

              // কমান্ড পাওয়ার সাথে সাথেই সর্বক্ষণ মাইক খোলা না রেখে বন্ধ করা হয়
              update(
                VoiceCaptureState(
                  phase = CapturePhase.PROCESSING,
                  partialText = "",
                  finalText = finalSpoken,
                  statusMessageBn = "কমান্ড: $finalSpoken",
                  canRetry = false,
                )
              )
              onFinalCommandReady(finalSpoken)
            }

            override fun onPartialResults(partialResults: Bundle?) {
              val partial =
                partialResults
                  ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                  ?.firstOrNull()
                  ?.trim()
                  .orEmpty()
              if (partial.isNotEmpty() && state.phase == CapturePhase.LISTENING) {
                hasHeardSpeech = true
                mainHandler?.removeCallbacks(initialSilenceRunnable)
                update(state.copy(partialText = partial))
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
          silenceCompleteMs,
        )
        putExtra(
          RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
          possibleSilenceCompleteMs,
        )
      }

    recognizer = sr
    sr.startListening(intent)
  }

  fun stopMicImmediately(
    nextPhase: CapturePhase = CapturePhase.STOPPED,
    messageBn: String = "মাইক ও লিসেনিং সাথে সাথে বন্ধ করা হয়েছে।",
    canRetry: Boolean = true,
  ) {
    cancelTimeouts()
    releaseRecognizerOnly()
    update(
      state.copy(
        phase = nextPhase,
        partialText = "",
        statusMessageBn = messageBn,
        canRetry = canRetry,
      )
    )
  }

  fun markReadyIdle(messageBn: String = "Ready") {
    cancelTimeouts()
    releaseRecognizerOnly()
    update(
      state.copy(
        phase = CapturePhase.IDLE,
        partialText = "",
        statusMessageBn = messageBn,
        canRetry = true,
      )
    )
  }

  fun currentState(): VoiceCaptureState = state

  internal fun isLowConfidence(confidence: Float?): Boolean {
    return confidence != null && confidence in 0.0f..0.25f
  }

  internal fun mapSpeechError(errorCode: Int): Triple<String, CapturePhase, Boolean> {
    return when (errorCode) {
      SpeechRecognizer.ERROR_NO_MATCH ->
        Triple("কথা বুঝতে পারা যায়নি; আবার স্পষ্ট করে বলুন।", CapturePhase.IDLE, true)
      SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
        Triple(
          "নির্ধারিত সময়ে কোনো কথা শোনা যায়নি; মাইক বন্ধ করে Ready/Idle-এ ফেরা হয়েছে।",
          CapturePhase.IDLE,
          true,
        )
      SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
        Triple(
          "নেটওয়ার্ক বা AI Speech ত্রুটি; অফলাইন/লোকাল কমান্ড ফলব্যাক সক্রিয় আছে।",
          CapturePhase.ERROR,
          true,
        )
      SpeechRecognizer.ERROR_AUDIO ->
        Triple("মাইক্রোফোন বিজি বা অডিও ইনপুটে সমস্যা হচ্ছে।", CapturePhase.ERROR, true)
      SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
        Triple("মাইক্রোফোন অনুমতি দেওয়া নেই।", CapturePhase.ERROR, false)
      else -> Triple("ভয়েস ক্যাপচারে সমস্যা হয়েছে (কোড: $errorCode)।", CapturePhase.ERROR, true)
    }
  }

  private fun releaseRecognizerOnly() {
    runCatching { recognizer?.cancel() }
    runCatching { recognizer?.destroy() }
    recognizer = null
  }

  private fun update(next: VoiceCaptureState) {
    state = next
    onStateChanged(next)
  }

  private fun cancelTimeouts() {
    mainHandler?.removeCallbacks(initialSilenceRunnable)
    mainHandler?.removeCallbacks(listenTimeoutRunnable)
  }

  fun destroy() {
    cancelTimeouts()
    releaseRecognizerOnly()
  }
}
