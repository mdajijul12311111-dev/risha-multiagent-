package com.example.multiagent

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiAssistant"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES =
  listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
  )

sealed interface AiResponseState {
  data object Idle : AiResponseState
  data object Loading : AiResponseState
  data class Streaming(val text: String) : AiResponseState
  data class Success(val text: String) : AiResponseState
  data class Error(val message: String) : AiResponseState
}

data class AiChatTurn(
  val id: Long,
  val isUser: Boolean,
  val text: String,
)

class FirebaseAiAssistant {

  private fun buildSystemInstruction(): Content =
    content {
      text(
        "You are $AGENT_NAME, an intelligent, safety-conscious Android assistant. " +
          "Respond clearly and concisely in Bengali unless the user writes purely in English, " +
          "staying true to the requested persona and context."
      )
    }

  private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig =
        generationConfig {
          thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
      systemInstruction = buildSystemInstruction(),
    )

  private val primaryModel by lazy {
    createModel(modelName = PRIMARY_MODEL, level = ThinkingLevel.LOW)
  }

  private val fallbackModel by lazy {
    createModel(modelName = FALLBACK_MODEL, level = ThinkingLevel.MINIMAL)
  }

  private val chatHistory = mutableListOf<Content>()

  fun clearHistory() {
    chatHistory.clear()
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary model hit transient error; falling back", e)
    }
    return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
  }

  suspend fun streamReply(
    userMessage: String,
    persona: AgentPersona,
    userName: String,
    pinnedMemory: String,
    currentPackage: String?,
    busyModeEnabled: Boolean = false,
    onPartialText: (String) -> Unit,
  ): String {
    val displayUserName = userName.trim()
    val userAddressInstruction =
      if (displayUserName.isNotEmpty()) {
        "Address the user as '$displayUserName' when natural, and never use any other name for the user."
      } else {
        "Do not invent or use any name for the user."
      }

    val personaStyle =
      when (persona) {
        AgentPersona.VILLAIN -> "Adopt a dramatic, commanding villain-style flair (keep answers helpful and safe)."
        AgentPersona.CUTE_ROMANTIC -> "Adopt a warm, gentle, affectionate tone."
        AgentPersona.CALM_STRATEGIST -> "Adopt a calm, steady, analytical tone."
        AgentPersona.ENERGETIC_SCOUT -> "Adopt a bright, upbeat, enthusiastic tone."
      }

    val contextualPrompt = buildString {
      appendLine("[Context]")
      appendLine("Persona: ${persona.displayName} — $personaStyle")
      appendLine("User instruction: $userAddressInstruction")
      if (busyModeEnabled) {
        appendLine("Busy Mode: ON — keep responses brief, highlight urgent calls/messages first, and summarize clearly.")
      }
      if (pinnedMemory.isNotBlank()) {
        appendLine("Pinned memory: ${pinnedMemory.trim()}")
      }
      if (!currentPackage.isNullOrBlank()) {
        appendLine("Current foreground app package: $currentPackage")
      }
      appendLine()
      append("User message: $userMessage")
    }

    val replyText = runWithFallback { model ->
      val chat = model.startChat(history = chatHistory.toList())
      val accumulated = StringBuilder()
      chat.sendMessageStream(contextualPrompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) {
          accumulated.append(delta)
          onPartialText(accumulated.toString())
        }
      }
      accumulated.toString().trim()
    }

    if (replyText.isNotEmpty()) {
      chatHistory.add(content("user") { text(contextualPrompt) })
      chatHistory.add(content("model") { text(replyText) })
      if (chatHistory.size > 20) {
        chatHistory.subList(0, chatHistory.size - 20).clear()
      }
    }

    return replyText
  }

  suspend fun analyzeImage(
    bitmap: android.graphics.Bitmap,
    prompt: String =
      "এই ছবিটি ভালোভাবে বিশ্লেষণ করো: ভেতরের মূল বস্তু, রঙ এবং কোনো লেখা (OCR) থাকলে তা পরিষ্কারভাবে বাংলায় সংক্ষেপে লিখো।",
  ): String {
    val visionContent =
      content {
        image(bitmap)
        text(prompt)
      }
    return runWithFallback { model ->
      val response = model.generateContent(visionContent)
      response.text?.trim().orEmpty()
    }
  }
}
