package com.example.multiagent.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class GeminiOnlyVoiceEngine(
  context: Context,
  private val apiKeyProvider: () -> String,
  private val onSpeakingStateChange: (Boolean) -> Unit = {},
) {
  private var tts: TextToSpeech? = null
  private var ttsReady = false

  init {
    tts =
      TextToSpeech(context.applicationContext) { status ->
        if (status == TextToSpeech.SUCCESS) {
          tts?.language = Locale.forLanguageTag("bn-BD")
          tts?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
              override fun onStart(utteranceId: String?) {
                onSpeakingStateChange(true)
              }

              override fun onDone(utteranceId: String?) {
                onSpeakingStateChange(false)
              }

              @Deprecated("Deprecated in Java")
              override fun onError(utteranceId: String?) {
                onSpeakingStateChange(false)
              }
            }
          )
          ttsReady = true
        }
      }
  }

  suspend fun askGeminiForVoice(
    userVoiceText: String,
    roleName: String = "Elena",
    moodLabel: String = "শান্ত সঙ্গী",
  ): Result<String> =
    withContext(Dispatchers.IO) {
      val cleanInput = userVoiceText.trim()
      if (cleanInput.isEmpty()) {
        return@withContext Result.failure(IllegalArgumentException("ভয়েস ইনপুট খালি।"))
      }

      val apiKey = apiKeyProvider().trim()
      if (apiKey.isEmpty()) {
        return@withContext Result.failure(IllegalStateException("Gemini API Key সেট করা নেই।"))
      }

      runCatching {
        val candidateModels = listOf("gemini-3.5-flash-lite", "gemini-4-hydrogen")
        val systemPrompt =
          "তুমি $roleName, একজন বাংলা ভয়েস অ্যাসিস্ট্যান্ট। মুড: $moodLabel। " +
            "ভয়েসে শোনানোর উপযোগী সংক্ষিপ্ত, স্বাভাবিক ও পরিষ্কার বাংলায় উত্তর দাও। কোনো মার্কডাউন বা সিম্বল দিয়ো না।"

        val payload =
          JSONObject().apply {
            put(
              "systemInstruction",
              JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))),
            )
            put(
              "contents",
              JSONArray()
                .put(
                  JSONObject()
                    .put("parts", JSONArray().put(JSONObject().put("text", cleanInput)))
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
            val stream =
              if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
              return@runCatching parseGeminiResponseText(body)
            }
            lastError = "Gemini ভয়েস কল ব্যর্থ (HTTP $code): $body"
            if (code != 404) {
              error(lastError)
            }
          } finally {
            conn.disconnect()
          }
        }
        error(lastError ?: "Gemini মডেল খুঁজে পাওয়া যায়নি (HTTP 404)।")
      }
    }

  internal fun parseGeminiResponseText(body: String): String {
    val json = JSONObject(body)
    val candidates = json.optJSONArray("candidates") ?: error("Gemini ভয়েস রেসপন্স খালি।")
    if (candidates.length() == 0) error("Gemini থেকে কোনো উত্তর পাওয়া যায়নি।")
    val parts = candidates.getJSONObject(0).getJSONObject("content").getJSONArray("parts")
    return parts.getJSONObject(0).getString("text").trim()
  }

  fun speakGeminiReply(text: String, isFemaleVoice: Boolean = true) {
    if (!ttsReady || text.isBlank()) return
    tts?.setPitch(if (isFemaleVoice) 1.08f else 0.90f)
    tts?.setSpeechRate(0.96f)
    tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
  }

  fun stopVoice() {
    tts?.stop()
    onSpeakingStateChange(false)
  }

  fun release() {
    stopVoice()
    tts?.shutdown()
    tts = null
    ttsReady = false
  }
}
