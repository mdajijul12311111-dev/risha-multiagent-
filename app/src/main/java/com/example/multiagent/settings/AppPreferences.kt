package com.example.multiagent.settings

import android.content.Context

class AppPreferences(context: Context) {
  private val prefs =
    runCatching {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      }
      .getOrNull()

  fun isDarkTheme(): Boolean = prefs?.getBoolean(KEY_DARK_THEME, true) ?: true

  fun setDarkTheme(dark: Boolean) {
    prefs?.edit()?.putBoolean(KEY_DARK_THEME, dark)?.apply()
  }

  fun getLanguageTag(): String = prefs?.getString(KEY_LANGUAGE_TAG, "bn-BD") ?: "bn-BD"

  fun setLanguageTag(tag: String) {
    prefs?.edit()?.putString(KEY_LANGUAGE_TAG, tag)?.apply()
  }

  fun getSavedNotes(): List<String> {
    val raw = prefs?.getString(KEY_SAVED_NOTES, "").orEmpty()
    if (raw.isBlank()) return emptyList()
    return raw.split(NOTE_DELIMITER).map { it.trim() }.filter { it.isNotEmpty() }
  }

  fun saveNotes(notes: List<String>) {
    val encoded = notes.map { it.replace(NOTE_DELIMITER, " ").trim() }.filter { it.isNotEmpty() }
    prefs?.edit()?.putString(KEY_SAVED_NOTES, encoded.joinToString(NOTE_DELIMITER))?.apply()
  }

  fun getUserName(): String = prefs?.getString(KEY_USER_NAME, "").orEmpty()

  fun setUserName(name: String) {
    prefs?.edit()?.putString(KEY_USER_NAME, name.trim())?.apply()
  }

  fun getUserBirthday(): String = prefs?.getString(KEY_USER_BIRTHDAY, "").orEmpty()

  fun setUserBirthday(birthday: String) {
    prefs?.edit()?.putString(KEY_USER_BIRTHDAY, birthday.trim())?.apply()
  }

  fun getFavoriteFood(): String = prefs?.getString(KEY_FAVORITE_FOOD, "").orEmpty()

  fun setFavoriteFood(food: String) {
    prefs?.edit()?.putString(KEY_FAVORITE_FOOD, food.trim())?.apply()
  }

  fun getMemoryNote(): String = prefs?.getString(KEY_MEMORY_NOTE, "").orEmpty()

  fun setMemoryNote(note: String) {
    prefs?.edit()?.putString(KEY_MEMORY_NOTE, note.trim())?.apply()
  }

  fun buildMemorySummary(): String {
    return buildList {
        val name = getUserName()
        val birthday = getUserBirthday()
        val food = getFavoriteFood()
        val note = getMemoryNote()
        if (name.isNotBlank()) add("ইউজার নাম: $name")
        if (birthday.isNotBlank()) add("জন্মদিন: $birthday")
        if (food.isNotBlank()) add("পছন্দের খাবার: $food")
        if (note.isNotBlank()) add("বিশেষ তথ্য: $note")
      }
      .joinToString(" | ")
  }

  fun getVoiceProfileName(): String =
    prefs?.getString(KEY_VOICE_PROFILE, "FEMALE") ?: "FEMALE"

  fun setVoiceProfileName(profileName: String) {
    prefs?.edit()?.putString(KEY_VOICE_PROFILE, profileName)?.apply()
  }

  fun getVoiceSpeed(): Float =
    (prefs?.getFloat(KEY_VOICE_SPEED, 1.0f) ?: 1.0f).coerceIn(0.9f, 1.2f)

  fun setVoiceSpeed(speed: Float) {
    prefs?.edit()?.putFloat(KEY_VOICE_SPEED, speed.coerceIn(0.9f, 1.2f))?.apply()
  }

  fun getAmbienceMode(): String =
    prefs?.getString(KEY_AMBIENCE_MODE, "OFF") ?: "OFF"

  fun setAmbienceMode(mode: String) {
    prefs?.edit()?.putString(KEY_AMBIENCE_MODE, mode)?.apply()
  }

  fun getAssistantModeName(): String =
    prefs?.getString(KEY_ASSISTANT_MODE, "COMMAND_ONLY") ?: "COMMAND_ONLY"

  fun setAssistantModeName(modeName: String) {
    prefs?.edit()?.putString(KEY_ASSISTANT_MODE, modeName)?.apply()
  }

  fun getTtsProxyUrl(): String =
    prefs?.getString(KEY_TTS_PROXY_URL, "").orEmpty().trim()

  fun setTtsProxyUrl(url: String) {
    prefs?.edit()?.putString(KEY_TTS_PROXY_URL, url.trim())?.apply()
  }

  fun getCommandTimeoutSec(): Int =
    (prefs?.getInt(KEY_TIMEOUT_COMMAND_SEC, DEFAULT_COMMAND_TIMEOUT_SEC) ?: DEFAULT_COMMAND_TIMEOUT_SEC)
      .coerceIn(3, 30)

