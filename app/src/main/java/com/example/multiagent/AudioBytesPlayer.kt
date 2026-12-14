package com.example.multiagent

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Plays raw PCM/L16 bytes directly via [AudioTrack] and encoded WAV/MP3 audio via [MediaPlayer],
 * exposing [isPlaying] for live UI status animations and cleaning up resources on stop/cancel.
 */
class AudioBytesPlayer(private val context: Context) {

  private val appContext = context.applicationContext
  private var mediaPlayer: MediaPlayer? = null
  private var audioTrack: AudioTrack? = null
  private var activeTempFile: File? = null

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  suspend fun playAudio(
    bytes: ByteArray,
    mimeType: String,
    onDone: () -> Unit = {},
  ) =
    withContext(Dispatchers.Main) {
      stop()
      if (bytes.isEmpty()) {
        onDone()
        return@withContext
      }

      if (mimeType.contains("pcm", ignoreCase = true) || mimeType.contains("l16", ignoreCase = true)) {
        playPcm(bytes, mimeType, onDone)
      } else {
        val ext =
          if (
            mimeType.contains("mp3", ignoreCase = true) ||
              mimeType.contains("mpeg", ignoreCase = true)
          ) {
            "mp3"
          } else {
            "wav"
          }
        playEncodedFile(bytes, ext, onDone)
      }
    }

  private suspend fun playPcm(
    pcmBytes: ByteArray,
    mimeType: String,
    onDone: () -> Unit,
  ) =
    withContext(Dispatchers.IO) {
      val sampleRate =
        Regex("""rate=(\d+)""").find(mimeType)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24_000

      val minBuf =
        AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
          .coerceAtLeast(pcmBytes.size)

      val track =
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_ASSISTANT)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setSampleRate(sampleRate)
              .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
              .build()
          )
          .setBufferSizeInBytes(minBuf)
          .setTransferMode(AudioTrack.MODE_STATIC)
          .build()

      audioTrack = track
      try {
        track.write(pcmBytes, 0, pcmBytes.size)
        _isPlaying.value = true
        track.play()
        val durationMs = ((pcmBytes.size / 2.0) / sampleRate * 1000.0).toLong().coerceAtLeast(100L)
        delay(durationMs + 150L)
      } finally {
        withContext(NonCancellable + Dispatchers.Main) {
          stop()
          onDone()
        }
      }
    }

  private fun playEncodedFile(bytes: ByteArray, ext: String, onDone: () -> Unit) {
    val tempFile = File.createTempFile("agent_tts_", ".$ext", appContext.cacheDir)
    activeTempFile = tempFile
    try {
      tempFile.writeBytes(bytes)
      mediaPlayer =
        MediaPlayer().apply {
          setDataSource(tempFile.absolutePath)
          setOnCompletionListener {
            _isPlaying.value = false
            cleanupTempFile()
            runCatching { release() }
            mediaPlayer = null
            onDone()
          }
          setOnErrorListener { _, _, _ ->
            _isPlaying.value = false
            cleanupTempFile()
            runCatching { release() }
            mediaPlayer = null
            onDone()
            true
          }
          prepare()
          _isPlaying.value = true
          start()
        }
    } catch (_: Exception) {
      _isPlaying.value = false
      cleanupTempFile()
      stop()
      onDone()
    }
  }

  fun stop() {
    _isPlaying.value = false
    mediaPlayer?.runCatching {
      if (isPlaying) stop()
      release()
    }
    mediaPlayer = null

    audioTrack?.runCatching {
      if (playState == AudioTrack.PLAYSTATE_PLAYING) stop()
      release()
    }
    audioTrack = null

    cleanupTempFile()
  }

  private fun cleanupTempFile() {
    activeTempFile?.runCatching { delete() }
    activeTempFile = null
  }
}
