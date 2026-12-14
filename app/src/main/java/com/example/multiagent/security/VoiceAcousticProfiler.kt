package com.example.multiagent.security

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class VoiceAcousticSample(
  val fingerprint: String,
  val featureVector: FloatArray,
  val isTooShortOrNoisy: Boolean,
  val durationMs: Long,
  val activeRatio: Float,
)

/**
 * Extracts real acoustic speaker-contour features from either:
 * 1) Direct PCM audio captured via Android's [AudioRecord] during enrollment/verification, or
 * 2) Live RMS dB telemetry captured during [android.speech.SpeechRecognizer] commands.
 */
object VoiceAcousticProfiler {

  private const val SAMPLE_RATE_HZ = 16_000
  private const val RECORD_DURATION_MS = 1_800L
  private const val BUCKET_COUNT = 8
  private const val MIN_PCM_RMS = 0.012f
  private const val MIN_ACTIVE_SPEECH_RATIO = 0.14f
  private const val MIN_RMS_DURATION_MS = 380L

  @SuppressLint("MissingPermission")
  suspend fun captureFromMicrophone(): Result<VoiceAcousticSample> =
    withContext(Dispatchers.IO) {
      val minBufBytes =
        AudioRecord.getMinBufferSize(
          SAMPLE_RATE_HZ,
          AudioFormat.CHANNEL_IN_MONO,
          AudioFormat.ENCODING_PCM_16BIT,
        )
      if (minBufBytes <= 0) {
        return@withContext Result.failure(
          IllegalStateException("মাইক্রোফোন বাফার তৈরি করা যায়নি।")
        )
      }

      val bufferSizeBytes = maxOf(minBufBytes * 2, SAMPLE_RATE_HZ * 2 / 4)
      val recorder =
        runCatching {
            AudioRecord(
              MediaRecorder.AudioSource.VOICE_RECOGNITION,
              SAMPLE_RATE_HZ,
              AudioFormat.CHANNEL_IN_MONO,
              AudioFormat.ENCODING_PCM_16BIT,
              bufferSizeBytes,
            )
          }
          .getOrNull()

      if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
        recorder?.release()
        return@withContext Result.failure(
          IllegalStateException("মাইক্রোফোন অডিও রেকর্ডার চালু করা যায়নি।")
        )
      }

      val totalSamples = (SAMPLE_RATE_HZ * RECORD_DURATION_MS / 1000L).toInt()
      val collected = ShortArray(totalSamples)
      val chunk = ShortArray(1024)
      var offset = 0
      val startMs = System.currentTimeMillis()

      try {
        recorder.startRecording()
        while (offset < totalSamples) {
          val read = recorder.read(chunk, 0, minOf(chunk.size, totalSamples - offset))
          if (read > 0) {
            chunk.copyInto(collected, destinationOffset = offset, startIndex = 0, endIndex = read)
            offset += read
          } else {
            break
          }
        }
      } catch (se: SecurityException) {
        return@withContext Result.failure(se)
      } catch (e: Exception) {
        return@withContext Result.failure(e)
      } finally {
        runCatching { recorder.stop() }
        runCatching { recorder.release() }
      }

      val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
      if (offset < SAMPLE_RATE_HZ / 3) {
        return@withContext Result.success(
          VoiceAcousticSample(
            fingerprint = "",
            featureVector = FloatArray(BUCKET_COUNT + 2),
            isTooShortOrNoisy = true,
            durationMs = elapsedMs,
            activeRatio = 0f,
          )
        )
      }

