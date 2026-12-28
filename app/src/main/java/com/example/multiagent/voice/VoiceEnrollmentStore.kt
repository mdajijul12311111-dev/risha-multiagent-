package com.example.multiagent.voice

import android.content.Context

data class EnrollmentStatus(
  val isEnrolled: Boolean,
  val sampleCount: Int,
  val updatedAtMs: Long,
)

class VoiceEnrollmentStore(
  context: Context? = null,
) {
  private val prefs =
    context?.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  @Volatile private var memorySampleCount: Int = 0
  @Volatile private var memoryUpdatedAtMs: Long = 0L

  fun status(): EnrollmentStatus {
    val count = prefs?.getInt(KEY_SAMPLE_COUNT, 0) ?: memorySampleCount
    val updated = prefs?.getLong(KEY_UPDATED_AT, 0L) ?: memoryUpdatedAtMs
    return EnrollmentStatus(
      isEnrolled = count > 0,
      sampleCount = count,
      updatedAtMs = updated,
    )
  }

  fun recordEnrollmentSample(timestampMs: Long = System.currentTimeMillis()): EnrollmentStatus {
    val nextCount = (prefs?.getInt(KEY_SAMPLE_COUNT, 0) ?: memorySampleCount) + 1
    if (prefs != null) {
      prefs.edit()
        .putInt(KEY_SAMPLE_COUNT, nextCount)
        .putLong(KEY_UPDATED_AT, timestampMs)
        .apply()
    } else {
      memorySampleCount = nextCount
      memoryUpdatedAtMs = timestampMs
    }
    return EnrollmentStatus(isEnrolled = true, sampleCount = nextCount, updatedAtMs = timestampMs)
  }

  fun clear() {
    if (prefs != null) {
      prefs.edit().remove(KEY_SAMPLE_COUNT).remove(KEY_UPDATED_AT).apply()
    } else {
      memorySampleCount = 0
      memoryUpdatedAtMs = 0L
    }
  }

  companion object {
    private const val PREFS_NAME = "voice_enrollment_store"
    private const val KEY_SAMPLE_COUNT = "sample_count"
    private const val KEY_UPDATED_AT = "updated_at_ms"
  }
}
