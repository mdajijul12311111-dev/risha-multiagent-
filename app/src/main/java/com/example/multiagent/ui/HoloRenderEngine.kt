package com.example.multiagent.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.multiagent.step2.AvatarState
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Color grading LUT presets for the holographic orb and HUD vignette. */
enum class HoloColorGrade(
  val labelBn: String,
  val primaryTint: Color,
  val highlightTint: Color,
  val shadowSplitTint: Color,
) {
  CYBER_CYAN(
    labelBn = "সাইবার সায়ান",
    primaryTint = Color(0xFF00F0FF),
    highlightTint = Color(0xFFE0FFFF),
    shadowSplitTint = Color(0xFF4B2CFF),
  ),
  AMBER_GOLD(
    labelBn = "সিনেমাটিক গোল্ড",
    primaryTint = Color(0xFFFFB703),
    highlightTint = Color(0xFFFFF3C4),
    shadowSplitTint = Color(0xFF8C2D19),
  ),
  EMERALD_MATRIX(
    labelBn = "এমেরাল্ড টিল",
    primaryTint = Color(0xFF00E5A3),
    highlightTint = Color(0xFFD6FFF2),
    shadowSplitTint = Color(0xFF0B3D5E),
  ),
}

/** Toggles for the 6 real-time holographic rendering effects. */
data class HoloRenderConfig(
  val instancing: Boolean = true,
  val pbrTextures: Boolean = true,
  val reflections: Boolean = true,
  val bloom: Boolean = true,
  val lightShafts: Boolean = true,
  val colorGrading: Boolean = true,
  val gradePreset: HoloColorGrade = HoloColorGrade.CYBER_CYAN,
) {
  fun activeCount(): Int {
    return listOf(instancing, pbrTextures, reflections, bloom, lightShafts, colorGrading).count {
      it
    }
  }
}

/** Precomputed immutable particle instance on a Fibonacci sphere for zero-alloc instanced rendering. */
private data class ParticleInstance(
  val baseTheta: Float,
  val basePhi: Float,
  val radiusScale: Float,
  val sizeDp: Float,
  val speedMul: Float,
  val phaseOffset: Float,
  val isAccent: Boolean,
)

private fun buildInstancedSphere(count: Int = 84): List<ParticleInstance> {
  val goldenAngle = (PI * (3.0 - sqrt(5.0))).toFloat()
  return List(count) { i ->
    val y = 1f - (i / (count - 1).coerceAtLeast(1).toFloat()) * 2f
    val phi = acos(y.coerceIn(-1f, 1f))
    val theta = goldenAngle * i
    val ringWave = 0.78f + 0.24f * sin(i * 1.37f)
    ParticleInstance(
      baseTheta = theta,
      basePhi = phi,
      radiusScale = ringWave,
      sizeDp = if (i % 7 == 0) 2.8f else if (i % 3 == 0) 1.9f else 1.25f,
      speedMul = 0.45f + (i % 5) * 0.14f,
      phaseOffset = i * 0.42f,
      isAccent = i % 9 == 0,
    )
  }
}

private fun blendTint(base: Color, grade: Color, strength: Float): Color {
  val s = strength.coerceIn(0f, 1f)
  return Color(
    red = base.red * (1f - s) + grade.red * s,
    green = base.green * (1f - s) + grade.green * s,
    blue = base.blue * (1f - s) + grade.blue * s,
    alpha = base.alpha,
  )
}

/**
 * Upgraded 6-stage real-time Sci-Fi Holographic Voice Orb featuring:
 * 1. Instancing (84 Fibonacci-sphere depth-projected instanced nodes + orbital chevrons)
 * 2. PBR textures (procedural anisotropic brushed-metal grain, Fresnel rim, roughness specular)
 * 3. Reflections (curved softbox glass highlights + mirrored floor reflection plane)
 * 4. Bloom (multi-pass additive glow halos)
 * 5. Light shafts (volumetric rotating crepuscular rays)
 * 6. Color grading (split-tone LUT tinting + cinematic vignette)
 */
