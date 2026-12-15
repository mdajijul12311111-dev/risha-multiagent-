package com.example.multiagent.step3

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.multiagent.ActionGuard
import com.example.multiagent.MainActivity
import com.example.multiagent.outside.OutsideControlBus
import com.example.multiagent.service.ContinuousVoiceForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OutsideState(
  val running: Boolean = false,
  val listening: Boolean = false,
  val stoppedByKill: Boolean = false,
)

object OutsideSignalBus {
  private val _state = MutableStateFlow(OutsideState())
  val state: StateFlow<OutsideState> = _state.asStateFlow()

  var onTriggerListen: (() -> Unit)? = null
  var onTriggerKill: (() -> Unit)? = null

  fun setRunning(isRunning: Boolean) {
    _state.value = _state.value.copy(running = isRunning)
  }

  fun setListening(isListening: Boolean) {
    if (_state.value.stoppedByKill && isListening) return
    _state.value = _state.value.copy(listening = isListening)
    if (isListening) onTriggerListen?.invoke()
  }

  fun triggerKill() {
    _state.value = _state.value.copy(listening = false, stoppedByKill = true)
    onTriggerKill?.invoke()
  }

  fun clearKill() {
    _state.value = _state.value.copy(stoppedByKill = false)
  }

  internal fun resetForTesting() {
    onTriggerListen = null
    onTriggerKill = null
    _state.value = OutsideState()
  }
}

class OutsideVoiceService : Service() {

  companion object {
    const val CHANNEL_ID = "step3_outside_channel"
    const val NOTIF_ID = 4001
    const val ACTION_START = "com.example.multiagent.step3.START"
    const val ACTION_STOP = "com.example.multiagent.step3.STOP"
    const val ACTION_LISTEN = "com.example.multiagent.step3.LISTEN"
    const val ACTION_KILL = "com.example.multiagent.step3.KILL"

    fun startService(context: Context) {
      val appCtx = context.applicationContext
      if (
        ContextCompat.checkSelfPermission(appCtx, Manifest.permission.RECORD_AUDIO) !=
          PackageManager.PERMISSION_GRANTED
      ) {
        return
      }
      OutsideSignalBus.clearKill()
      val intent = Intent(appCtx, OutsideVoiceService::class.java).apply { action = ACTION_START }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        appCtx.startForegroundService(intent)
      } else {
        appCtx.startService(intent)
      }
    }

