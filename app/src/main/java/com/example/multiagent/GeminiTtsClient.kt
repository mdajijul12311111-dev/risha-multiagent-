package com.example.multiagent

import android.util.Base64
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class TtsAudioResult(
  val bytes: ByteArray,
  val mimeType: String,
  val extension: String,
)

/**
 * Calls the Gemini REST API (using the user's BYOK API key via x-goog-api-key header)
 * to synthesize persona-styled Bengali speech audio and returns raw bytes + MIME type.
 */
class GeminiTtsClient(
  private val apiKey: String,
  private val modelName: String = "gemini-3.1-flash-tts-preview",
) {

  suspend fun synthesizeSpeech(
    text: String,
    persona: AgentPersona,
    gender: VoiceGender,
    userName: String = "",
  ): Result<TtsAudioResult> =
    withContext(Dispatchers.IO) {
      val cleanKey = apiKey.trim()
      if (cleanKey.isEmpty()) {
        return@withContext Result.failure(IllegalStateException("API Key পাওয়া যায়নি।"))
      }

      val styleHint =
        when (persona) {
          AgentPersona.VILLAIN -> "Speak in a slow, dramatic, low tone."
          AgentPersona.CUTE_ROMANTIC -> "Speak in a warm, gentle, affectionate tone."
          AgentPersona.CALM_STRATEGIST -> "Speak in a calm, steady, clear tone."
          AgentPersona.ENERGETIC_SCOUT -> "Speak in a bright, upbeat, brisk tone."
        }
      val genderHint =
        when (gender) {
          VoiceGender.BOY -> "Use a male voice."
          VoiceGender.GIRL -> "Use a female voice."
        }

      val displayUserName = userName.trim()
      val userAddressInstruction =
        if (displayUserName.isNotEmpty()) {
          "Address the user as '$displayUserName' when natural, and never use any other name for the user."
        } else {
          "Do not invent or use any name for the user."
        }

      val spokenPrompt =
        if (persona.prefix.isNotEmpty() && !text.startsWith(persona.prefix)) {
          "${persona.prefix}$text"
        } else {
          text
        }
      val prompt =
        "Your name is $AGENT_NAME. $userAddressInstruction $genderHint $styleHint Say clearly in Bengali: $spokenPrompt"

      val modelsToTry = listOf(modelName, "gemini-3.1-flash-tts-preview").distinct()
      var lastError: Throwable? = null

      for (candidateModel in modelsToTry) {
        val attempt = requestAudioFromModel(candidateModel, cleanKey, prompt, gender)
        if (attempt.isSuccess) {
          return@withContext attempt
        }
        lastError = attempt.exceptionOrNull()
      }

      Result.failure(lastError ?: IllegalStateException("Gemini TTS ব্যর্থ হয়েছে।"))
    }

  private fun requestAudioFromModel(
    model: String,
    cleanKey: String,
    prompt: String,
    gender: VoiceGender,
  ): Result<TtsAudioResult> {
    var conn: HttpURLConnection? = null
    return try {
      val endpoint =
        URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")

      conn =
        (endpoint.openConnection() as HttpURLConnection).apply {
          requestMethod = "POST"
          setRequestProperty("Content-Type", "application/json; charset=utf-8")
          setRequestProperty("x-goog-api-key", cleanKey)
          doOutput = true
          connectTimeout = 10_000
          readTimeout = 20_000
        }

      val voiceName =
        when (gender) {
          VoiceGender.BOY -> "Puck"
          VoiceGender.GIRL -> "Aoede"
        }

      val speechConfig =
        JSONObject().put(
          "voiceConfig",
          JSONObject().put(
            "prebuiltVoiceConfig",
            JSONObject().put("voiceName", voiceName),
          ),
        )

      val generationConfig =
        JSONObject().apply {
          put("responseModalities", JSONArray().put("AUDIO"))
          put("speechConfig", speechConfig)
        }

      val payload =
        JSONObject().apply {
          put(
            "contents",
            JSONArray().put(
              JSONObject().put(
                "parts",
                JSONArray().put(JSONObject().put("text", prompt)),
              )
            ),
          )
          put("generationConfig", generationConfig)
        }

      conn.outputStream.use { os ->
        os.write(payload.toString().toByteArray(Charsets.UTF_8))
      }

      val code = conn.responseCode
      val stream = if (code in 200..299) conn.inputStream else conn.errorStream
      val rawResponse = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

      if (code !in 200..299) {
        val apiMsg =
          runCatching {
            JSONObject(rawResponse).optJSONObject("error")?.optString("message")
          }.getOrNull().orEmpty()
        return Result.failure(
          IllegalStateException("TTS HTTP $code: ${apiMsg.ifBlank { rawResponse.take(160) }}")
        )
      }

      val json = JSONObject(rawResponse)
      val parts =
        json
          .optJSONArray("candidates")
          ?.optJSONObject(0)
          ?.optJSONObject("content")
          ?.optJSONArray("parts")

      if (parts != null) {
        for (i in 0 until parts.length()) {
          val inlineData = parts.optJSONObject(i)?.optJSONObject("inlineData")
          val b64 = inlineData?.optString("data").orEmpty()
          val mime =
            inlineData?.optString("mimeType").orEmpty().ifBlank { "audio/pcm;rate=24000" }
          if (b64.isNotBlank()) {
            val decoded = Base64.decode(b64, Base64.DEFAULT)
            val ext =
              when {
                mime.contains("mp3", ignoreCase = true) ||
                  mime.contains("mpeg", ignoreCase = true) -> "mp3"
                mime.contains("pcm", ignoreCase = true) ||
                  mime.contains("l16", ignoreCase = true) -> "pcm"
                else -> "wav"
              }
            return Result.success(TtsAudioResult(decoded, mime, ext))
          }
        }
      }

      Result.failure(IllegalStateException("রেসপন্সে অডিও অংশ পাওয়া যায়নি।"))
    } catch (e: Exception) {
      Result.failure(e)
    } finally {
      conn?.disconnect()
    }
  }
}
