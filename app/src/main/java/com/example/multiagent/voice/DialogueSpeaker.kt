package com.example.multiagent.voice

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class DialogueSpeaker(
  private val scope: CoroutineScope,
  private val engine: RealisticVoiceEngine,
) {
  @Volatile private var activeJob: Job? = null
  private val transcript = mutableListOf<String>()

  @Synchronized
  fun getTranscript(): List<String> = transcript.toList()

  fun sayAll(lines: List<String>, persona: VoicePersona) {
    val cleanedLines = sanitizeLines(lines)
    val merged = cleanedLines.joinToString(" ")
    synchronized(this) {
      transcript.clear()
      transcript.addAll(cleanedLines)
    }
    activeJob?.cancel()
    if (merged.isEmpty()) return
    activeJob = scope.launch { engine.speak(merged, persona) }
  }

  fun kill() {
    activeJob?.cancel()
    activeJob = null
    engine.stop()
  }

  companion object {
    fun sanitizeLines(lines: List<String>): List<String> =
      lines.map { it.trim() }.filter { it.isNotEmpty() }

    fun mergeLines(lines: List<String>): String =
      sanitizeLines(lines).joinToString(" ")
  }
}