@Composable
fun HolographicParticleOrb(
  avatarState: AvatarState,
  orbColor: Color,
  micRmsDb: Float,
  modifier: Modifier = Modifier,
  renderConfig: HoloRenderConfig = HoloRenderConfig(),
) {
  val isActive =
    avatarState == AvatarState.LISTENING ||
      avatarState == AvatarState.SPEAKING ||
      avatarState == AvatarState.EXECUTING

  val instances = remember { buildInstancedSphere(84) }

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
          animation = tween(durationMillis = if (isActive) 1050 else 2800, easing = LinearEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "holo_pulse",
    )

  val rmsBoost =
    when (avatarState) {
      AvatarState.LISTENING -> micRmsDb.coerceIn(0f, 1f) * 0.24f
      AvatarState.SPEAKING -> 0.08f + pulse * 0.13f
      AvatarState.EXECUTING -> 0.06f + pulse * 0.09f
      else -> pulse * 0.03f
    }

  val grade = renderConfig.gradePreset
  val gradedMain =
    if (renderConfig.colorGrading) {
      if (avatarState == AvatarState.STOPPED) orbColor
      else blendTint(orbColor, grade.primaryTint, 0.58f)
    } else {
      orbColor
    }
  val gradedHighlight =
    if (renderConfig.colorGrading) grade.highlightTint else Color.White
  val gradedShadow =
    if (renderConfig.colorGrading) grade.shadowSplitTint else MaterialTheme.colorScheme.secondary

  Box(modifier = modifier, contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.size(184.dp)) {
      val center = Offset(size.width / 2f, size.height * 0.45f)
      val baseR = (size.minDimension / 2f) * (0.62f + rmsBoost * 0.38f)

      // 6. Color Grading subtle ambient vignette / split-tone backdrop
      if (renderConfig.colorGrading) {
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  gradedMain.copy(alpha = 0.14f),
                  gradedShadow.copy(alpha = 0.12f),
                  Color.Transparent,
                ),
              center = center,
              radius = baseR * 1.65f,
            ),
          radius = baseR * 1.65f,
          center = center,
        )
      }

      // 5. Volumetric Light Shafts (crepuscular rotating additive rays)
      if (renderConfig.lightShafts) {
        val shaftCount = 6
        val shaftLen = baseR * (1.58f + rmsBoost * 0.45f)
        for (i in 0 until shaftCount) {
          val rayAngle = angleSlow * 0.45f + i * (360f / shaftCount)
          val intensity = (0.09f + 0.07f * sin((pulse * PI + i * 1.1).toFloat())) + rmsBoost * 0.16f
          rotate(degrees = rayAngle, pivot = center) {
            val rayHalfSpread = baseR * (0.16f + (i % 2) * 0.06f)
            val path =
              Path().apply {
                moveTo(center.x - rayHalfSpread * 0.25f, center.y)
                lineTo(center.x + rayHalfSpread * 0.25f, center.y)
                lineTo(center.x + rayHalfSpread, center.y - shaftLen)
                lineTo(center.x - rayHalfSpread, center.y - shaftLen)
                close()
              }
            drawPath(
              path = path,
              brush =
                Brush.linearGradient(
                  colors =
                    listOf(
                      gradedHighlight.copy(alpha = intensity * 1.3f),
                      gradedMain.copy(alpha = intensity * 0.7f),
                      Color.Transparent,
                    ),
                  start = center,
                  end = Offset(center.x, center.y - shaftLen),
                ),
              blendMode = BlendMode.Plus,
            )
          }
        }
      }

      // 4. Multi-pass Additive Bloom Halos
      if (renderConfig.bloom) {
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  gradedMain.copy(alpha = 0.28f + rmsBoost * 0.42f),
                  gradedMain.copy(alpha = 0.08f),
                  Color.Transparent,
                ),
              center = center,
              radius = baseR * 1.56f,
            ),
          radius = baseR * 1.56f,
          center = center,
          blendMode = BlendMode.Plus,
        )
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  gradedHighlight.copy(alpha = 0.26f + rmsBoost * 0.3f),
                  gradedMain.copy(alpha = 0.14f),
                  Color.Transparent,
                ),
              center = center,
              radius = baseR * 1.15f,
            ),
          radius = baseR * 1.15f,
          center = center,
          blendMode = BlendMode.Plus,
        )
      }

      // 3. Mirrored Floor Reflection Plane directly underneath the orb
      if (renderConfig.reflections) {
        val floorY = center.y + baseR * 1.24f
        drawOval(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  gradedHighlight.copy(alpha = 0.30f + rmsBoost * 0.2f),
                  gradedMain.copy(alpha = 0.18f),
                  gradedShadow.copy(alpha = 0.06f),
                  Color.Transparent,
                ),
              center = Offset(center.x, floorY),
              radius = baseR * 1.12f,
            ),
          topLeft = Offset(center.x - baseR * 1.10f, floorY - baseR * 0.22f),
          size = Size(baseR * 2.20f, baseR * 0.44f),
          blendMode = if (renderConfig.bloom) BlendMode.Plus else BlendMode.SrcOver,
        )
        // Reflected inner core ring ellipse on the glass floor
        drawOval(
          color = gradedMain.copy(alpha = 0.28f),
          topLeft = Offset(center.x - baseR * 0.72f, floorY - baseR * 0.11f),
          size = Size(baseR * 1.44f, baseR * 0.22f),
          style = Stroke(width = 1.1.dp.toPx()),
        )
      }

      // Outer dashed telemetry compass ring
      rotate(degrees = angleSlow, pivot = center) {
        drawCircle(
          color = gradedMain.copy(alpha = 0.44f),
          radius = baseR * 1.16f,
          center = center,
          style =
            Stroke(
              width = 1.4.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f),
            ),
        )
      }

      // Sweep energy arc
      rotate(degrees = angleFast, pivot = center) {
        drawArc(
          brush =
            Brush.sweepGradient(
              colors = listOf(Color.Transparent, gradedMain.copy(alpha = 0.85f), gradedHighlight)
            ),
          startAngle = 0f,
          sweepAngle = 215f,
          useCenter = false,
          topLeft = Offset(center.x - baseR * 1.05f, center.y - baseR * 1.05f),
          size = Size(baseR * 2.10f, baseR * 2.10f),
          style = Stroke(width = 3.0.dp.toPx(), cap = StrokeCap.Round),
        )
      }

      // Three tilted counter-rotating 3D gyroscope elliptical rings
      val tilts = listOf(-28f, 34f, 72f)
      tilts.forEachIndexed { idx, tilt ->
        val spinOffset = if (idx % 2 == 0) angleSlow * 0.7f else angleFast * 0.9f
        val ringColor = if (idx == 1 && avatarState == AvatarState.EXECUTING) gradedShadow else gradedMain
        rotate(degrees = tilt + spinOffset * 0.25f, pivot = center) {
          val rx = baseR * (0.98f - idx * 0.08f)
          val ry = baseR * (0.42f + idx * 0.14f)
          drawOval(
            brush =
              if (renderConfig.pbrTextures) {
                Brush.linearGradient(
                  colors =
                    listOf(
                      gradedHighlight.copy(alpha = 0.75f - idx * 0.1f),
                      ringColor.copy(alpha = 0.50f - idx * 0.08f),
                      gradedShadow.copy(alpha = 0.35f),
                      ringColor.copy(alpha = 0.65f - idx * 0.08f),
                    ),
                  start = Offset(center.x - rx, center.y - ry),
                  end = Offset(center.x + rx, center.y + ry),
                )
              } else {
                Brush.linearGradient(listOf(ringColor.copy(alpha = 0.55f), ringColor.copy(alpha = 0.55f)))
              },
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = (2.1f - idx * 0.35f).dp.toPx()),
          )
          // Orbiting glowing photon node along ellipse
          val rad = ((angleSlow + idx * 115f) * PI / 180.0)
          val px = center.x + (rx * cos(rad)).toFloat()
          val py = center.y + (ry * sin(rad)).toFloat()
          if (renderConfig.bloom) {
            drawCircle(
              color = ringColor.copy(alpha = 0.45f),
              radius = 6.8.dp.toPx(),
              center = Offset(px, py),
              blendMode = BlendMode.Plus,
            )
          }
          drawCircle(color = gradedHighlight, radius = 3.0.dp.toPx(), center = Offset(px, py))
        }
      }

      // 1. Instancing: 84 depth-projected Fibonacci-sphere instanced nodes + orbital chevrons
      if (renderConfig.instancing) {
        val rotRad = (angleSlow * 0.52f * PI / 180.0).toFloat()
        instances.forEach { inst ->
          val theta = inst.baseTheta + rotRad * inst.speedMul
          val phi = inst.basePhi + sin(pulse * PI.toFloat() + inst.phaseOffset) * 0.06f
          val sx = sin(phi) * cos(theta)
          val sy = cos(phi)
          val sz = sin(phi) * sin(theta) // -1 (back) to +1 (front)
          val persp = 1f / (1f - sz * 0.30f)
          val r = baseR * inst.radiusScale * persp
          val px = center.x + sx * r
          val py = center.y + sy * r * 0.90f
          val depthAlpha = ((sz + 1.15f) / 2.15f).coerceIn(0.18f, 0.95f)
          val nodeColor = if (inst.isAccent) gradedHighlight else gradedMain
          val nodeR = (inst.sizeDp * persp * 0.72f).dp.toPx()

          drawCircle(
            color = nodeColor.copy(alpha = depthAlpha * (if (inst.isAccent) 0.95f else 0.65f)),
            radius = nodeR,
            center = Offset(px, py),
          )
          if (inst.isAccent && renderConfig.bloom && sz > 0f) {
            drawCircle(
              color = gradedMain.copy(alpha = 0.28f * depthAlpha),
              radius = nodeR * 2.8f,
              center = Offset(px, py),
              blendMode = BlendMode.Plus,
            )
          }
        }
      }

      // 2. PBR Textures: core metallic/glass shading + Fresnel rim + brushed concentric micro-grain
      val coreR = baseR * (0.50f + rmsBoost * 0.32f)
      if (renderConfig.pbrTextures) {
        // Off-center directional specular + diffuse + deep shadow falloff
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  gradedHighlight.copy(alpha = 0.96f),
                  gradedMain.copy(alpha = 0.88f),
                  gradedShadow.copy(alpha = 0.72f),
                  Color(0xFF030712).copy(alpha = 0.90f),
                ),
              center = Offset(center.x - coreR * 0.26f, center.y - coreR * 0.28f),
              radius = coreR * 1.25f,
            ),
          radius = coreR,
          center = center,
        )
        // Fresnel rim glow around sphere edge
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  Color.Transparent,
                  Color.Transparent,
                  gradedHighlight.copy(alpha = 0.55f + rmsBoost * 0.35f),
                  gradedMain.copy(alpha = 0.72f),
                ),
              center = center,
              radius = coreR,
            ),
          radius = coreR,
          center = center,
          style = Stroke(width = 2.6.dp.toPx()),
        )
        // Procedural anisotropic brushed-texture micro rings inside core
        val grainRings = listOf(0.42f, 0.62f, 0.80f)
        grainRings.forEachIndexed { i, factor ->
          drawCircle(
            color = gradedHighlight.copy(alpha = 0.14f - i * 0.03f),
            radius = coreR * factor,
            center = center,
            style =
              Stroke(
                width = 0.8.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f + i * 2f, 6f), angleSlow * 0.15f),
              ),
          )
        }
      } else {
        drawCircle(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  Color.White.copy(alpha = 0.92f),
                  gradedMain.copy(alpha = 0.85f),
                  gradedMain.copy(alpha = 0.18f),
                ),
              center = center,
              radius = coreR,
            ),
          radius = coreR,
          center = center,
        )
      }

      // 3. Curved Glass Specular Reflections across the sphere dome
      if (renderConfig.reflections) {
        drawArc(
          brush =
            Brush.linearGradient(
              colors =
                listOf(
                  Color.White.copy(alpha = 0.72f),
                  gradedHighlight.copy(alpha = 0.25f),
                  Color.Transparent,
                )
            ),
          startAngle = 205f,
          sweepAngle = 72f,
          useCenter = false,
          topLeft = Offset(center.x - coreR * 0.82f, center.y - coreR * 0.82f),
          size = Size(coreR * 1.64f, coreR * 1.64f),
          style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round),
        )
        drawArc(
          color = gradedMain.copy(alpha = 0.42f),
          startAngle = 28f,
          sweepAngle = 46f,
          useCenter = false,
          topLeft = Offset(center.x - coreR * 0.78f, center.y - coreR * 0.78f),
          size = Size(coreR * 1.56f, coreR * 1.56f),
          style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round),
        )
      }
    }
  }
}

