package com.example.multiagent.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

data class AssistantTurnUi(
  val isListening: Boolean = false,
  val isThinking: Boolean = false,
  val isSpeaking: Boolean = false,
  val heardText: String = "",
  val replyText: String = "",
  val errorText: String? = null,
)

class AssistantVoiceCycleManager(
  private val context: Context,
  private val scope: CoroutineScope,
  private val geminiEngine: GeminiOnlyVoiceEngine,
  private val onUiUpdate: (AssistantTurnUi) -> Unit,
  private val onSpokenCommandHandled: ((String) -> Boolean)? = null,
) {
  private var speechRecognizer: SpeechRecognizer? = null
  private var currentUi = AssistantTurnUi()

  fun startListening(languageTag: String = "bn-BD", roleName: String = "রিশা") {
    stopSpeakingOnly()
    if (
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      publish(
        currentUi.copy(
          isListening = false,
          isThinking = false,
          errorText = "মাইক্রোফোন পারমিশন চালু নেই।",
        )
      )
      return
    }
    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
      publish(
        currentUi.copy(
          isListening = false,
          errorText = "এই ডিভাইসে Speech Recognition পাওয়া যায়নি।",
        )
      )
      return
    }

    destroyRecognizer()
    val recognizer =
      SpeechRecognizer.createSpeechRecognizer(context).apply {
        setRecognitionListener(
          object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
              publish(currentUi.copy(isListening = true, errorText = null, heardText = "শুনছি..."))
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
              publish(currentUi.copy(isListening = false, isThinking = true))
            }

            override fun onError(error: Int) {
              publish(
                currentUi.copy(
                  isListening = false,
                  isThinking = false,
                  errorText = "কথা স্পষ্ট বোঝা যায়নি (কোড: $error)।",
                )
              )
            }

            override fun onResults(results: Bundle?) {
              val spoken =
                results
                  ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                  ?.firstOrNull()
                  ?.trim()
                  .orEmpty()

              if (spoken.isBlank()) {
                publish(
                  currentUi.copy(
                    isListening = false,
                    isThinking = false,
                    errorText = "কোনো কথা শোনা যায়নি।",
                  )
                )
                return
              }

              publish(
                currentUi.copy(
                  isListening = false,
                  isThinking = true,
                  heardText = spoken,
                  errorText = null,
                )
              )
              if (onSpokenCommandHandled?.invoke(spoken) == true) {
                publish(currentUi.copy(isListening = false, isThinking = false))
              } else {
                askGeminiAndSpeak(spoken, roleName)
              }
            }

            override fun onPartialResults(partialResults: Bundle?) {
              val partial =
                partialResults
                  ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                  ?.firstOrNull()
                  ?.trim()
              if (!partial.isNullOrBlank()) {
                publish(currentUi.copy(heardText = partial))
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
      }

    speechRecognizer = recognizer
    recognizer.startListening(intent)
  }

  private fun askGeminiAndSpeak(userPrompt: String, roleName: String) {
    scope.launch {
      val result = geminiEngine.askGeminiForVoice(userVoiceText = userPrompt, roleName = roleName)
      result
        .onSuccess { reply ->
          val isFemale = !roleName.contains("রিহাদ") && !roleName.contains("rihad", ignoreCase = true)
          publish(currentUi.copy(isThinking = false, isSpeaking = reply.isNotBlank(), replyText = reply))
          geminiEngine.speakGeminiReply(reply, isFemaleVoice = isFemale)
        }
        .onFailure { err ->
          publish(
            currentUi.copy(
              isThinking = false,
              isSpeaking = false,
              errorText = err.message ?: "Gemini থেকে উত্তর আনা যায়নি।",
            )
          )
        }
    }
  }

  fun updateSpeakingState(speaking: Boolean) {
    if (currentUi.isSpeaking != speaking) {
      publish(currentUi.copy(isSpeaking = speaking))
    }
  }

  fun stopAllVoice() {
    destroyRecognizer()
    geminiEngine.stopVoice()
    publish(currentUi.copy(isListening = false, isThinking = false, isSpeaking = false))
  }

  private fun stopSpeakingOnly() {
    geminiEngine.stopVoice()
  }

  private fun destroyRecognizer() {
    runCatching { speechRecognizer?.stopListening() }
    runCatching { speechRecognizer?.destroy() }
    speechRecognizer = null
  }

  internal fun publish(next: AssistantTurnUi) {
    currentUi = next
    onUiUpdate(next)
  }

  fun currentState(): AssistantTurnUi = currentUi

  fun release() {
    stopAllVoice()
    geminiEngine.release()
  }
}
