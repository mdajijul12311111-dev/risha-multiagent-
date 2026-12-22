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

/**
 * Multi-layered 3D Sci-Fi Holographic Particle Sphere & Gyroscope Rings
 * with real-time RMS dB pulse and state-reactive colors.
 */
@Composable
fun HolographicParticleOrb(
  avatarState: AvatarState,
  orbColor: Color,
  micRmsDb: Float,
  modifier: Modifier = Modifier,
) {
  val isActive =
    avatarState == AvatarState.LISTENING ||
      avatarState == AvatarState.SPEAKING ||
      avatarState == AvatarState.EXECUTING

  val infinite = rememberInfiniteTransition(label = "holo_orb_transition")
  val angleSlow by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = if (isActive) 3400 else 12000, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "holo_angle_slow",
    )
  val angleFast by
    infinite.animateFloat(
      initialValue = 360f,
      targetValue = 0f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = if (isActive) 1900 else 7500, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "holo_angle_fast",
    )
  val pulse by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = if (isActive) 1100 else 2800, easing = LinearEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "holo_pulse",
    )

  val rmsBoost =
    when (avatarState) {
      AvatarState.LISTENING -> micRmsDb.coerceIn(0f, 1f) * 0.22f
      AvatarState.SPEAKING -> 0.08f + pulse * 0.12f
      AvatarState.EXECUTING -> 0.06f + pulse * 0.08f
      else -> pulse * 0.03f
    }

  val secondaryRingColor = MaterialTheme.colorScheme.secondary

  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.size(168.dp)) {
      val center = Offset(size.width / 2f, size.height / 2f)
      val baseR = (size.minDimension / 2f) * (0.72f + rmsBoost * 0.45f)

      // Atmospheric radial glow halo
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                orbColor.copy(alpha = 0.34f + rmsBoost * 0.5f),
                orbColor.copy(alpha = 0.10f),
                Color.Transparent,
              ),
            center = center,
            radius = baseR * 1.45f,
          ),
        radius = baseR * 1.45f,
        center = center,
      )

      // Outer dashed telemetry compass ring
      rotate(degrees = angleSlow, pivot = center) {
        drawCircle(
          color = orbColor.copy(alpha = 0.42f),
          radius = baseR * 1.18f,
          center = center,
          style =
            Stroke(
              width = 1.5.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
            ),
        )
      }

      // Sweep energy arc
      rotate(degrees = angleFast, pivot = center) {
        drawArc(
          brush =
            Brush.sweepGradient(
              colors = listOf(Color.Transparent, orbColor.copy(alpha = 0.85f), orbColor)
            ),
          startAngle = 0f,
          sweepAngle = 210f,
          useCenter = false,
          topLeft = Offset(center.x - baseR * 1.06f, center.y - baseR * 1.06f),
          size = Size(baseR * 2.12f, baseR * 2.12f),
          style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
        )
      }

      // Three tilted counter-rotating 3D gyroscope elliptical rings
      val tilts = listOf(-28f, 34f, 72f)
      tilts.forEachIndexed { idx, tilt ->
        val spinOffset = if (idx % 2 == 0) angleSlow * 0.7f else angleFast * 0.9f
        val ringColor = if (idx == 1 && avatarState == AvatarState.EXECUTING) secondaryRingColor else orbColor
        rotate(degrees = tilt + spinOffset * 0.25f, pivot = center) {
          val rx = baseR * (0.98f - idx * 0.08f)
          val ry = baseR * (0.42f + idx * 0.14f)
          drawOval(
            color = ringColor.copy(alpha = 0.55f - idx * 0.1f),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = (2.0f - idx * 0.35f).dp.toPx()),
          )
          // Orbiting glowing photon node along ellipse
          val rad = ((angleSlow + idx * 115f) * PI / 180.0)
          val px = center.x + (rx * cos(rad)).toFloat()
          val py = center.y + (ry * sin(rad)).toFloat()
          drawCircle(color = ringColor, radius = 3.4.dp.toPx(), center = Offset(px, py))
        }
      }

      // Orbiting particle cloud sphere
      val particleCount = 24
      for (i in 0 until particleCount) {
        val theta = ((i * (360f / particleCount) + angleSlow * 0.55f) * PI / 180.0)
        val ringWave = 0.70f + 0.28f * sin(theta * 3.0 + pulse * PI).toFloat()
        val pr = baseR * ringWave
        val px = center.x + (pr * cos(theta)).toFloat()
        val py = center.y + (pr * sin(theta) * (0.85f + 0.12f * cos(theta * 2.0).toFloat())).toFloat()
        val dotRadius = if (i % 4 == 0) 2.6.dp.toPx() else 1.6.dp.toPx()
        drawCircle(
          color = orbColor.copy(alpha = if (i % 3 == 0) 0.9f else 0.45f),
          radius = dotRadius,
          center = Offset(px, py),
        )
      }

      // Luminous inner core sphere
      val coreR = baseR * (0.50f + rmsBoost * 0.35f)
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                Color.White.copy(alpha = 0.92f),
                orbColor.copy(alpha = 0.85f),
                orbColor.copy(alpha = 0.15f),
              ),
            center = center,
            radius = coreR,
          ),
        radius = coreR,
        center = center,
      )
    }
  }
}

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
