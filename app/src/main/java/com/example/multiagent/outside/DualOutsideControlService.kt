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
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.multiagent.ActionGuard
import com.example.multiagent.MainActivity
import com.example.multiagent.service.ContinuousVoiceForegroundService
import com.example.multiagent.step3.OutsideSignalBus
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object OutsidePermissionHelper {
  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  fun canDrawOverlay(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      Settings.canDrawOverlays(context)
    } else {
      true
    }
  }

  fun openOverlaySettings(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      val intent =
        Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
          )
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      runCatching { context.startActivity(intent) }
    }
  }

  fun openAppNotificationSettings(context: Context) {
    val intent =
      Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    runCatching { context.startActivity(intent) }
  }
}

data class OutsideControlUiState(
  val isServiceRunning: Boolean = false,
  val isListening: Boolean = false,
  val isKilled: Boolean = false,
  val overlayVisible: Boolean = false,
)

object OutsideActionHub {
  private val _state = MutableStateFlow(OutsideControlUiState())
  val state: StateFlow<OutsideControlUiState> = _state.asStateFlow()

  var onListenTriggered: (() -> Unit)? = null
  var onKillTriggered: (() -> Unit)? = null

  fun markServiceRunning(running: Boolean, overlayShown: Boolean = false) {
    _state.value = _state.value.copy(isServiceRunning = running, overlayVisible = overlayShown)
  }

  fun setListeningState(listening: Boolean, notifyListener: Boolean = true) {
    if (_state.value.isKilled && listening) return
    _state.value = _state.value.copy(isListening = listening)
    if (listening && notifyListener) onListenTriggered?.invoke()
  }

  fun tripKillSwitch() {
    _state.value = _state.value.copy(isListening = false, isKilled = true)
    onKillTriggered?.invoke()
  }

  fun clearKillForListen() {
    _state.value = _state.value.copy(isKilled = false)
  }

  internal fun resetForTesting() {
    onListenTriggered = null
    onKillTriggered = null
    _state.value = OutsideControlUiState()
  }
}

class DualOutsideControlService : Service() {

  companion object {
    const val CHANNEL_ID = "risha_dual_outside_channel"
    const val NOTIFICATION_ID = 5001

    const val ACTION_START = "com.example.multiagent.outside.DUAL_START"
    const val ACTION_STOP = "com.example.multiagent.outside.DUAL_STOP"
    const val ACTION_LISTEN = "com.example.multiagent.outside.DUAL_LISTEN"
    const val ACTION_KILL = "com.example.multiagent.outside.DUAL_KILL"

    fun start(context: Context) {
      val appCtx = context.applicationContext
      if (
        ContextCompat.checkSelfPermission(appCtx, Manifest.permission.RECORD_AUDIO) !=
          PackageManager.PERMISSION_GRANTED
      ) {
        return
      }
      OutsideActionHub.clearKillForListen()
      val i = Intent(appCtx, DualOutsideControlService::class.java).apply { action = ACTION_START }
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        appCtx.startForegroundService(i)
      } else {
        appCtx.startService(i)
      }
    }

