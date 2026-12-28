package com.example.multiagent.ui

import android.graphics.BlurMaskFilter
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class OrbColorPalette(
  val primary: Color,
  val secondary: Color,
  val coreHighlight: Color,
)

/**
 * Color Grading palette selector matching the active character profile:
 * Ethan (male) -> Cyan/Blue, Elena (female) -> Violet/Gold.
 */
fun resolveOrbColorPalette(isEthanProfile: Boolean): OrbColorPalette {
  return if (isEthanProfile) {
    OrbColorPalette(
      primary = Color(0xFF00E5FF),
      secondary = Color(0xFF2979FF),
      coreHighlight = Color(0xFFE0F7FA),
    )
  } else {
    OrbColorPalette(
      primary = Color(0xFFD500F9),
      secondary = Color(0xFFFF9100),
      coreHighlight = Color(0xFFFCE4EC),
    )
  }
}

/**
 * 6-effect animated holographic voice orb rendered natively on Compose Canvas:
 * 1. Instancing (70 orbiting particles)
 * 2. PBR textures (metallic/depth radial gradient with dark AO rim)
 * 3. Reflections (glass/metal specular highlight and rim reflection)
 * 4. Bloom (soft outer glow via BlurMaskFilter)
 * 5. Light shafts (8 rotating volumetric rays)
 * 6. Color grading (Ethan = Cyan/Blue, Elena = Violet/Gold)
 */
@Composable
fun PremiumOrbView(
  isSpeaking: Boolean,
  isEthanProfile: Boolean,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "premium_orb_anim")

  val phase by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = (2 * PI).toFloat(),
      animationSpec = infiniteRepeatable(animation = tween(4000, easing = LinearEasing)),
      label = "premium_orb_phase",
    )
  val shaftRotation by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(animation = tween(18000, easing = LinearEasing)),
      label = "premium_orb_shafts",
    )
  val pulseScale by
    infiniteTransition.animateFloat(
      initialValue = 0.95f,
      targetValue = if (isSpeaking) 1.15f else 1.02f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(if (isSpeaking) 450 else 2000, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "premium_orb_pulse",
    )

  // 6. Color grading palette for Ethan vs Elena
  val palette = remember(isEthanProfile) { resolveOrbColorPalette(isEthanProfile) }
  val primaryColor = palette.primary
  val secondaryColor = palette.secondary
  val coreHighlight = palette.coreHighlight

  // Reuse native Paint across frames to avoid per-frame allocations in draw scope.
  val bloomPaint = remember {
    Paint().asFrameworkPaint().apply { isAntiAlias = true }
  }
  val lastBloomRadius = remember { FloatArray(1) { -1f } }

  Canvas(modifier = modifier.fillMaxSize()) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val baseRadius = size.minDimension * 0.22f * pulseScale

    // 5. Light shafts (8 rotating volumetric god rays)
    rotate(degrees = shaftRotation, pivot = center) {
      val rayCount = 8
      for (i in 0 until rayCount) {
        val angle = (360f / rayCount) * i
        rotate(degrees = angle, pivot = center) {
          drawRect(
            brush =
              Brush.verticalGradient(
                colors =
                  listOf(
                    primaryColor.copy(alpha = if (isSpeaking) 0.18f else 0.08f),
                    Color.Transparent,
                  ),
                startY = center.y,
                endY = center.y - baseRadius * 2.6f,
              ),
            topLeft = Offset(center.x - baseRadius * 0.12f, center.y - baseRadius * 2.6f),
            size = Size(baseRadius * 0.24f, baseRadius * 2.6f),
          )
        }
      }
    }

    // 4. Bloom (soft outer glow)
    val blurRadius = (baseRadius * 0.65f).coerceAtLeast(1f)
    if (kotlin.math.abs(lastBloomRadius[0] - blurRadius) > 2f) {
      bloomPaint.maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
      lastBloomRadius[0] = blurRadius
    }
    bloomPaint.color = primaryColor.copy(alpha = if (isSpeaking) 0.55f else 0.30f).toArgb()
    drawIntoCanvas { canvas ->
      canvas.nativeCanvas.drawCircle(center.x, center.y, baseRadius * 1.1f, bloomPaint)
    }

    // 2. PBR textures (metallic and depth shading with dark AO rim)
    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              coreHighlight,
              primaryColor,
              secondaryColor.copy(alpha = 0.85f),
              Color(0xFF0A0E17),
            ),
          center = Offset(center.x - baseRadius * 0.25f, center.y - baseRadius * 0.25f),
          radius = baseRadius * 1.15f,
        ),
      radius = baseRadius,
      center = center,
    )

    // 3. Reflections (glass/metal specular highlight and rim reflection)
    drawCircle(
      brush =
        Brush.verticalGradient(
          colors =
            listOf(
              Color.White.copy(alpha = 0.45f),
              Color.Transparent,
              primaryColor.copy(alpha = 0.35f),
            ),
          startY = center.y - baseRadius,
          endY = center.y + baseRadius,
        ),
      radius = baseRadius * 0.92f,
      center = center,
    )

    // 1. Instancing (70 orbiting particles)
    val particleCount = 70
    val stepAngle = (2 * PI / particleCount).toFloat()
    for (i in 0 until particleCount) {
      val angle = phase + i * stepAngle
      val orbitOffset = sin(phase * 2f + i) * (baseRadius * 0.15f)
      val dist = baseRadius * 1.35f + orbitOffset
      val px = center.x + cos(angle) * dist
      val py = center.y + sin(angle) * dist
      val pRadius = if (i % 5 == 0) 4.5f else 2.2f
      drawCircle(
        color =
          if (i % 2 == 0) primaryColor.copy(alpha = 0.75f)
          else Color.White.copy(alpha = 0.50f),
        radius = pRadius,
        center = Offset(px, py),
      )
    }
  }
}