/** Interactive controls sheet for toggling all 6 holographic rendering effects live. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HoloRenderFxSheetContent(
  config: HoloRenderConfig,
  onUpdateConfig: (HoloRenderConfig) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Text(
      text = "হোলোগ্রাফিক গ্রাফিক্স ইঞ্জিন (${config.activeCount()}/6 চালু)",
      style = MaterialTheme.typography.titleMedium,
      fontWeight = FontWeight.Bold,
      color = MaterialTheme.colorScheme.onSurface,
    )
    Text(
      text = "Elena / Ethan ভয়েস অরবের প্রতিটি রেন্ডার ইফেক্ট রিয়েল-টাইমে চালু বা বন্ধ করুন:",
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    FxToggleRow(
      title = "1. Instancing",
      subtitle = "৮৪টি ডেপথ-প্রজেক্টেড থ্রি-ডি পার্টিকেল নোড",
      checked = config.instancing,
      tag = "fx_toggle_instancing",
      onCheckedChange = { onUpdateConfig(config.copy(instancing = it)) },
    )
    FxToggleRow(
      title = "2. PBR Textures",
      subtitle = "ফ্রেসনেল রিম, রাফনেস স্পেকুলার ও ব্রাশড মেটাল টেক্সচার",
      checked = config.pbrTextures,
      tag = "fx_toggle_pbr",
      onCheckedChange = { onUpdateConfig(config.copy(pbrTextures = it)) },
    )
    FxToggleRow(
      title = "3. Reflections",
      subtitle = "গ্লাস ডোম হাইলাইট ও নিচের মিরর ফ্লোর রিফ্লেকশন",
      checked = config.reflections,
      tag = "fx_toggle_reflections",
      onCheckedChange = { onUpdateConfig(config.copy(reflections = it)) },
    )
    FxToggleRow(
      title = "4. Bloom",
      subtitle = "মাল্টি-পাস অ্যাডিটিভ গ্লো ও ফোটন ফ্লেয়ার",
      checked = config.bloom,
      tag = "fx_toggle_bloom",
      onCheckedChange = { onUpdateConfig(config.copy(bloom = it)) },
    )
    FxToggleRow(
      title = "5. Light Shafts",
      subtitle = "ঘূর্ণায়মান ভলিউমেট্রিক লাইট রে",
      checked = config.lightShafts,
      tag = "fx_toggle_shafts",
      onCheckedChange = { onUpdateConfig(config.copy(lightShafts = it)) },
    )
    FxToggleRow(
      title = "6. Color Grading",
      subtitle = "সিনেমাটিক LUT স্প্লিট-টোন ও ভিনয়েট",
      checked = config.colorGrading,
      tag = "fx_toggle_grading",
      onCheckedChange = { onUpdateConfig(config.copy(colorGrading = it)) },
    )

    if (config.colorGrading) {
      Text(
        text = "কালার গ্রেডিং প্রিসেট",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
      )
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        HoloColorGrade.entries.forEach { preset ->
          FilterChip(
            selected = config.gradePreset == preset,
            onClick = { onUpdateConfig(config.copy(gradePreset = preset)) },
            label = { Text(preset.labelBn) },
            modifier =
              Modifier.heightIn(min = 48.dp)
                .testTag("fx_grade_${preset.name.lowercase()}"),
          )
        }
      }
    }
  }
}

@Composable
private fun FxToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  tag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(tag),
    )
  }
}
