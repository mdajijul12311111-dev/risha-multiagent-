package com.example.multiagent.network

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class AiProviderOption(
  val displayName: String,
  val labelText: String,
  val placeholder: String,
  val keyPageButtonText: String,
  val apiKeyUrl: String,
) {
  GEMINI(
    "Google Gemini",
    "Google Gemini Key",
    "Enter AIzaSy...",
    "Get Google Gemini Key (Google AI Studio)",
    "https://aistudio.google.com/apikey",
  ),
  OPENAI(
    "OpenAI",
    "OpenAI API Key (Optional Fallback)",
    "Enter sk-proj-...",
    "Get OpenAI API Key (Platform)",
    "https://platform.openai.com/api-keys",
  ),
  ANTHROPIC(
    "Anthropic",
    "Anthropic API Key (Optional Fallback)",
    "Enter sk-ant-...",
    "Get Anthropic API Key (Console)",
    "https://console.anthropic.com/settings/keys",
  ),
  DEEPSEEK(
    "DeepSeek",
    "DeepSeek API Key (Optional Fallback)",
    "Enter sk-...",
    "Get DeepSeek API Key (Platform)",
    "https://platform.deepseek.com/api_keys",
  ),
  OPENROUTER(
    "OpenRouter",
    "OpenRouter API Key (Optional Fallback)",
    "Enter sk-or-v1-...",
    "Get OpenRouter API Key (Keys)",
    "https://openrouter.ai/keys",
  ),
  GROQ(
    "Groq Cloud",
    "Groq Cloud API Key (Optional Fallback)",
    "Enter gsk_...",
    "Get Groq Cloud API Key (Console)",
    "https://console.groq.com/keys",
  ),
}

class SecureKeyRepository(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences("risha_secure_prefs", Context.MODE_PRIVATE)

  fun saveActiveProvider(provider: AiProviderOption) {
    prefs.edit().putString("active_provider", provider.name).apply()
  }

  fun getActiveProvider(): AiProviderOption {
    val raw = prefs.getString("active_provider", AiProviderOption.GEMINI.name)
    return runCatching { AiProviderOption.valueOf(raw!!) }.getOrDefault(AiProviderOption.GEMINI)
  }

  fun saveKey(provider: AiProviderOption, key: String) {
    prefs.edit().putString("key_${provider.name}", key.trim()).apply()
  }

  fun getKey(provider: AiProviderOption): String =
    prefs.getString("key_${provider.name}", "").orEmpty()

  fun clearKey(provider: AiProviderOption) {
    prefs.edit().remove("key_${provider.name}").apply()
  }

  fun getAllKeys(): Map<AiProviderOption, String> =
    AiProviderOption.entries.associateWith { getKey(it) }
}

