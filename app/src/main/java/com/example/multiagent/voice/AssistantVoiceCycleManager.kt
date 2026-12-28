package com.example.multiagent.voice

import android.content.Context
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
  context: Context,
  private val scope: CoroutineScope,
  private val geminiEngine: GeminiOnlyVoiceEngine,
  private val onUiUpdate: (AssistantTurnUi) -> Unit,
  private val onSpokenCommandHandled: ((String) -> Boolean)? = null,
) {
  private var currentUi = AssistantTurnUi()
  private var activeRoleName = "Elena"

  private val captureManager: RefinedVoiceCaptureManager =
    RefinedVoiceCaptureManager(
      context = context,
      onStateChanged = { capState ->
        when (capState.phase) {
          CapturePhase.LISTENING ->
            publish(
              currentUi.copy(
                isListening = true,
                isThinking = false,
                heardText = capState.partialText.ifBlank { capState.statusMessageBn },
                errorText = null,
              )
            )
          CapturePhase.PROCESSING ->
            publish(
              currentUi.copy(
                isListening = false,
                isThinking = true,
                heardText = capState.finalText.ifBlank { currentUi.heardText },
                errorText = null,
              )
            )
          CapturePhase.IDLE -> {
            val notice =
              if (
                capState.canRetry &&
                  capState.statusMessageBn != "Ready" &&
                  capState.statusMessageBn != "প্রস্তুত" &&
                  capState.statusMessageBn != "সম্পন্ন"
              ) {
                capState.statusMessageBn
              } else {
                null
              }
            publish(
              currentUi.copy(
                isListening = false,
                isThinking = false,
                heardText = capState.finalText.ifBlank { currentUi.heardText },
                errorText = notice,
              )
            )
          }
          CapturePhase.STOPPED ->
            publish(
              currentUi.copy(
                isListening = false,
                isThinking = false,
                errorText = null,
              )
            )
          CapturePhase.ERROR ->
            publish(
              currentUi.copy(
                isListening = false,
                isThinking = false,
                errorText = capState.statusMessageBn,
              )
            )
        }
      },
      onFinalCommandReady = { spoken ->
        publish(
          currentUi.copy(
            isListening = false,
            isThinking = true,
            heardText = spoken,
            errorText = null,
          )
        )
        if (onSpokenCommandHandled?.invoke(spoken) == true) {
          captureManager.markReadyIdle("সম্পন্ন")
          publish(currentUi.copy(isListening = false, isThinking = false, errorText = null))
        } else {
          askGeminiAndSpeak(spoken, activeRoleName)
        }
      },
    )

  fun startListening(languageTag: String = "bn-BD", roleName: String = "Elena") {
    activeRoleName = roleName
    stopSpeakingOnly()
    captureManager.startTriggeredListening(languageCode = languageTag)
  }

  private fun askGeminiAndSpeak(userPrompt: String, roleName: String) {
    scope.launch {
      val result = geminiEngine.askGeminiForVoice(userVoiceText = userPrompt, roleName = roleName)
      result
        .onSuccess { reply ->
          val isFemale = !roleName.contains("Ethan") && !roleName.contains("rihad", ignoreCase = true)
          captureManager.markReadyIdle("সম্পন্ন")
          publish(currentUi.copy(isThinking = false, isSpeaking = reply.isNotBlank(), replyText = reply))
          geminiEngine.speakGeminiReply(reply, isFemaleVoice = isFemale)
        }
        .onFailure { err ->
          captureManager.markReadyIdle("Ready")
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
    captureManager.stopMicImmediately()
    geminiEngine.stopVoice()
    publish(currentUi.copy(isListening = false, isThinking = false, isSpeaking = false, errorText = null))
  }

  private fun stopSpeakingOnly() {
    geminiEngine.stopVoice()
  }

  internal fun publish(next: AssistantTurnUi) {
    currentUi = next
    onUiUpdate(next)
  }

  fun currentState(): AssistantTurnUi = currentUi

  fun release() {
    captureManager.destroy()
    geminiEngine.release()
  }
}
