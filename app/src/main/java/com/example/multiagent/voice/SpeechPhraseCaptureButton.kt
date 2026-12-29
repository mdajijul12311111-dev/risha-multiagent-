package com.example.multiagent.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

/**
 * Reusable microphone phrase capture button using Android SpeechRecognizer with runtime
 * RECORD_AUDIO permission handling and graceful typed-input fallback messaging.
 */
@Composable
fun SpeechPhraseCaptureButton(
  onPhraseCaptured: (String) -> Unit,
  onStatusMessage: (String) -> Unit,
  enabled: Boolean = true,
  modifier: Modifier = Modifier,
  testTag: String = "voice_bio_mic_capture_button",
  languageTag: String = "bn-BD",
) {
  val context = LocalContext.current
  var isListening by remember { mutableStateOf(false) }

  val recognizer =
    remember(context) {
      if (SpeechRecognizer.isRecognitionAvailable(context)) {
        SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
      } else {
        null
      }
    }

  DisposableEffect(recognizer) {
    if (recognizer != null) {
      recognizer.setRecognitionListener(
        object : RecognitionListener {
          override fun onReadyForSpeech(params: Bundle?) {
            isListening = true
            onStatusMessage("শুনছি… আপনার ভয়েস ফ্রেজ বলুন (SpeechRecognizer)।")
          }

          override fun onBeginningOfSpeech() {}
          override fun onRmsChanged(rmsdB: Float) {}
          override fun onBufferReceived(buffer: ByteArray?) {}
          override fun onEndOfSpeech() {
            isListening = false
          }

          override fun onError(error: Int) {
            isListening = false
            val msg =
              when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "মাইক্রোফোন অডিও এরর — টাইপ করে চেষ্টা করুন।"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "মাইক্রোফোন পারমিশন (RECORD_AUDIO) প্রয়োজন।"
                SpeechRecognizer.ERROR_NO_MATCH -> "কথা স্পষ্ট বোঝা যায়নি — আবার বলুন বা টাইপ করুন।"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "কোনো কথা শোনা যায়নি — আবার ট্যাপ করুন।"
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                  "নেটওয়ার্ক এরর — অফলাইনে টাইপ করে ব্যবহার করুন।"
                else -> "স্পিচ ক্যাপচার ব্যর্থ হয়েছে — টাইপ করে চেষ্টা করুন।"
              }
            onStatusMessage(msg)
          }

          override fun onResults(results: Bundle?) {
            isListening = false
            val spoken =
              results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (spoken.length >= 3) {
              onPhraseCaptured(spoken)
              onStatusMessage("মাইক থেকে ক্যাপচার হয়েছে: \"$spoken\"")
            } else {
              onStatusMessage("ফ্রেজ খুব ছোট — কমপক্ষে ৩ অক্ষরের কথা বলুন বা টাইপ করুন।")
            }
          }

          override fun onPartialResults(partialResults: Bundle?) {}
          override fun onEvent(eventType: Int, params: Bundle?) {}
        }
      )
    }
    onDispose {
      runCatching { recognizer?.destroy() }
    }
  }

  val startListening: () -> Unit = {
    if (recognizer == null) {
      onStatusMessage("এই ডিভাইসে SpeechRecognizer নেই — নিচে টাইপ করে ব্যবহার করুন।")
    } else {
      val intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
          putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
          putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
          putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
          putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
          putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
      isListening = true
      recognizer.startListening(intent)
    }
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        startListening()
      } else {
        onStatusMessage("মাইক্রোফোন অনুমতি দেওয়া হয়নি — নিচে টাইপ করে ব্যবহার করুন।")
      }
    }

  val tint by
    animateColorAsState(
      targetValue = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
      animationSpec = tween(220),
      label = "mic_capture_tint",
    )

  OutlinedButton(
    onClick = {
      if (isListening) {
        recognizer?.stopListening()
        isListening = false
      } else {
        val hasPerm =
          ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
          startListening()
        } else {
          permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
      }
    },
    enabled = enabled,
    modifier = modifier.heightIn(min = 48.dp).testTag(testTag),
  ) {
    Icon(
      imageVector = if (isListening) Icons.Outlined.Stop else Icons.Outlined.Mic,
      contentDescription = if (isListening) "মাইক থামান" else "মাইক দিয়ে ফ্রেজ বলুন",
      tint = tint,
      modifier = Modifier.size(18.dp),
    )
    Spacer(Modifier.width(6.dp))
    Text(text = if (isListening) "শুনছি…" else "মাইকে বলুন")
  }
}