object AiNetworkClient {
  suspend fun generateCompanionReply(
    provider: AiProviderOption,
    apiKey: String,
    systemInstruction: String,
    userMessage: String,
  ): Result<String> =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isBlank()) {
        return@withContext Result.failure(
          IllegalStateException(
            "${provider.displayName}-এর API Key সেভ করা নেই। সেটিংস থেকে Key বসান।"
          )
        )
      }
      runCatching {
        when (provider) {
          AiProviderOption.GEMINI -> callGemini(cleanKey, systemInstruction, userMessage)
          AiProviderOption.OPENAI ->
            callOpenAiCompatible(
              endpoint = "https://api.openai.com/v1/chat/completions",
              model = "gpt-4o-mini",
              apiKey = cleanKey,
              systemInstruction = systemInstruction,
              userMessage = userMessage,
            )
          AiProviderOption.DEEPSEEK ->
            callOpenAiCompatible(
              endpoint = "https://api.deepseek.com/chat/completions",
              model = "deepseek-chat",
              apiKey = cleanKey,
              systemInstruction = systemInstruction,
              userMessage = userMessage,
            )
          AiProviderOption.OPENROUTER ->
            callOpenAiCompatible(
              endpoint = "https://openrouter.ai/api/v1/chat/completions",
              model = "openrouter/auto",
              apiKey = cleanKey,
              systemInstruction = systemInstruction,
              userMessage = userMessage,
            )
          AiProviderOption.GROQ ->
            callOpenAiCompatible(
              endpoint = "https://api.groq.com/openai/v1/chat/completions",
              model = "llama-3.3-70b-versatile",
              apiKey = cleanKey,
              systemInstruction = systemInstruction,
              userMessage = userMessage,
            )
          AiProviderOption.ANTHROPIC -> callAnthropic(cleanKey, systemInstruction, userMessage)
        }
      }
    }

  internal fun parseGeminiReply(body: String): String {
    val json = JSONObject(body)
    val candidates = json.optJSONArray("candidates") ?: error("Gemini empty candidates")
    if (candidates.length() == 0) error("Gemini returned no candidates")
    val parts =
      candidates.getJSONObject(0).getJSONObject("content").getJSONArray("parts")
    return parts.getJSONObject(0).getString("text").trim()
  }

  internal fun parseOpenAiCompatibleReply(body: String): String {
    val json = JSONObject(body)
    val choices = json.optJSONArray("choices") ?: error("AI empty choices")
    if (choices.length() == 0) error("AI returned no choices")
    return choices.getJSONObject(0).getJSONObject("message").getString("content").trim()
  }

  internal fun parseAnthropicReply(body: String): String {
    val json = JSONObject(body)
    val content = json.optJSONArray("content") ?: error("Anthropic empty content")
    if (content.length() == 0) error("Anthropic returned no content")
    return content.getJSONObject(0).getString("text").trim()
  }

  private fun readResponseBody(conn: HttpURLConnection): String {
    val stream =
      if (conn.responseCode in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
    return stream?.bufferedReader()?.use { it.readText() }.orEmpty()
  }

  private fun callGemini(apiKey: String, systemInstruction: String, userMessage: String): String {
    val candidateModels = listOf("gemini-3.5-flash-lite", "gemini-4-hydrogen")
    val payload =
      JSONObject().apply {
        put(
          "systemInstruction",
          JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction))),
        )
        put(
          "contents",
          JSONArray()
            .put(
              JSONObject()
                .put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
            ),
        )
      }
    var lastError: String? = null
    for (modelId in candidateModels) {
      val url =
        URL("https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent")
      val conn =
        (url.openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          setRequestProperty("Content-Type", "application/json; charset=utf-8")
          setRequestProperty("x-goog-api-key", apiKey)
          connectTimeout = 15_000
          readTimeout = 20_000
          doOutput = true
        }
      try {
        conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val body = readResponseBody(conn)
        if (code in 200..299) {
          return parseGeminiReply(body)
        }
        lastError = "Gemini HTTP $code: $body"
        if (code != 404) {
          error(lastError)
        }
      } finally {
        conn.disconnect()
      }
    }
    error(lastError ?: "Gemini model not found (HTTP 404)")
  }

  private fun callOpenAiCompatible(
    endpoint: String,
    model: String,
    apiKey: String,
    systemInstruction: String,
    userMessage: String,
  ): String {
    val conn =
      (URL(endpoint).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        setRequestProperty("Authorization", "Bearer $apiKey")
        connectTimeout = 15_000
        readTimeout = 20_000
        doOutput = true
      }
    try {
      val messages =
        JSONArray()
          .put(JSONObject().put("role", "system").put("content", systemInstruction))
          .put(JSONObject().put("role", "user").put("content", userMessage))
      val payload =
        JSONObject().apply {
          put("model", model)
          put("messages", messages)
        }
      conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
      val code = conn.responseCode
      val body = readResponseBody(conn)
      if (code !in 200..299) error("HTTP $code: $body")
      return parseOpenAiCompatibleReply(body)
    } finally {
      conn.disconnect()
    }
  }

  private fun callAnthropic(apiKey: String, systemInstruction: String, userMessage: String): String {
    val conn =
      (URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        setRequestProperty("x-api-key", apiKey)
        setRequestProperty("anthropic-version", "2023-06-01")
        connectTimeout = 15_000
        readTimeout = 20_000
        doOutput = true
      }
    try {
      val payload =
        JSONObject().apply {
          put("model", "claude-3-5-haiku-latest")
          put("max_tokens", 400)
          put("system", systemInstruction)
          put(
            "messages",
            JSONArray().put(JSONObject().put("role", "user").put("content", userMessage)),
          )
        }
      conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
      val code = conn.responseCode
      val body = readResponseBody(conn)
      if (code !in 200..299) error("Anthropic HTTP $code: $body")
      return parseAnthropicReply(body)
    } finally {
      conn.disconnect()
    }
  }
}
