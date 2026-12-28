package com.example.multiagent.security

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.multiagent.master.OwnerVoiceGuard

/**
 * Dashboard card uniting:
 * - Owner Voice Enrollment & Strict Verification Gate (uses real SpeechRecognizer)
 * - Friendly Behavior & App Control summary (Elena / Ethan)
 * - Play-safe Self-Update Status & Store Link (no dynamic code loading)
 */
@Composable
fun OwnerVoiceAndSelfUpdateCard(
  voiceGuard: OwnerVoiceGuard,
  ownerPhrase: String,
  onOwnerPhraseChange: (String) -> Unit,
) {
  val context = LocalContext.current
  var strictLock by remember { mutableStateOf(voiceGuard.strictPhraseLock) }
  var isRecordingOwner by remember { mutableStateOf(false) }
  var statusMessage by remember { mutableStateOf<String?>(null) }

  val appVersionInfo = remember(context) {
    runCatching {
        val pm = context.packageManager
        val info =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
          } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, 0)
          }
        val code =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
          else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
          }
        "v${info.versionName ?: "1.0"} (Build $code)"
      }
      .getOrDefault("v1.0")
  }

  val startVoiceEnrollment: () -> Unit = {
    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
      statusMessage = "এই ডিভাইসে SpeechRecognizer উপলব্ধ নেই; নিচে হাতে লিখে সেভ করুন।"
    } else {
      isRecordingOwner = true
      statusMessage = "মালিকের ভয়েস ফ্রেজ বলুন (যেমন: 'Elena আমি মালিক')..."
      runCatching {
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer.setRecognitionListener(
          object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
              isRecordingOwner = false
            }
            override fun onError(error: Int) {
              isRecordingOwner = false
              statusMessage = "ভয়েস রেকর্ড সম্পন্ন হয়নি (কোড $error)। আবার চেষ্টা করুন।"
              recognizer.destroy()
            }
            override fun onResults(results: Bundle?) {
              isRecordingOwner = false
              val spoken =
                results
                  ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                  ?.firstOrNull()
                  ?.trim()
                  .orEmpty()
              if (spoken.length >= 3) {
                onOwnerPhraseChange(spoken)
                voiceGuard.enrolledPhrase = spoken
                voiceGuard.currentMatchScore = 0.92f
                statusMessage = "মালিকের ভয়েস ফ্রেজ সেভ হয়েছে: \"$spoken\""
              } else {
                statusMessage = "স্পষ্ট কথা পাওয়া যায়নি; আবার চেষ্টা করুন।"
              }
              recognizer.destroy()
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
          }
        )
        val intent =
          Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
          }
        recognizer.startListening(intent)
      }.onFailure {
        isRecordingOwner = false
        statusMessage = "মাইক্রোফোন শুরু করা যায়নি।"
      }
    }
  }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) startVoiceEnrollment()
      else statusMessage = "ভয়েস এনরোল করতে মাইক্রোফোন পারমিশন দিন।"
    }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().testTag("owner_voice_verify_update_card"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Outlined.Security,
          contentDescription = "মালিকের ভয়েস ভেরিফাই ও আপডেট",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(22.dp),
        )
        Text(
          text = "মালিকের ভয়েস ভেরিফাই ও আপডেট",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Text(
        text =
          "Elena (Female) ও Ethan (Male) বন্ধুত্বপূর্ণভাবে বাংলা ও ইংরেজিতে কথা বলে এবং নিরাপদ ৪টি সেতু দিয়ে অ্যাপ কন্ট্রোল করে। নিচে মালিকের ভয়েস ফ্রেজ দিন—ভয়েস ভেরিফাই লক চালু থাকলে সেই ফ্রেজ ছাড়া কমান্ড কাজ করবে না।",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      OutlinedTextField(
        value = ownerPhrase,
        onValueChange = onOwnerPhraseChange,
        label = { Text("মালিকের ভয়েস ফ্রেজ (Passphrase)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("owner_verify_phrase_field"),
      )

      Button(
        onClick = {
          val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
              PackageManager.PERMISSION_GRANTED
          if (granted) startVoiceEnrollment()
          else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("owner_voice_enroll_button"),
      ) {
        Icon(
          imageVector = Icons.Outlined.Mic,
          contentDescription = "মালিকের ভয়েস রেকর্ড করুন",
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(if (isRecordingOwner) "শুনছে… এখন বলুন" else "মালিকের ভয়েস রেকর্ড করে এনরোল করুন")
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(
            text = "ভয়েস ভেরিফাই লক (মালিক ছাড়া বন্ধ)",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "চালু থাকলে প্রতিটি ভয়েস কমান্ডে মালিকের ফ্রেজ মিলিয়ে দেখা হবে।",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Switch(
          checked = strictLock,
          onCheckedChange = { enabled ->
            strictLock = enabled
            voiceGuard.strictPhraseLock = enabled
            statusMessage =
              if (enabled) "ভয়েস ভেরিফাই লক চালু হয়েছে।"
              else "ভয়েস ভেরিফাই লক বন্ধ করা হয়েছে।"
          },
          modifier = Modifier.testTag("owner_voice_strict_lock_switch"),
        )
      }

      statusMessage?.let {
        Text(
          text = it,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Text(
        text =
          "সততা নোট: এটি Android SpeechRecognizer দিয়ে মালিকের এনরোল করা ফ্রেজ যাচাই করে। বায়োমেট্রিক কণ্ঠস্বর ফিঙ্গারপ্রিন্ট (Speaker-ID) এর জন্য আলাদা ML/ক্লাউড ভয়েস-অথ API প্রয়োজন।",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.SystemUpdate,
              contentDescription = "অ্যাপ আপডেট",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "নিজেকে আপডেট করা (বর্তমান ভার্সন: $appVersionInfo)",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Text(
            text =
              "Play স্টোর নিরাপত্তার নিয়ম অনুযায়ী অ্যাপ নিজে ব্যাকগ্রাউন্ডে APK/কোড ডাউনলোড করে না; নিচের বাটন দিয়ে অফিশিয়াল স্টোর আপডেট চেক করুন।",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(
            onClick = {
              val pkg = context.packageName
              val openedMarket =
                runCatching {
                    context.startActivity(
                      Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                  }
                  .isSuccess
              if (!openedMarket) {
                runCatching {
                  context.startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://play.google.com/store/apps/details?id=$pkg"),
                      )
                      .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  )
                }
              }
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("check_app_update_button"),
          ) {
            Text("নতুন আপডেট চেক করুন (Play Store)")
          }
        }
      }
    }
  }
}