  fun setCommandTimeoutSec(seconds: Int) {
    prefs?.edit()?.putInt(KEY_TIMEOUT_COMMAND_SEC, seconds.coerceIn(3, 30))?.apply()
  }

  fun getHangoutTimeoutSec(): Int =
    (prefs?.getInt(KEY_TIMEOUT_HANGOUT_SEC, DEFAULT_HANGOUT_TIMEOUT_SEC) ?: DEFAULT_HANGOUT_TIMEOUT_SEC)
      .coerceIn(30, 600)

  fun setHangoutTimeoutSec(seconds: Int) {
    prefs?.edit()?.putInt(KEY_TIMEOUT_HANGOUT_SEC, seconds.coerceIn(30, 600))?.apply()
  }

  fun getLiveCallTimeoutSec(): Int =
    (prefs?.getInt(KEY_TIMEOUT_LIVE_SEC, DEFAULT_LIVE_TIMEOUT_SEC) ?: DEFAULT_LIVE_TIMEOUT_SEC)
      .coerceIn(60, 1_800)

  fun setLiveCallTimeoutSec(seconds: Int) {
    prefs?.edit()?.putInt(KEY_TIMEOUT_LIVE_SEC, seconds.coerceIn(60, 1_800))?.apply()
  }

  fun getHighTrustThreshold(): Float =
    (prefs?.getFloat(KEY_HIGH_TRUST_THRESHOLD, DEFAULT_HIGH_TRUST) ?: DEFAULT_HIGH_TRUST)
      .coerceIn(0.70f, 0.98f)

  fun setHighTrustThreshold(value: Float) {
    prefs?.edit()?.putFloat(KEY_HIGH_TRUST_THRESHOLD, value.coerceIn(0.70f, 0.98f))?.apply()
  }

  fun getMediumTrustThreshold(): Float =
    (prefs?.getFloat(KEY_MEDIUM_TRUST_THRESHOLD, DEFAULT_MEDIUM_TRUST) ?: DEFAULT_MEDIUM_TRUST)
      .coerceIn(0.50f, 0.90f)

  fun setMediumTrustThreshold(value: Float) {
    prefs?.edit()?.putFloat(KEY_MEDIUM_TRUST_THRESHOLD, value.coerceIn(0.50f, 0.90f))?.apply()
  }

  fun getVoiceLockTtlMinutes(): Int {
    val raw = prefs?.getInt(KEY_VOICE_LOCK_TTL_MIN, DEFAULT_VOICE_LOCK_TTL_MIN) ?: DEFAULT_VOICE_LOCK_TTL_MIN
    return if (raw in ALLOWED_VOICE_LOCK_TTL_MINUTES) raw else DEFAULT_VOICE_LOCK_TTL_MIN
  }

  fun setVoiceLockTtlMinutes(minutes: Int) {
    val safe = if (minutes in ALLOWED_VOICE_LOCK_TTL_MINUTES) minutes else DEFAULT_VOICE_LOCK_TTL_MIN
    prefs?.edit()?.putInt(KEY_VOICE_LOCK_TTL_MIN, safe)?.apply()
  }

  companion object {
    private const val PREFS_NAME = "risha_ui_preferences"
    private const val KEY_DARK_THEME = "dark_theme"
    private const val KEY_LANGUAGE_TAG = "language_tag"
    private const val KEY_SAVED_NOTES = "saved_notes"
    private const val KEY_USER_NAME = "mem_user_name"
    private const val KEY_USER_BIRTHDAY = "mem_user_birthday"
    private const val KEY_FAVORITE_FOOD = "mem_favorite_food"
    private const val KEY_MEMORY_NOTE = "mem_note"
    private const val KEY_VOICE_PROFILE = "voice_profile"
    private const val KEY_VOICE_SPEED = "voice_speed"
    private const val KEY_AMBIENCE_MODE = "ambience_mode"
    private const val KEY_ASSISTANT_MODE = "assistant_mode"
    private const val KEY_TTS_PROXY_URL = "tts_proxy_url"
    private const val KEY_TIMEOUT_COMMAND_SEC = "timeout_command_sec"
    private const val KEY_TIMEOUT_HANGOUT_SEC = "timeout_hangout_sec"
    private const val KEY_TIMEOUT_LIVE_SEC = "timeout_live_sec"
    private const val KEY_HIGH_TRUST_THRESHOLD = "high_trust_threshold"
    private const val KEY_MEDIUM_TRUST_THRESHOLD = "medium_trust_threshold"
    private const val KEY_VOICE_LOCK_TTL_MIN = "voice_lock_ttl_min"
    const val DEFAULT_COMMAND_TIMEOUT_SEC = 6
    const val DEFAULT_HANGOUT_TIMEOUT_SEC = 180
    const val DEFAULT_LIVE_TIMEOUT_SEC = 600
    const val DEFAULT_HIGH_TRUST = 0.85f
    const val DEFAULT_MEDIUM_TRUST = 0.68f
    const val DEFAULT_VOICE_LOCK_TTL_MIN = 15
    val ALLOWED_VOICE_LOCK_TTL_MINUTES = setOf(0, 5, 15, 30)
    private const val NOTE_DELIMITER = "\u001F"
  }
}