    fun stop(context: Context) {
      val appCtx = context.applicationContext
      OutsideActionHub.tripKillSwitch()
      OutsideActionHub.markServiceRunning(running = false, overlayShown = false)
      val i = Intent(appCtx, DualOutsideControlService::class.java).apply { action = ACTION_STOP }
      appCtx.stopService(i)
    }
  }

  private val handler = Handler(Looper.getMainLooper())
  private var floatingOverlay: EdgeFloatingButtonOverlay? = null

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_LISTEN -> {
        OutsideActionHub.clearKillForListen()
        OutsideControlBus.clearKillSwitch()
        OutsideSignalBus.clearKill()
        ActionGuard.shared.resetKillSwitch()
        OutsideActionHub.setListeningState(true)
        ContinuousVoiceForegroundService.startService(this)
        refreshNotification("Listening... (থামাতে Stop চাপুন)")
        floatingOverlay?.syncState()
        return START_STICKY
      }

      ACTION_KILL -> {
        OutsideActionHub.tripKillSwitch()
        OutsideControlBus.triggerKillSwitch()
        OutsideSignalBus.triggerKill()
        ActionGuard.shared.engageKillSwitch("Dual outside control kill")
        ContinuousVoiceForegroundService.stopService(this)
        refreshNotification("Stopped / Kill চালু — সব কাজ বন্ধ")
        floatingOverlay?.syncState()
        return START_STICKY
      }

      ACTION_STOP -> {
        OutsideActionHub.tripKillSwitch()
        OutsideControlBus.triggerKillSwitch()
        OutsideSignalBus.triggerKill()
        ActionGuard.shared.engageKillSwitch("Dual outside control stopped")
        ContinuousVoiceForegroundService.stopService(this)
        OutsideActionHub.markServiceRunning(running = false, overlayShown = false)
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
          OutsideActionHub.markServiceRunning(running = false, overlayShown = false)
          stopSelf()
          return START_NOT_STICKY
        }

        val overlayAllowed = OutsidePermissionHelper.canDrawOverlay(this)
        val fgType =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
          } else {
            0
          }

        OutsideActionHub.markServiceRunning(running = true, overlayShown = overlayAllowed)
        ServiceCompat.startForeground(
          this,
          NOTIFICATION_ID,
          buildNotification("Standby · Tap Listen"),
          fgType,
        )

        handler.post {
          if (overlayAllowed) {
            if (floatingOverlay == null) {
              floatingOverlay =
                EdgeFloatingButtonOverlay(
                    context = this,
                    onListenClick = {
                      OutsideActionHub.clearKillForListen()
                      OutsideControlBus.clearKillSwitch()
                      OutsideSignalBus.clearKill()
                      ActionGuard.shared.resetKillSwitch()
                      OutsideActionHub.setListeningState(true)
                      ContinuousVoiceForegroundService.startService(this)
                      refreshNotification("Listening... (থামাতে Stop চাপুন)")
                      floatingOverlay?.syncState()
                    },
                    onKillClick = {
                      OutsideActionHub.tripKillSwitch()
                      OutsideControlBus.triggerKillSwitch()
                      OutsideSignalBus.triggerKill()
                      ActionGuard.shared.engageKillSwitch("Edge floating overlay kill")
                      ContinuousVoiceForegroundService.stopService(this)
                      refreshNotification("Stopped / Kill চালু — সব কাজ বন্ধ")
                      floatingOverlay?.syncState()
                    },
                  )
                  .also { it.show() }
            } else {
              floatingOverlay?.syncState()
            }
          } else {
            // ওভারলে অনুমতি না থাকলে জোর না করে Notification Action ফলব্যাক হিসেবে থাকে
            removeOverlay()
          }
        }
        return START_STICKY
      }
    }
  }

  private fun refreshNotification(statusLine: String) {
    val mgr = getSystemService(NotificationManager::class.java) ?: return
    if (!OutsidePermissionHelper.hasNotificationPermission(this)) return
    mgr.notify(NOTIFICATION_ID, buildNotification(statusLine))
  }

  private fun buildNotification(statusLine: String): Notification {
    val contentPi =
      PendingIntent.getActivity(
        this,
        201,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val listenPi =
      PendingIntent.getService(
        this,
        202,
        Intent(this, DualOutsideControlService::class.java).apply { action = ACTION_LISTEN },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val killPi =
      PendingIntent.getService(
        this,
        203,
        Intent(this, DualOutsideControlService::class.java).apply { action = ACTION_KILL },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setContentTitle("Risha & Rihad")
      .setContentText(statusLine)
      .setSmallIcon(android.R.drawable.ic_btn_speak_now)
      .setContentIntent(contentPi)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .addAction(android.R.drawable.ic_btn_speak_now, "Listen", listenPi)
      .addAction(android.R.drawable.ic_delete, "Stop / Kill", killPi)
      .build()
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val ch =
        NotificationChannel(
          CHANNEL_ID,
          "Outside Voice & Kill Control",
          NotificationManager.IMPORTANCE_LOW,
        )
      getSystemService(NotificationManager::class.java)?.createNotificationChannel(ch)
    }
  }

  private fun removeOverlay() {
    handler.post {
      floatingOverlay?.hide()
      floatingOverlay = null
    }
  }

  override fun onDestroy() {
    OutsideActionHub.markServiceRunning(running = false, overlayShown = false)
    removeOverlay()
    super.onDestroy()
  }

  override fun onBind(intent: Intent?): IBinder? = null
}

class EdgeFloatingButtonOverlay(
  private val context: Context,
  private val onListenClick: () -> Unit,
  private val onKillClick: () -> Unit,
) {
  private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
  private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
  private var rootView: View? = null
  private var micBtn: Button? = null
  private var killBtn: Button? = null

  @SuppressLint("ClickableViewAccessibility")
  fun show() {
    if (rootView != null || !OutsidePermissionHelper.canDrawOverlay(context)) return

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
          // কীবোর্ড ও নিচের বার থেকে দূরে মাঝামাঝি ডান কিনারে শুরু
          gravity = Gravity.TOP or Gravity.END
          x = 16
          y = 320
        }

    val container =
      LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(8, 8, 8, 8)
        background =
          GradientDrawable().apply {
            cornerRadius = 32f
            setColor(0xB8131024.toInt())
          }
      }

    val listenButton =
      Button(context).apply {
        text = "Mic"
        contentDescription = "ভয়েস লিসেনিং শুরু করুন"
        minWidth = dp(52)
        minHeight = dp(52)
        setTextColor(0xFFFFFFFF.toInt())
        setOnClickListener { onListenClick() }
      }

    val stopButton =
      Button(context).apply {
        text = "KILL"
        contentDescription = "জরুরি Kill Switch, সব কাজ বন্ধ করুন"
        minWidth = dp(52)
        minHeight = dp(48)
        setTextColor(0xFFFFFFFF.toInt())
        setBackgroundColor(0xFFDC2626.toInt())
        setOnClickListener { onKillClick() }
      }

    var initialX = 0
    var initialY = 0
    var downRawX = 0f
    var downRawY = 0f
    var isDragging = false

    val dragListener =
      View.OnTouchListener { view, event ->
        when (event.action) {
          MotionEvent.ACTION_DOWN -> {
            initialX = lp.x
            initialY = lp.y
            downRawX = event.rawX
            downRawY = event.rawY
            isDragging = false
            false
          }
          MotionEvent.ACTION_MOVE -> {
            val dx = event.rawX - downRawX
            val dy = event.rawY - downRawY
            if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
              isDragging = true
            }
            if (isDragging) {
              lp.x = (initialX - dx.toInt()).coerceAtLeast(0)
              lp.y = (initialY + dy.toInt()).coerceAtLeast(40)
              runCatching { wm.updateViewLayout(container, lp) }
              true
            } else {
              false
            }
          }
          MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
            val consumedDrag = isDragging
            isDragging = false
            if (consumedDrag) view.cancelPendingInputEvents()
            consumedDrag
          }
          else -> false
        }
      }

    container.setOnTouchListener(dragListener)
    listenButton.setOnTouchListener(dragListener)
    stopButton.setOnTouchListener(dragListener)

    container.addView(listenButton)
    container.addView(stopButton)

    runCatching {
      wm.addView(container, lp)
      rootView = container
      micBtn = listenButton
      killBtn = stopButton
      syncState()
    }
  }

  fun syncState() {
    val st = OutsideActionHub.state.value
    val mic = micBtn ?: return
    val kill = killBtn ?: return

    if (st.isListening) {
      mic.text = "ON"
      mic.setBackgroundColor(0xFF16A34A.toInt())
      mic.alpha = 1.0f
    } else {
      // Standby অবস্থায় শান্ত ও অর্ধস্বচ্ছ লুক
      mic.text = "Mic"
      mic.setBackgroundColor(0xFF2563EB.toInt())
      mic.alpha = 0.72f
    }

    kill.alpha = if (st.isListening || st.isKilled) 1.0f else 0.78f
  }

  fun hide() {
    val v = rootView ?: return
    runCatching { wm.removeView(v) }
    rootView = null
    micBtn = null
    killBtn = null
  }

  private fun dp(value: Int): Int {
    return (value * context.resources.displayMetrics.density).toInt()
  }
}
