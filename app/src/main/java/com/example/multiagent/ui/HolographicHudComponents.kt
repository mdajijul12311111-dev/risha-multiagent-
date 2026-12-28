package com.example.multiagent.ui

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.multiagent.step2.AvatarState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

data class HudTelemetrySnapshot(
  val batteryPercent: Int = -1,
  val isCharging: Boolean = false,
  val isOnline: Boolean = false,
  val timeText: String = "--:--:--",
  val ramUsedPercent: Int = 0,
  val ramLabel: String = "N/A",
  val cpuCores: Int = Runtime.getRuntime().availableProcessors(),
)

object HudTelemetryReader {
  fun read(context: Context): HudTelemetrySnapshot {
    val batteryIntent =
      runCatching {
          context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }
        .getOrNull()
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val pct =
      if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100)
      else {
        runCatching {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
          }
          .getOrDefault(-1)
      }
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging =
      status == BatteryManager.BATTERY_STATUS_CHARGING ||
        status == BatteryManager.BATTERY_STATUS_FULL

    val online =
      runCatching {
          val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
          val net = cm?.activeNetwork
          val caps = if (net != null) cm.getNetworkCapabilities(net) else null
          caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }
        .getOrDefault(false)

    val timeStr =
      runCatching { SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date()) }
        .getOrDefault("--:--:--")

    var ramPct = 0
    var ramLabel = "N/A"
    runCatching {
      val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
      if (am != null) {
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        if (mi.totalMem > 0L) {
          val used = (mi.totalMem - mi.availMem).coerceAtLeast(0L)
          ramPct = ((used * 100f) / mi.totalMem).toInt().coerceIn(0, 100)
          val usedGb = used / (1024.0 * 1024.0 * 1024.0)
          val totalGb = mi.totalMem / (1024.0 * 1024.0 * 1024.0)
          ramLabel = "${"%.1f".format(usedGb)} / ${"%.1f".format(totalGb)} GB"
        }
      }
    }

    return HudTelemetrySnapshot(
      batteryPercent = pct,
      isCharging = charging,
      isOnline = online,
      timeText = timeStr,
      ramUsedPercent = ramPct,
      ramLabel = ramLabel,
      cpuCores = Runtime.getRuntime().availableProcessors(),
    )
  }
}

@Composable
fun rememberHudTelemetry(context: Context): HudTelemetrySnapshot {
  var snapshot by remember { mutableStateOf(HudTelemetryReader.read(context)) }
  LaunchedEffect(context) {
    while (true) {
      snapshot = HudTelemetryReader.read(context)
      delay(5_000L)
    }
  }
  return snapshot
}

@Composable
fun HudTopStatusBar(
  telemetry: HudTelemetrySnapshot,
  isOnlineAccent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
    shape = MaterialTheme.shapes.small,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)),
    modifier = modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector =
            if (telemetry.isCharging) Icons.Filled.BatteryChargingFull
            else Icons.Filled.BatteryStd,
          contentDescription = "ব্যাটারি",
          tint =
            if (telemetry.batteryPercent in 0..19) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
          text = if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "--%",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = FontFamily.Monospace,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.Schedule,
          contentDescription = "সময়",
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
          text = telemetry.timeText,
          style = MaterialTheme.typography.labelSmall,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = if (telemetry.isOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff,
          contentDescription = "ইন্টারনেট",
          tint = if (telemetry.isOnline) isOnlineAccent else MaterialTheme.colorScheme.error,
          modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(
          text = if (telemetry.isOnline) "ONLINE" else "OFFLINE",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = FontFamily.Monospace,
          color = if (telemetry.isOnline) isOnlineAccent else MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

// HolographicParticleOrb (6-stage engine) lives in HoloRenderEngine.kt in the same package.

@Composable
fun HolographicAudioWaveform(
  avatarState: AvatarState,
  waveColor: Color,
  micRmsDb: Float,
  modifier: Modifier = Modifier,
) {
  val infinite = rememberInfiniteTransition(label = "hud_waveform")
  val phase by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1200, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "wave_phase",
    )

  val amplitude =
    when (avatarState) {
      AvatarState.LISTENING -> 0.25f + micRmsDb.coerceIn(0f, 1f) * 0.75f
      AvatarState.SPEAKING -> 0.65f
      AvatarState.EXECUTING -> 0.40f
      AvatarState.STOPPED -> 0.08f
      AvatarState.IDLE -> 0.16f
    }

  Canvas(modifier = modifier.fillMaxWidth().height(28.dp)) {
    val barCount = 29
    val gap = size.width / barCount
    val cy = size.height / 2f
    for (i in 0 until barCount) {
      val norm = i.toFloat() / (barCount - 1)
      val envelope = sin(norm * PI).toFloat()
      val wave = 0.4f + 0.6f * kotlin.math.abs(sin(phase + i * 0.45f))
      val halfH = (size.height * 0.45f * amplitude * envelope * wave).coerceAtLeast(2.dp.toPx())
      val x = i * gap + gap / 2f
      drawLine(
        color = waveColor.copy(alpha = 0.45f + 0.55f * envelope),
        start = Offset(x, cy - halfH),
        end = Offset(x, cy + halfH),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round,
      )
    }
  }
}

@Composable
fun HolographicSideTelemetryPanel(
  telemetry: HudTelemetrySnapshot,
  statusLabel: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.Memory,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
          text = "SYSTEM HUD",
          style = MaterialTheme.typography.labelLarge,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.primary,
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "RAM: ${telemetry.ramLabel} (${telemetry.ramUsedPercent}%)",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = FontFamily.Monospace,
          color = MaterialTheme.colorScheme.onSurface,
        )
        LinearProgressIndicator(
          progress = { (telemetry.ramUsedPercent / 100f).coerceIn(0f, 1f) },
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier.fillMaxWidth().height(6.dp),
        )
      }

      Text(
        text = "CPU CORES: ${telemetry.cpuCores}",
        style = MaterialTheme.typography.labelSmall,
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "BATTERY: ${if (telemetry.batteryPercent >= 0) "${telemetry.batteryPercent}%" else "--"}",
        style = MaterialTheme.typography.labelSmall,
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "LINK: ${if (telemetry.isOnline) "ONLINE" else "OFFLINE"}",
        style = MaterialTheme.typography.labelSmall,
        fontFamily = FontFamily.Monospace,
        color =
          if (telemetry.isOnline) MaterialTheme.colorScheme.tertiary
          else MaterialTheme.colorScheme.error,
      )
      Text(
        text = "STATUS: $statusLabel",
        style = MaterialTheme.typography.labelSmall,
        fontFamily = FontFamily.Monospace,
        color = MaterialTheme.colorScheme.primary,
      )
    }
  }
}