    fun stopService(context: Context) {
      val appCtx = context.applicationContext
      OutsideSignalBus.triggerKill()
      OutsideSignalBus.setRunning(false)
      val intent = Intent(appCtx, OutsideVoiceService::class.java).apply { action = ACTION_STOP }
      appCtx.stopService(intent)
    }
  }

  private val handler = Handler(Looper.getMainLooper())
  private var overlay: FloatingButtonOverlay? = null

  override fun onCreate() {
    super.onCreate()
    createChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_LISTEN -> {
        OutsideSignalBus.clearKill()
        OutsideControlBus.clearKillSwitch()
        ActionGuard.shared.resetKillSwitch()
        OutsideSignalBus.setListening(true)
        ContinuousVoiceForegroundService.startService(this)
        pushNotif("শুনছে... থামাতে Stop চাপুন")
        overlay?.refresh()
        return START_STICKY
      }
      ACTION_KILL -> {
        OutsideSignalBus.triggerKill()
        OutsideControlBus.triggerKillSwitch()
        ActionGuard.shared.engageKillSwitch("Step3 outside kill")
        ContinuousVoiceForegroundService.stopService(this)
        pushNotif("Kill Switch চালু — সব কাজ বন্ধ")
        overlay?.refresh()
        return START_STICKY
      }
      ACTION_STOP -> {
        OutsideSignalBus.triggerKill()
        OutsideControlBus.triggerKillSwitch()
        ActionGuard.shared.engageKillSwitch("Step3 outside stopped")
        ContinuousVoiceForegroundService.stopService(this)
        OutsideSignalBus.setRunning(false)
        removeOverlay()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
      }
      else -> {
        if (
          ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
          OutsideSignalBus.setRunning(false)
          stopSelf()
          return START_NOT_STICKY
        }

        val fgType =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
          } else {
            0
          }

        OutsideSignalBus.setRunning(true)
        ServiceCompat.startForeground(
          this,
          NOTIF_ID,
          buildNotif("Outside Control চালু আছে"),
          fgType,
        )
        handler.post {
          if (overlay == null) {
            overlay =
              FloatingButtonOverlay(
                  context = this,
                  onListen = {
                    OutsideSignalBus.clearKill()
                    OutsideControlBus.clearKillSwitch()
                    ActionGuard.shared.resetKillSwitch()
                    OutsideSignalBus.setListening(true)
                    ContinuousVoiceForegroundService.startService(this)
                    pushNotif("শুনছে... থামাতে Stop চাপুন")
                    overlay?.refresh()
                  },
                  onKill = {
                    OutsideSignalBus.triggerKill()
                    OutsideControlBus.triggerKillSwitch()
                    ActionGuard.shared.engageKillSwitch("Step3 floating overlay kill")
                    ContinuousVoiceForegroundService.stopService(this)
                    pushNotif("Kill Switch চালু — সব কাজ বন্ধ")
                    overlay?.refresh()
                  },
                )
                .also { it.showIfPermitted() }
          } else {
            overlay?.refresh()
          }
        }
        return START_STICKY
      }
    }
  }

  private fun pushNotif(text: String) {
    getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, buildNotif(text))
  }

  private fun buildNotif(text: String): Notification {
    val openPi =
      PendingIntent.getActivity(
        this,
        101,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val listenPi =
      PendingIntent.getService(
        this,
        102,
        Intent(this, OutsideVoiceService::class.java).apply { action = ACTION_LISTEN },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val killPi =
      PendingIntent.getService(
        this,
        103,
        Intent(this, OutsideVoiceService::class.java).apply { action = ACTION_KILL },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setContentTitle("Risha & Rihad")
      .setContentText(text)
      .setSmallIcon(android.R.drawable.ic_btn_speak_now)
      .setContentIntent(openPi)
      .setOngoing(true)
      .addAction(android.R.drawable.ic_btn_speak_now, "Listen", listenPi)
      .addAction(android.R.drawable.ic_delete, "Stop / Kill", killPi)
      .build()
  }

  private fun createChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val ch =
        NotificationChannel(
          CHANNEL_ID,
          "Risha Outside Control",
          NotificationManager.IMPORTANCE_LOW,
        )
      getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
    }
  }

  private fun removeOverlay() {
    handler.post {
      overlay?.hide()
      overlay = null
    }
  }

  override fun onDestroy() {
    OutsideSignalBus.setRunning(false)
    removeOverlay()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null
}

class FloatingButtonOverlay(
  private val context: Context,
  private val onListen: () -> Unit,
  private val onKill: () -> Unit,
) {
  private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
  private var root: View? = null
  private var listenBtn: Button? = null
  private var killBtn: Button? = null

  @SuppressLint("ClickableViewAccessibility")
  fun showIfPermitted() {
    if (root != null) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) return

    val type =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
      }

    val lp =
      WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          type,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.END
          x = 20
          y = 240
        }

    val minTouchPx = (48 * context.resources.displayMetrics.density).toInt().coerceAtLeast(104)

    val layout =
      LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(8, 8, 8, 8)
        setBackgroundColor(0xCC131024.toInt())
      }

    val mic =
      Button(context).apply {
        text = "Listen"
        contentDescription = "ভয়েস লিসেনিং শুরু করুন"
        minHeight = minTouchPx
        setBackgroundColor(0xFF16A34A.toInt())
        setTextColor(0xFFFFFFFF.toInt())
        setOnClickListener { onListen() }
      }

    val kill =
      Button(context).apply {
        text = "KILL"
        contentDescription = "জরুরি Kill Switch, সব কাজ বন্ধ করুন"
        minHeight = minTouchPx
        setBackgroundColor(0xFFDC2626.toInt())
        setTextColor(0xFFFFFFFF.toInt())
        setOnClickListener { onKill() }
      }

    var startX = 0
    var startY = 0
    var downX = 0f
    var downY = 0f

    layout.setOnTouchListener { v, event ->
      when (event.action) {
        MotionEvent.ACTION_DOWN -> {
          startX = lp.x
          startY = lp.y
          downX = event.rawX
          downY = event.rawY
          true
        }
        MotionEvent.ACTION_MOVE -> {
          lp.x = startX - (event.rawX - downX).toInt()
          lp.y = startY + (event.rawY - downY).toInt()
          runCatching { wm.updateViewLayout(layout, lp) }
          true
        }
        MotionEvent.ACTION_UP -> {
          v.performClick()
          true
        }
        else -> false
      }
    }

    layout.addView(mic)
    layout.addView(kill)

    runCatching {
      wm.addView(layout, lp)
      root = layout
      listenBtn = mic
      killBtn = kill
      refresh()
    }
  }

  fun refresh() {
    val st = OutsideSignalBus.state.value
    listenBtn?.text = if (st.listening) "Listening..." else "Listen"
    killBtn?.alpha = if (st.stoppedByKill) 0.75f else 1.0f
  }

  fun hide() {
    val view = root ?: return
    runCatching { wm.removeView(view) }
    root = null
    listenBtn = null
    killBtn = null
  }
}

@Composable
fun RiskyActionConfirmDialog(
  summaryText: String,
  isBusy: Boolean,
  onConfirm: () -> Unit,
  onCancel: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = { if (!isBusy) onCancel() },
    icon = {
      Icon(
        imageVector = Icons.Filled.Security,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = { Text("নিশ্চিতকরণ প্রয়োজন", fontWeight = FontWeight.Bold) },
    text = { Text(summaryText) },
    confirmButton = {
      Button(
        onClick = onConfirm,
        enabled = !isBusy,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.tertiary,
            contentColor = MaterialTheme.colorScheme.onTertiary,
          ),
        modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_action_approve"),
      ) {
        Text(if (isBusy) "Executing..." else "Confirm")
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onCancel,
        enabled = !isBusy,
        modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_action_cancel"),
      ) {
        Text("Cancel")
      }
    },
  )
}
