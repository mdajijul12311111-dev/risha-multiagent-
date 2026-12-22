package com.example.multiagent.voice

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

enum class AmbienceMode(val storageKey: String, val labelBn: String, val descBn: String) {
  OFF("OFF", "বন্ধ", "কোনো ব্যাকগ্রাউন্ড সাউন্ড নেই"),
  OFFICE("OFFICE", "অফিস", "হালকা কাস্টমার সার্ভিস অফিস অ্যাম্বিয়েন্স"),
  SCIFI("SCIFI", "সাই-ফাই", "মৃদু হোলোগ্রাফিক সাই-ফাই হাম ইফেক্ট");

  companion object {
    fun fromKey(key: String?): AmbienceMode {
      return entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: OFF
    }
  }
}

/**
 * Lightweight zero-permission procedural ambient audio player using Android AudioTrack.
 * Generates subtle low-volume looping room/sci-fi soundscapes without external assets or network.
 */
class VoiceAmbiencePlayer {
  private val isPlaying = AtomicBoolean(false)
  private var workerThread: Thread? = null
  @Volatile private var activeTrack: AudioTrack? = null
  @Volatile private var currentMode: AmbienceMode = AmbienceMode.OFF

  fun applyMode(mode: AmbienceMode) {
    if (mode == currentMode && (mode == AmbienceMode.OFF || isPlaying.get())) return
    stop()
    currentMode = mode
    if (mode == AmbienceMode.OFF) return

    isPlaying.set(true)
    val thread =
      Thread {
        runCatching {
          val sampleRate = 22050
          val minBuffer =
            AudioTrack.getMinBufferSize(
              sampleRate,
              AudioFormat.CHANNEL_OUT_MONO,
              AudioFormat.ENCODING_PCM_16BIT,
            )
          val bufferSize = maxOf(minBuffer, sampleRate / 2)
          val track =
            AudioTrack.Builder()
              .setAudioAttributes(
                AudioAttributes.Builder()
                  .setUsage(AudioAttributes.USAGE_ASSISTANT)
                  .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                  .build()
              )
              .setAudioFormat(
                AudioFormat.Builder()
                  .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                  .setSampleRate(sampleRate)
                  .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                  .build()
              )
              .setBufferSizeInBytes(bufferSize)
              .setTransferMode(AudioTrack.MODE_STREAM)
              .build()

          activeTrack = track
          track.play()

          val chunk = ShortArray(2048)
          var phase = 0.0
          var lpState = 0.0
          val rng = Random(42)

          while (isPlaying.get() && !Thread.currentThread().isInterrupted) {
            when (mode) {
              AmbienceMode.OFFICE -> {
                for (i in chunk.indices) {
                  // Soft warm low-pass filtered room air noise
                  val white = rng.nextDouble(-1.0, 1.0)
                  lpState += (white - lpState) * 0.04
                  val gentleHum = sin(2.0 * PI * 60.0 * phase) * 0.04
                  val sample = (lpState * 0.14 + gentleHum) * Short.MAX_VALUE
                  chunk[i] = sample.toInt().coerceIn(-32767, 32767).toShort()
                  phase += 1.0 / sampleRate
                }
              }
              AmbienceMode.SCIFI -> {
                for (i in chunk.indices) {
                  // Gentle pulsing holographic drone (110Hz + 165Hz fifth)
                  val lfo = 0.65 + 0.35 * sin(2.0 * PI * 0.18 * phase)
                  val drone =
                    sin(2.0 * PI * 110.0 * phase) * 0.032 +
                      sin(2.0 * PI * 165.0 * phase) * 0.018 +
                      sin(2.0 * PI * 220.0 * phase) * 0.008
                  val sample = drone * lfo * Short.MAX_VALUE
                  chunk[i] = sample.toInt().coerceIn(-32767, 32767).toShort()
                  phase += 1.0 / sampleRate
                }
              }
              AmbienceMode.OFF -> break
            }
            if (isPlaying.get()) {
              track.write(chunk, 0, chunk.size)
            }
          }
        }
        releaseTrackSafely()
      }
    thread.name = "risa-ambience-player"
    thread.isDaemon = true
    workerThread = thread
    thread.start()
  }

  fun stop() {
    isPlaying.set(false)
    currentMode = AmbienceMode.OFF
    workerThread?.interrupt()
    workerThread = null
    releaseTrackSafely()
  }

  private fun releaseTrackSafely() {
    val track = activeTrack ?: return
    activeTrack = null
    runCatching {
      track.pause()
      track.flush()
      track.stop()
      track.release()
    }
  }
}
