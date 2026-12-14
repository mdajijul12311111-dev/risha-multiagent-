package com.example.multiagent

import android.content.Context
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Bring-Your-Own-Key (BYOK) gate for user-supplied Gemini API keys.
 * Keys are stored locally in app-private SharedPreferences and verified against
 * the Gemini models endpoint using the x-goog-api-key request header.
 */
class ApiKeyGate(context: Context) {
  private val prefs =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun getSavedKey(): String = prefs.getString(KEY_API, "").orEmpty()

  fun hasSavedKey(): Boolean = getSavedKey().isNotBlank()

  fun saveKey(key: String) {
    prefs.edit().putString(KEY_API, key.trim()).apply()
  }

  fun clearKey() {
    prefs.edit().remove(KEY_API).apply()
  }

  suspend fun verifyKey(rawKey: String): Result<String> =
    withContext(Dispatchers.IO) {
      val cleaned = rawKey.trim()
      if (cleaned.length < 20) {
        return@withContext Result.failure(
          IllegalArgumentException("API Key-এর দৈর্ঘ্য সঠিক নয়।")
        )
      }

      var conn: HttpURLConnection? = null
      try {
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models")
        conn =
          (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("x-goog-api-key", cleaned)
            connectTimeout = 8_000
            readTimeout = 10_000
          }

        val code = conn.responseCode
        when {
          code in 200..299 -> {
            saveKey(cleaned)
            Result.success("API Key যাচাই সফল হয়েছে।")
          }
          code == 400 || code == 403 ->
            Result.failure(
              IllegalStateException("API Key অবৈধ বা অনুমোদিত নয় (HTTP $code)।")
            )
          else ->
            Result.failure(IllegalStateException("যাচাই ব্যর্থ হয়েছে (HTTP $code)।"))
        }
      } catch (e: Exception) {
        Result.failure(
          IllegalStateException("নেটওয়ার্ক বা যাচাই ত্রুটি: ${e.message ?: "অজানা"}")
        )
      } finally {
        conn?.disconnect()
      }
    }

  companion object {
    private const val PREFS_NAME = "multiagent_byok_prefs"
    private const val KEY_API = "user_gemini_api_key"
  }
}
