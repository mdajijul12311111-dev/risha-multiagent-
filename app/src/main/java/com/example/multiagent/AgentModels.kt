package com.example.multiagent

import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

const val AGENT_NAME = "Risha"

enum class SafeAction(
  val commandKeyword: String,
  val displayName: String,
) {
  BACK("back", "Back"),
  HOME("home", "Home"),
  NOTIFICATIONS("notifications", "Notifications"),
  STOP("stop", "Stop"),
}

enum class AgentPersona(
  val displayName: String,
  val pitch: Float,
  val speechRate: Float,
  val prefix: String,
  val tagline: String,
  val sampleLine: String,
) {
  VILLAIN(
    displayName = "ভিলেন",
    pitch = 0.78f,
    speechRate = 0.92f,
    prefix = "হাহ! আমি $AGENT_NAME বলছি—",
    tagline = "Commanding & theatrical",
    sampleLine = "All systems obey my command. Proceeding with precision.",
  ),
  CUTE_ROMANTIC(
    displayName = "কিউট রোমান্টিক",
    pitch = 1.25f,
    speechRate = 1.0f,
    prefix = "ওহ, আমি $AGENT_NAME! ",
    tagline = "Warm & affectionate",
    sampleLine = "Right beside you, darling. Taking care of that right away.",
  ),
  CALM_STRATEGIST(
    displayName = "শান্ত স্ট্র্যাটেজিস্ট",
    pitch = 0.95f,
    speechRate = 0.95f,
    prefix = "আমি $AGENT_NAME। ",
    tagline = "Measured & analytical",
    sampleLine = "Telemetry verified. Executing the safest route forward.",
  ),
  ENERGETIC_SCOUT(
    displayName = "এনার্জেটিক স্কাউট",
    pitch = 1.15f,
    speechRate = 1.18f,
    prefix = "চলো! আমি $AGENT_NAME! ",
    tagline = "Brisk & enthusiastic",
    sampleLine = "Locked on and moving fast! Ready for the next objective.",
  ),
}

enum class VoiceGender(val displayName: String) {
  BOY("বয়েজ কণ্ঠ"),
  GIRL("গার্লস কণ্ঠ"),
}

enum class AuditSeverity {
  INFO,
  SUCCESS,
  BLOCKED,
  CRITICAL,
}

data class AuditLogEntry(
  val id: Long,
  val timestampMs: Long,
  val source: String,
  val message: String,
  val severity: AuditSeverity,
)

object AuditLogger {
  private const val MAX_ENTRIES = 150
  private val idGenerator = AtomicLong(1L)
  private val _entries = MutableStateFlow<List<AuditLogEntry>>(emptyList())
  val entries: StateFlow<List<AuditLogEntry>> = _entries.asStateFlow()

  fun log(
    source: String,
    message: String,
    severity: AuditSeverity = AuditSeverity.INFO,
  ) {
    val entry =
      AuditLogEntry(
        id = idGenerator.getAndIncrement(),
        timestampMs = System.currentTimeMillis(),
        source = source,
        message = message,
        severity = severity,
      )
    _entries.update { current -> (listOf(entry) + current).take(MAX_ENTRIES) }
  }

  fun clear() {
    _entries.value = emptyList()
  }
}
