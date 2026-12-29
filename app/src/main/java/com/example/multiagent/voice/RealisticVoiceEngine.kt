package com.example.multiagent.voice

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class VoicePersona(
  val labelBn: String,
  val fallbackPitch: Float,
  val fallbackRate: Float,
  val cloudVoiceId: String,
) {
  ETHAN("ইথান (শান্ত)", 0.92f, 0.98f, "ethan-neural"),
  ELENA("এলেনা (বন্ধুভাবাপন্ন)", 1.08f, 1.02f, "elena-neural"),
}

internal object RealisticVoiceProtocol {
  const val MAX_AUDIO_BYTES = 5 * 1024 * 1024 // 5 MB safety cap

  fun isValidHttpsEndpoint(endpoint: String): Boolean {
    val trimmed = endpoint.trim()
    if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
    return runCatching {
      val uri = URI(trimmed)
      val host = uri.host.orEmpty()
      val validHost =
        host.isNotBlank() &&
          (host.equals("localhost", ignoreCase = true) || host.contains('.')) &&
          !host.startsWith('.') &&
          !host.endsWith('.')
      val validPort = uri.port == -1 || uri.port in 1..65_535
      uri.scheme.equals("https", ignoreCase = true) &&
        uri.userInfo == null &&
        validHost &&
        validPort
    }.getOrDefault(false)
  }

  fun escapeJsonString(value: String): String {
    val sb = StringBuilder(value.length + 2)
    sb.append('"')
    for (ch in value) {
      when (ch) {
        '\\' -> sb.append("\\\\")
        '"' -> sb.append("\\\"")
        '\b' -> sb.append("\\b")
        '\u000C' -> sb.append("\\f")
        '\n' -> sb.append("\\n")
        '\r' -> sb.append("\\r")
        '\t' -> sb.append("\\t")
        else -> {
          if (ch.code < 0x20) {
            sb.append(String.format(Locale.US, "\\u%04x", ch.code))
          } else {
            sb.append(ch)
          }
        }
      }
    }
    sb.append('"')
    return sb.toString()
  }

  fun buildNeuralPayload(text: String, persona: VoicePersona): String {
    return "{\"text\":${escapeJsonString(text)},\"voiceId\":${escapeJsonString(persona.cloudVoiceId)}}"
  }
}

class RealisticVoiceEngine(
  context: Context,
  private val proxyEndpointUrl: String = "",
  private val onSpeakingStateChanged: (Boolean, String) -> Unit = { _, _ -> },
) {
  private val appContext = context.applicationContext
  private val mainHandler = Handler(Looper.getMainLooper())
  private var mediaPlayer: MediaPlayer? = null
  private var activeTempFile: File? = null
  private var localTts: TextToSpeech? = null

  @Volatile private var isLocalReady = false

  init {
    localTts =
      TextToSpeech(appContext) { status ->
        isLocalReady = status == TextToSpeech.SUCCESS
        if (isLocalReady) {
          localTts?.language = Locale.forLanguageTag("bn-BD")
          localTts?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
              override fun onStart(utteranceId: String?) = Unit

              override fun onDone(utteranceId: String?) {
                notifySpeakingState(false, "")
              }

              @Deprecated("Deprecated in Java")
              override fun onError(utteranceId: String?) {
                notifySpeakingState(false, "")
              }

              override fun onError(utteranceId: String?, errorCode: Int) {
                notifySpeakingState(false, "")
              }
            }
          )
        }
      }
  }

  suspend fun speak(text: String, persona: VoicePersona) {
    val cleanText = text.trim()
    if (cleanText.isEmpty()) return

    withContext(Dispatchers.Main) {
      stopInternal(notifyIdle = false)
      onSpeakingStateChanged(true, cleanText)
    }

    val playedFromCloud = tryPlayNeuralAudio(cleanText, persona)
    if (!playedFromCloud) {
      withContext(Dispatchers.Main) {
        playLocalFallback(cleanText, persona)
      }
    }
  }

  private suspend fun tryPlayNeuralAudio(text: String, persona: VoicePersona): Boolean =
    withContext(Dispatchers.IO) {
      if (!RealisticVoiceProtocol.isValidHttpsEndpoint(proxyEndpointUrl)) {
        return@withContext false
      }
      var conn: HttpURLConnection? = null
      var tempFile: File? = null
      try {
        conn =
          (URL(proxyEndpointUrl.trim()).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
          }
        val payload = RealisticVoiceProtocol.buildNeuralPayload(text, persona)
        conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }

        if (conn.responseCode !in 200..299) return@withContext false

        val createdFile = File.createTempFile("elena_voice_", ".mp3", appContext.cacheDir)
        tempFile = createdFile
        var totalBytes = 0L
        conn.inputStream.use { input ->
          FileOutputStream(createdFile).use { output ->
            val buffer = ByteArray(8 * 1024)
            while (true) {
              val read = input.read(buffer)
              if (read == -1) break
              totalBytes += read
              if (totalBytes > RealisticVoiceProtocol.MAX_AUDIO_BYTES) {
                throw IllegalStateException("Audio response exceeded safety size limit")
              }
              output.write(buffer, 0, read)
            }
          }
        }
        if (totalBytes == 0L) {
          createdFile.delete()
          return@withContext false
        }

        val started =
          withContext(Dispatchers.Main) {
            try {
              activeTempFile = createdFile
              mediaPlayer =
                MediaPlayer().apply {
                  setDataSource(createdFile.absolutePath)
                  setOnPreparedListener { player -> player.start() }
                  setOnCompletionListener { stop() }
                  setOnErrorListener { _, _, _ ->
                    stop()
                    true
                  }
                  prepareAsync()
                }
              true
            } catch (_: Exception) {
              cleanupTempFile(createdFile)
              activeTempFile = null
              mediaPlayer?.release()
              mediaPlayer = null
              false
            }
          }
        started
      } catch (_: Exception) {
        cleanupTempFile(tempFile)
        false
      } finally {
        conn?.disconnect()
      }
    }

  private fun playLocalFallback(text: String, persona: VoicePersona) {
    val tts = localTts
    if (!isLocalReady || tts == null) {
      onSpeakingStateChanged(false, "")
      return
    }
    tts.setPitch(persona.fallbackPitch)
    tts.setSpeechRate(persona.fallbackRate)
    val utteranceId = "utterance_${System.currentTimeMillis()}"
    val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    if (result != TextToSpeech.SUCCESS) {
      onSpeakingStateChanged(false, "")
    }
  }

  fun stop() {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      stopInternal(notifyIdle = true)
    } else {
      mainHandler.post { stopInternal(notifyIdle = true) }
    }
  }

  private fun stopInternal(notifyIdle: Boolean) {
    runCatching { mediaPlayer?.stop() }
    runCatching { mediaPlayer?.release() }
    mediaPlayer = null
    cleanupTempFile(activeTempFile)
    activeTempFile = null
    runCatching { localTts?.stop() }
    if (notifyIdle) {
      onSpeakingStateChanged(false, "")
    }
  }

  fun release() {
    stop()
    runCatching { localTts?.shutdown() }
    localTts = null
  }

  private fun cleanupTempFile(file: File?) {
    if (file != null && file.exists()) {
      runCatching { file.delete() }
    }
  }

  private fun notifySpeakingState(speaking: Boolean, text: String) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      onSpeakingStateChanged(speaking, text)
    } else {
      mainHandler.post { onSpeakingStateChanged(speaking, text) }
    }
  }
}
