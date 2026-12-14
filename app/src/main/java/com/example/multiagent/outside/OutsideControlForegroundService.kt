package com.example.multiagent.outside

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
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.multiagent.ActionGuard
import com.example.multiagent.MainActivity
import com.example.multiagent.service.ContinuousVoiceForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class OutsideControlState(
  val isServiceRunning: Boolean = false,
  val isListening: Boolean = false,
  val isKillSwitchTripped: Boolean = false,
  val statusText: String = "Idle",
)

object OutsideControlBus {
  private val _state = MutableStateFlow(OutsideControlState())
  val state: StateFlow<OutsideControlState> = _state.asStateFlow()

  var onListenRequested: (() -> Unit)? = null
  var onKillSwitchTriggered: (() -> Unit)? = null

  fun setServiceRunning(running: Boolean) {
    _state.value =
      _state.value.copy(
        isServiceRunning = running,
        statusText = if (running) "Outside Control Active" else "Stopped",
      )
  }

  fun setListening(listening: Boolean) {
    if (_state.value.isKillSwitchTripped && listening) return
    _state.value =
      _state.value.copy(
        isListening = listening,
        statusText = if (listening) "Listening..." else "Idle",
      )
    if (listening) onListenRequested?.invoke()
  }

  fun triggerKillSwitch() {
    _state.value =
      _state.value.copy(
        isListening = false,
        isKillSwitchTripped = true,
        statusText = "KILLED / Stopped",
      )
    onKillSwitchTriggered?.invoke()
  }

  fun clearKillSwitch() {
    _state.value =
      _state.value.copy(
        isKillSwitchTripped = false,
        statusText = "Ready",
      )
  }

  internal fun resetForTesting() {
    onListenRequested = null
    onKillSwitchTriggered = null
    _state.value = OutsideControlState()
  }
}

class OutsideControlForegroundService : Service() {

  companion object {
    const val CHANNEL_ID = "outside_control_channel"
    const val NOTIFICATION_ID = 2026

    const val ACTION_START_SERVICE = "com.example.multiagent.outside.START_SERVICE"
    const val ACTION_STOP_SERVICE = "com.example.multiagent.outside.STOP_SERVICE"
    const val ACTION_NOTIF_LISTEN = "com.example.multiagent.outside.NOTIF_LISTEN"
    const val ACTION_NOTIF_KILL = "com.example.multiagent.outside.NOTIF_KILL"

    fun startOutsideControl(context: Context) {
      val appContext = context.applicationContext
      if (
        ContextCompat.checkSelfPermission(appContext, Manifest.permission.RECORD_AUDIO) !=
          PackageManager.PERMISSION_GRANTED
      ) {
        return
      }
      OutsideControlBus.clearKillSwitch()
      val intent =
        Intent(appContext, OutsideControlForegroundService::class.java).apply {
          action = ACTION_START_SERVICE
        }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        appContext.startForegroundService(intent)
      } else {
        appContext.startService(intent)
      }
    }