      Result.success(analyzePcm(collected.copyOf(offset), elapsedMs))
    }

  fun analyzePcm(pcm: ShortArray, durationMs: Long): VoiceAcousticSample {
    if (pcm.isEmpty()) {
      return VoiceAcousticSample("", FloatArray(BUCKET_COUNT + 2), true, durationMs, 0f)
    }

    val frameSize = 320 // 20ms frames at 16kHz
    val frameCount = (pcm.size / frameSize).coerceAtLeast(1)
    val frameRms = FloatArray(frameCount)
    val frameZcr = FloatArray(frameCount)

    var globalSumSq = 0.0
    var activeFrames = 0

    for (f in 0 until frameCount) {
      val start = f * frameSize
      val end = minOf(pcm.size, start + frameSize)
      val len = (end - start).coerceAtLeast(1)
      var sumSq = 0.0
      var crossings = 0
      var prev = pcm[start].toInt()
      for (i in start until end) {
        val norm = pcm[i] / 32768.0
        sumSq += norm * norm
        globalSumSq += norm * norm
        val cur = pcm[i].toInt()
        if ((prev >= 0 && cur < 0) || (prev < 0 && cur >= 0)) {
          crossings++
        }
        prev = cur
      }
      val rms = sqrt(sumSq / len).toFloat()
      frameRms[f] = rms
      frameZcr[f] = crossings.toFloat() / len.toFloat()
      if (rms >= MIN_PCM_RMS) {
        activeFrames++
      }
    }

    val globalRms = sqrt(globalSumSq / pcm.size).toFloat()
    val activeRatio = activeFrames.toFloat() / frameCount.toFloat()
    val tooShortOrNoisy =
      durationMs < MIN_RMS_DURATION_MS ||
        globalRms < MIN_PCM_RMS ||
        activeRatio < MIN_ACTIVE_SPEECH_RATIO

    val vector = FloatArray(BUCKET_COUNT + 2)
    val bucketSpan = (frameCount.toFloat() / BUCKET_COUNT).coerceAtLeast(1f)
    for (b in 0 until BUCKET_COUNT) {
      val from = (b * bucketSpan).toInt().coerceIn(0, frameCount - 1)
      val to = (((b + 1) * bucketSpan).toInt()).coerceIn(from + 1, frameCount)
      var sum = 0f
      for (idx in from until to) {
        sum += frameRms[idx]
      }
      vector[b] = sum / (to - from).toFloat()
    }
    val meanRms = frameRms.average().toFloat()
    val peakRms = frameRms.maxOrNull() ?: 0f
    val dynamicSpread = if (peakRms > 1e-6f) ((peakRms - meanRms) / peakRms).coerceIn(0f, 1f) else 0f
    vector[BUCKET_COUNT] = activeRatio
    vector[BUCKET_COUNT + 1] = dynamicSpread

    val normalized = l2Normalize(vector)
    val fp = encodeFingerprint(normalized)
    return VoiceAcousticSample(
      fingerprint = fp,
      featureVector = normalized,
      isTooShortOrNoisy = tooShortOrNoisy,
      durationMs = durationMs,
      activeRatio = activeRatio,
    )
  }

  fun analyzeRmsTelemetry(
    rmsSamplesDb: List<Float>,
    durationMs: Long,
    confidenceScore: Float?,
  ): VoiceAcousticSample {
    if (rmsSamplesDb.size < 4 || durationMs < MIN_RMS_DURATION_MS) {
      return VoiceAcousticSample(
        fingerprint = "",
        featureVector = FloatArray(BUCKET_COUNT + 2),
        isTooShortOrNoisy = true,
        durationMs = durationMs,
        activeRatio = 0f,
      )
    }

    val linear = rmsSamplesDb.map { db -> ((db + 2f) / 12f).coerceIn(0.01f, 1f) }
    val activeRatio = linear.count { it > 0.18f }.toFloat() / linear.size.toFloat()
    val peak = linear.maxOrNull() ?: 0f
    val min = linear.minOrNull() ?: 0f
    val mean = linear.average().toFloat()
    val dynamicRange = peak - min
    val tooShortOrNoisy =
      activeRatio < MIN_ACTIVE_SPEECH_RATIO ||
        dynamicRange < 0.05f ||
        (confidenceScore != null && confidenceScore < 0.2f)

    val vector = FloatArray(BUCKET_COUNT + 2)
    val span = (linear.size.toFloat() / BUCKET_COUNT).coerceAtLeast(1f)
    for (b in 0 until BUCKET_COUNT) {
      val from = (b * span).toInt().coerceIn(0, linear.size - 1)
      val to = (((b + 1) * span).toInt()).coerceIn(from + 1, linear.size)
      vector[b] = linear.subList(from, to).average().toFloat()
    }
    vector[BUCKET_COUNT] = activeRatio
    vector[BUCKET_COUNT + 1] = if (peak > 1e-6f) ((peak - mean) / peak).coerceIn(0f, 1f) else 0f

    val normalized = l2Normalize(vector)
    return VoiceAcousticSample(
      fingerprint = encodeFingerprint(normalized),
      featureVector = normalized,
      isTooShortOrNoisy = tooShortOrNoisy,
      durationMs = durationMs,
      activeRatio = activeRatio,
    )
  }

  fun computeSimilarity(enrolledVectors: List<FloatArray>, candidate: FloatArray): Float {
    if (enrolledVectors.isEmpty() || candidate.isEmpty()) return 0f
    val candidateNorm = l2Normalize(candidate)
    var bestSimilarity = 0f
    for (ref in enrolledVectors) {
      val refNorm = l2Normalize(ref)
      val dim = minOf(refNorm.size, candidateNorm.size)
      var dot = 0f
      for (i in 0 until dim) {
        dot += refNorm[i] * candidateNorm[i]
      }
      val bounded = abs(dot).coerceIn(0f, 1f)
      if (bounded > bestSimilarity) {
        bestSimilarity = bounded
      }
    }
    return bestSimilarity
  }

  private fun l2Normalize(vec: FloatArray): FloatArray {
    var sumSq = 0f
    for (v in vec) sumSq += v * v
    val mag = sqrt(sumSq)
    if (mag <= 1e-6f) return vec.copyOf()
    return FloatArray(vec.size) { i -> vec[i] / mag }
  }

  private fun encodeFingerprint(vec: FloatArray): String =
    vec.joinToString(prefix = "v1:", separator = ",") { String.format(Locale.US, "%.3f", it) }
}
