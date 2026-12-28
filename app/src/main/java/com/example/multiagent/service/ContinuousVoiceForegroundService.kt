package com.example.multiagent.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.multiagent.ActionGuard
import com.example.multiagent.AgentAccessibilityService
import com.example.multiagent.MainActivity
import com.example.multiagent.control.CommandExecutionResult
import com.example.multiagent.control.LoopAndKillGuard
import com.example.multiagent.control.VoiceCommandController
import com.example.multiagent.master.MasterAdultContentGuard
import com.example.multiagent.outside.OutsideControlBus
import java.util.Locale
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

class ContinuousVoiceForegroundService : Service() {

  companion object {
    const val CHANNEL_ID = "risha_continuous_voice_channel"
    const val NOTIFICATION_ID = 1042
    const val ACTION_START = "com.example.multiagent.action.START_CONTINUOUS_VOICE"
    const val ACTION_STOP = "com.example.multiagent.action.STOP_CONTINUOUS_VOICE"

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _recognizedCommands = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val recognizedCommands: SharedFlow<String> = _recognizedCommands.asSharedFlow()

    internal fun extractTypingPayload(command: String): String? {
      val lower = command.lowercase(Locale.ROOT)
      val delimiter =
        listOf("টাইপ করো", "টাইপ", "লিখো", "type").firstOrNull { lower.contains(it) }
          ?: return null
      val idx = command.indexOf(delimiter, ignoreCase = true)
      return if (idx >= 0) {
        command.substring(idx + delimiter.length).trim().ifBlank { command.trim() }
      } else {
        command.trim()
      }
    }

    internal fun extractClickTarget(command: String): String? {
      val lower = command.lowercase(Locale.ROOT)
      if (!lower.contains("ক্লিক") && !lower.contains("চাপো") && !lower.contains("click")) {
        return null
      }
      val clickIdx = command.indexOf("click", ignoreCase = true)
      val base = if (clickIdx >= 0) command.substring(0, clickIdx) else command
      return base
        .substringBefore("ক্লিক")
        .substringBefore("চাপো")
        .trim()
        .takeIf { it.isNotEmpty() }
    }

    fun startService(context: Context) {
      val appContext = context.applicationContext
      if (
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) !=
          PackageManager.PERMISSION_GRANTED
      ) {
        return
      }
      val intent =
        Intent(appContext, ContinuousVoiceForegroundService::class.java).apply {
          action = ACTION_START
        }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        appContext.startForegroundService(intent)
      } else {
        appContext.startService(intent)
      }
    }

    fun stopService(context: Context) {
      val appContext = context.applicationContext
      val intent = Intent(appContext, ContinuousVoiceForegroundService::class.java)
      appContext.stopService(intent)
      _isRunning.value = false
    }
  }

  private val handler = Handler(Looper.getMainLooper())
  private var recognizer: SpeechRecognizer? = null
  private var isListeningLoopActive = false
  private val loopAndKillGuard = LoopAndKillGuard()
  private val voiceCommandController by lazy {
    VoiceCommandController(
      context = this,
      guard = loopAndKillGuard,
      accessibilityServiceProvider = { AgentAccessibilityService.getInstance() },
    )
  }

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    if (intent?.action == ACTION_STOP) {
      stopVoiceLoop()
      ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
      stopSelf()
      return START_NOT_STICKY
    }

    if (
      ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
        PackageManager.PERMISSION_GRANTED
    ) {
      stopSelf()
      return START_NOT_STICKY
    }

    val fgType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
      } else {
        0
      }

    ServiceCompat.startForeground(
      this,
      NOTIFICATION_ID,
      buildNotification("Elena/Ethan ভয়েস সার্ভিস সক্রিয়"),
      fgType,
    )
    _isRunning.value = true
    loopAndKillGuard.resetKillSwitch()
    ActionGuard.shared.resetKillSwitch()
    startVoiceLoop()
    return START_STICKY
  }

  private fun startVoiceLoop() {
    isListeningLoopActive = true
    handler.removeCallbacksAndMessages(null)
    launchRecognizerOnce()
  }

  private fun launchRecognizerOnce() {
    if (!isListeningLoopActive) return
    if (!SpeechRecognizer.isRecognitionAvailable(this)) return

    destroyRecognizer()
    val sr =
      SpeechRecognizer.createSpeechRecognizer(this).apply {
        setRecognitionListener(
          object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
              if (isListeningLoopActive) {
                handler.postDelayed({ launchRecognizerOnce() }, 1200L)
              }
            }

            override fun onResults(results: Bundle?) {
              val spoken =
                results
                  ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                  ?.firstOrNull()
                  ?.trim()
                  .orEmpty()

              if (spoken.isNotBlank()) {
                routeOutsideCommand(spoken)
              }
              if (isListeningLoopActive) {
                handler.postDelayed({ launchRecognizerOnce() }, 900L)
              }
            }

            override fun onPartialResults(partialResults: Bundle?) = Unit

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
          }
        )
      }

    val intent =
      Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
      }
    recognizer = sr
    sr.startListening(intent)
  }

  private fun routeOutsideCommand(command: String) {
    if (MasterAdultContentGuard.isBlocked(command)) return
    _recognizedCommands.tryEmit(command)

    val result = voiceCommandController.parseAndRoute(command)
    if (result is CommandExecutionResult.StoppedOrBlocked && loopAndKillGuard.isStopped) {
      ActionGuard.shared.engageKillSwitch("Voice kill command in background service")
      OutsideControlBus.triggerKillSwitch()
      stopVoiceLoop()
      ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
      stopSelf()
    }
  }

  private fun stopVoiceLoop() {
    isListeningLoopActive = false
    _isRunning.value = false
    handler.removeCallbacksAndMessages(null)
    destroyRecognizer()
  }

  private fun destroyRecognizer() {
    runCatching { recognizer?.stopListening() }
    runCatching { recognizer?.destroy() }
    recognizer = null
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java)
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          "Risha Continuous Voice",
          NotificationManager.IMPORTANCE_LOW,
        )
      manager?.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(content: String): Notification {
    val openIntent = Intent(this, MainActivity::class.java)
    val pendingIntent =
      PendingIntent.getActivity(this, 0, openIntent, PendingIntent.FLAG_IMMUTABLE)

    val stopIntent =
      Intent(this, ContinuousVoiceForegroundService::class.java).apply { action = ACTION_STOP }
    val stopPendingIntent =
      PendingIntent.getService(
        this,
        1,
        stopIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setContentTitle("Risha & Rihad Hands-Free")
      .setContentText(content)
      .setSmallIcon(android.R.drawable.ic_btn_speak_now)
      .setContentIntent(pendingIntent)
      .setOngoing(true)
      .addAction(android.R.drawable.ic_media_pause, "বন্ধ করুন", stopPendingIntent)
      .build()
  }

  override fun onDestroy() {
    stopVoiceLoop()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null
}