    fun stopOutsideControl(context: Context) {
      val appContext = context.applicationContext
      OutsideControlBus.triggerKillSwitch()
      OutsideControlBus.setServiceRunning(false)
      val intent = Intent(appContext, OutsideControlForegroundService::class.java)
      appContext.stopService(intent)
    }
  }

  private val mainHandler = Handler(Looper.getMainLooper())
  private var overlay: FloatingControlOverlay? = null

  override fun onCreate() {
    super.onCreate()
    createChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_NOTIF_LISTEN -> {
        OutsideControlBus.clearKillSwitch()
        ActionGuard.shared.resetKillSwitch()
        OutsideControlBus.setListening(true)
        ContinuousVoiceForegroundService.startService(this)
        updateNotification("শুনছে... জরুরি বন্ধে Stop চাপুন")
        overlay?.refreshState()
        return START_STICKY
      }

      ACTION_NOTIF_KILL -> {
        OutsideControlBus.triggerKillSwitch()
        ActionGuard.shared.engageKillSwitch("Outside control notification kill")
        ContinuousVoiceForegroundService.stopService(this)
        updateNotification("Kill Switch চালু — সব অ্যাকশন বন্ধ")
        overlay?.refreshState()
        return START_STICKY
      }

      ACTION_STOP_SERVICE -> {
        OutsideControlBus.triggerKillSwitch()
        ActionGuard.shared.engageKillSwitch("Outside control stopped")
        ContinuousVoiceForegroundService.stopService(this)
        OutsideControlBus.setServiceRunning(false)
        removeOverlaySafely()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
      }

      else -> {
        if (
          ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
          OutsideControlBus.setServiceRunning(false)
          stopSelf()
          return START_NOT_STICKY
        }

        val fgType =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
          } else {
            0
          }

        OutsideControlBus.setServiceRunning(true)
        ServiceCompat.startForeground(
          this,
          NOTIFICATION_ID,
          buildNotification("Outside Control চালু আছে"),
          fgType,
        )
        mainHandler.post {
          if (overlay == null) {
            overlay =
              FloatingControlOverlay(
                  context = this,
                  onListenClick = {
                    OutsideControlBus.clearKillSwitch()
                    ActionGuard.shared.resetKillSwitch()
                    OutsideControlBus.setListening(true)
                    ContinuousVoiceForegroundService.startService(this)
                    updateNotification("শুনছে... জরুরি বন্ধে Stop চাপুন")
                    overlay?.refreshState()
                  },
                  onKillClick = {
                    OutsideControlBus.triggerKillSwitch()
                    ActionGuard.shared.engageKillSwitch("Floating overlay kill")
                    ContinuousVoiceForegroundService.stopService(this)
                    updateNotification("Kill Switch চালু — সব অ্যাকশন বন্ধ")
                    overlay?.refreshState()
                  },
                )
                .also { it.showIfPermitted() }
          } else {
            overlay?.refreshState()
          }
        }
        return START_STICKY
      }
    }
  }

  private fun updateNotification(text: String) {
    val manager = getSystemService(NotificationManager::class.java)
    manager?.notify(NOTIFICATION_ID, buildNotification(text))
  }

  private fun buildNotification(contentText: String): Notification {
    val openAppIntent =
      PendingIntent.getActivity(
        this,
        10,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val listenIntent =
      PendingIntent.getService(
        this,
        11,
        Intent(this, OutsideControlForegroundService::class.java).apply {
          action = ACTION_NOTIF_LISTEN
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val killIntent =
      PendingIntent.getService(
        this,
        12,
        Intent(this, OutsideControlForegroundService::class.java).apply {
          action = ACTION_NOTIF_KILL
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setContentTitle("Risha & Rihad Outside Control")
      .setContentText(contentText)
      .setSmallIcon(android.R.drawable.ic_btn_speak_now)
      .setContentIntent(openAppIntent)
      .setOngoing(true)
      .addAction(android.R.drawable.ic_btn_speak_now, "Listen", listenIntent)
      .addAction(android.R.drawable.ic_delete, "Stop / Kill", killIntent)
      .build()
  }

  private fun createChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java)
      val channel =
        NotificationChannel(
          CHANNEL_ID,
          "Outside Voice & Kill Control",
          NotificationManager.IMPORTANCE_LOW,
        )
      manager?.createNotificationChannel(channel)
    }
  }

  private fun removeOverlaySafely() {
    mainHandler.post {
      overlay?.dismiss()
      overlay = null
    }
  }

  override fun onDestroy() {
    OutsideControlBus.setServiceRunning(false)
    removeOverlaySafely()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null
}

class FloatingControlOverlay(
  private val context: Context,
  private val onListenClick: () -> Unit,
  private val onKillClick: () -> Unit,
) {
  private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
  private var rootView: View? = null
  private var listenBtn: Button? = null
  private var killBtn: Button? = null
  private var params: WindowManager.LayoutParams? = null

  @SuppressLint("ClickableViewAccessibility")
  fun showIfPermitted() {
    if (rootView != null) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
      return
    }

    val layoutType =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
      } else {
        @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
      }

    val lp =
      WindowManager.LayoutParams(
          WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.WRAP_CONTENT,
          layoutType,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
          PixelFormat.TRANSLUCENT,
        )
        .apply {
          gravity = Gravity.TOP or Gravity.END
          x = 24
          y = 220
        }

    val minTouchPx = (48 * context.resources.displayMetrics.density).toInt().coerceAtLeast(110)

    val container =
      LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(8, 8, 8, 8)
        setBackgroundColor(0xCC141126.toInt())
      }

    val micButton =
      Button(context).apply {
        text = "Listen"
        contentDescription = "ভয়েস লিসেনিং শুরু করুন"
        minHeight = minTouchPx
        setBackgroundColor(0xFF16A34A.toInt())
        setTextColor(0xFFFFFFFF.toInt())
        setOnClickListener { onListenClick() }
      }

    val stopButton =
      Button(context).apply {
        text = "KILL"
        contentDescription = "জরুরি Kill Switch, সব কাজ বন্ধ করুন"
        minHeight = minTouchPx
        setBackgroundColor(0xFFDC2626.toInt())
        setTextColor(0xFFFFFFFF.toInt())
        setOnClickListener { onKillClick() }
      }

    var initialX = 0
    var initialY = 0
    var touchX = 0f
    var touchY = 0f

    container.setOnTouchListener { v, event ->
      when (event.action) {
        MotionEvent.ACTION_DOWN -> {
          initialX = lp.x
          initialY = lp.y
          touchX = event.rawX
          touchY = event.rawY
          true
        }
        MotionEvent.ACTION_MOVE -> {
          lp.x = initialX - (event.rawX - touchX).toInt()
          lp.y = initialY + (event.rawY - touchY).toInt()
          runCatching { wm.updateViewLayout(container, lp) }
          true
        }
        MotionEvent.ACTION_UP -> {
          v.performClick()
          true
        }
        else -> false
      }
    }

    container.addView(micButton)
    container.addView(stopButton)

    runCatching {
      wm.addView(container, lp)
      rootView = container
      listenBtn = micButton
      killBtn = stopButton
      params = lp
      refreshState()
    }
  }

  fun refreshState() {
    val current = OutsideControlBus.state.value
    listenBtn?.text = if (current.isListening) "Listening..." else "Listen"
    killBtn?.alpha = if (current.isKillSwitchTripped) 0.75f else 1.0f
  }

  fun dismiss() {
    val view = rootView ?: return
    runCatching { wm.removeView(view) }
    rootView = null
    listenBtn = null
    killBtn = null
    params = null
  }
}
