package com.example.multiagent.ui

import android.graphics.BlurMaskFilter
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class OrbVisualState(val contentDescriptionLabel: String) {
  IDLE("Assistant orb idle"),
  LISTENING("Assistant orb listening"),
  SPEAKING("Assistant orb speaking"),
  THREAT_DETECTED("Assistant orb alert: threat or safety stop detected"),
}

data class OrbColorPalette(
  val primary: Color,
  val secondary: Color,
  val coreHighlight: Color,
)

data class OrbMotionSpec(
  val pulseDurationMs: Int,
  val rippleDurationMs: Int,
  val pulseMinScale: Float,
  val pulseMaxScale: Float,
  val stateBaseScale: Float,
  val bloomAlpha: Float,
  val shaftAlpha: Float,
  val rippleCount: Int,
  val rippleMaxAlpha: Float,
  val orbitDistanceFactor: Float,
  val showThreatArcs: Boolean,
)

/**
 * Resolves the active [OrbVisualState] giving highest visual priority to safety/threat alerts,
 * followed by active speaking, listening, and calm idle states.
 */
fun resolveOrbVisualState(
  isSpeaking: Boolean,
  isListening: Boolean = false,
  isThreatDetected: Boolean = false,
): OrbVisualState =
  when {
    isThreatDetected -> OrbVisualState.THREAT_DETECTED
    isSpeaking -> OrbVisualState.SPEAKING
    isListening -> OrbVisualState.LISTENING
    else -> OrbVisualState.IDLE
  }

/**
 * Color Grading palette selector matching the active character profile and visual state:
 * - Ethan (male) -> Cyan/Blue (Aqua glow while listening)
 * - Elena (female) -> Violet/Gold (Magenta/Rose-Gold glow while listening)
 * - THREAT_DETECTED -> High-contrast Crimson/Amber alert palette
 */
fun resolveOrbColorPalette(
  isEthanProfile: Boolean,
  visualState: OrbVisualState = OrbVisualState.IDLE,
): OrbColorPalette {
  if (visualState == OrbVisualState.THREAT_DETECTED) {
    return OrbColorPalette(
      primary = Color(0xFFFF1744),
      secondary = Color(0xFFFF6D00),
      coreHighlight = Color(0xFFFFE5E5),
    )
  }
  return if (isEthanProfile) {
    if (visualState == OrbVisualState.LISTENING) {
      OrbColorPalette(
        primary = Color(0xFF00FFC8),
        secondary = Color(0xFF00B0FF),
        coreHighlight = Color(0xFFE8FFFF),
      )
    } else {
      OrbColorPalette(
        primary = Color(0xFF00E5FF),
        secondary = Color(0xFF2979FF),
        coreHighlight = Color(0xFFE0F7FA),
      )
    }
  } else {
    if (visualState == OrbVisualState.LISTENING) {
      OrbColorPalette(
        primary = Color(0xFFFF40B5),
        secondary = Color(0xFFFFAB40),
        coreHighlight = Color(0xFFFFF0F6),
      )
    } else {
      OrbColorPalette(
        primary = Color(0xFFD500F9),
        secondary = Color(0xFFFF9100),
        coreHighlight = Color(0xFFFCE4EC),
      )
    }
  }
}

fun resolveOrbMotionSpec(visualState: OrbVisualState): OrbMotionSpec =
  when (visualState) {
    OrbVisualState.IDLE ->
      OrbMotionSpec(
        pulseDurationMs = 2000,
        rippleDurationMs = 2600,
        pulseMinScale = 0.95f,
        pulseMaxScale = 1.03f,
        stateBaseScale = 1.00f,
        bloomAlpha = 0.30f,
        shaftAlpha = 0.08f,
        rippleCount = 0,
        rippleMaxAlpha = 0.0f,
        orbitDistanceFactor = 1.35f,
        showThreatArcs = false,
      )
    OrbVisualState.LISTENING ->
      OrbMotionSpec(
        pulseDurationMs = 950,
        rippleDurationMs = 1700,
        pulseMinScale = 0.96f,
        pulseMaxScale = 1.12f,
        stateBaseScale = 1.05f,
        bloomAlpha = 0.48f,
        shaftAlpha = 0.15f,
        rippleCount = 2,
        rippleMaxAlpha = 0.58f,
        orbitDistanceFactor = 1.48f,
        showThreatArcs = false,
      )
    OrbVisualState.SPEAKING ->
      OrbMotionSpec(
        pulseDurationMs = 450,
        rippleDurationMs = 1400,
        pulseMinScale = 0.96f,
        pulseMaxScale = 1.16f,
        stateBaseScale = 1.08f,
        bloomAlpha = 0.56f,
        shaftAlpha = 0.19f,
        rippleCount = 1,
        rippleMaxAlpha = 0.36f,
        orbitDistanceFactor = 1.42f,
        showThreatArcs = false,
      )
    OrbVisualState.THREAT_DETECTED ->
      OrbMotionSpec(
        pulseDurationMs = 360,
        rippleDurationMs = 1050,
        pulseMinScale = 0.94f,
        pulseMaxScale = 1.22f,
        stateBaseScale = 1.12f,
        bloomAlpha = 0.72f,
        shaftAlpha = 0.26f,
        rippleCount = 3,
        rippleMaxAlpha = 0.85f,
        orbitDistanceFactor = 1.60f,
        showThreatArcs = true,
      )
  }

/**
 * 6-effect animated holographic voice orb rendered natively on Compose Canvas with smooth
 * pulsing rings and spring/tween state-transition animations for IDLE, LISTENING, SPEAKING,
 * and THREAT_DETECTED states.
 */
@Composable
fun PremiumOrbView(
  isSpeaking: Boolean,
  isEthanProfile: Boolean,
  modifier: Modifier = Modifier,
  isListening: Boolean = false,
  isThreatDetected: Boolean = false,
  visualState: OrbVisualState =
    resolveOrbVisualState(
      isSpeaking = isSpeaking,
      isListening = isListening,
      isThreatDetected = isThreatDetected,
    ),
) {
  val motionSpec = remember(visualState) { resolveOrbMotionSpec(visualState) }
  val targetPalette =
    remember(isEthanProfile, visualState) {
      resolveOrbColorPalette(isEthanProfile = isEthanProfile, visualState = visualState)
    }

  // Smooth crossfading palette transitions across Idle, Listening, Speaking, Threat, and Persona
  val colorAnimSpec = tween<Color>(durationMillis = 420, easing = FastOutSlowInEasing)
  val primaryColor by animateColorAsState(
    targetValue = targetPalette.primary,
    animationSpec = colorAnimSpec,
    label = "orb_primary_color",
  )
  val secondaryColor by animateColorAsState(
    targetValue = targetPalette.secondary,
    animationSpec = colorAnimSpec,
    label = "orb_secondary_color",
  )
  val coreHighlight by animateColorAsState(
    targetValue = targetPalette.coreHighlight,
    animationSpec = colorAnimSpec,
    label = "orb_core_color",
  )

  // Smoothly interpolated motion properties with spring bounce for state scale
  val stateBaseScale by animateFloatAsState(
    targetValue = motionSpec.stateBaseScale,
    animationSpec = spring(dampingRatio = 0.65f, stiffness = 320f),
    label = "orb_state_scale",
  )
  val animatedBloomAlpha by animateFloatAsState(
    targetValue = motionSpec.bloomAlpha,
    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
    label = "orb_bloom_alpha",
  )
  val animatedShaftAlpha by animateFloatAsState(
    targetValue = motionSpec.shaftAlpha,
    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
    label = "orb_shaft_alpha",
  )
  val animatedRippleAlpha by animateFloatAsState(
    targetValue = motionSpec.rippleMaxAlpha,
    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
    label = "orb_ripple_alpha",
  )
  val animatedOrbitFactor by animateFloatAsState(
    targetValue = motionSpec.orbitDistanceFactor,
    animationSpec = spring(dampingRatio = 0.7f, stiffness = 240f),
    label = "orb_orbit_factor",
  )
  val threatArcAlpha by animateFloatAsState(
    targetValue = if (motionSpec.showThreatArcs) 0.90f else 0f,
    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
    label = "orb_threat_arc_alpha",
  )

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
  val alertArcRotation by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = -360f,
      animationSpec = infiniteRepeatable(animation = tween(2400, easing = LinearEasing)),
      label = "premium_orb_alert_arcs",
    )
  val pulseScale by
    infiniteTransition.animateFloat(
      initialValue = motionSpec.pulseMinScale,
      targetValue = motionSpec.pulseMaxScale,
      animationSpec =
        infiniteRepeatable(
          animation = tween(motionSpec.pulseDurationMs, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "premium_orb_pulse",
    )
  val rippleProgress by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(motionSpec.rippleDurationMs, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "premium_orb_ripple",
    )

  // Reuse native Paint across frames to avoid per-frame allocations in draw scope.
  val bloomPaint = remember {
    Paint().asFrameworkPaint().apply { isAntiAlias = true }
  }
  val lastBloomRadius = remember { FloatArray(1) { -1f } }

  Canvas(
    modifier =
      modifier.fillMaxSize().semantics {
        contentDescription = visualState.contentDescriptionLabel
      }
  ) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val baseRadius = size.minDimension * 0.21f * stateBaseScale * pulseScale
    val maxOrbDimension = size.minDimension * 0.48f

    // Expanding concentric pulsing waves for listening, speaking, and threat alerts
    if (animatedRippleAlpha > 0.01f) {
      val ringCount = motionSpec.rippleCount.coerceAtLeast(1)
      val strokeBaseWidth = if (motionSpec.showThreatArcs) 5.5f else 3.5f
      for (r in 0 until ringCount) {
        val staggered = (rippleProgress + r.toFloat() / ringCount) % 1f
        val eased = 1f - (1f - staggered) * (1f - staggered)
        val ringRadius = (baseRadius * 1.1f + (maxOrbDimension - baseRadius * 0.9f) * eased)
        val fade = (1f - staggered) * animatedRippleAlpha
        drawCircle(
          color = primaryColor.copy(alpha = fade.coerceIn(0f, 1f)),
          radius = ringRadius,
          center = center,
          style = Stroke(width = strokeBaseWidth * (1f - staggered * 0.45f)),
        )
      }
    }

    // 5. Light shafts (8 rotating volumetric god rays)
    val shaftBoostRotation =
      if (motionSpec.showThreatArcs) shaftRotation * 2.2f else shaftRotation
    rotate(degrees = shaftBoostRotation, pivot = center) {
      val rayCount = 8
      for (i in 0 until rayCount) {
        val angle = (360f / rayCount) * i
        rotate(degrees = angle, pivot = center) {
          drawRect(
            brush =
              Brush.verticalGradient(
                colors =
                  listOf(
                    primaryColor.copy(alpha = animatedShaftAlpha),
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
    if (abs(lastBloomRadius[0] - blurRadius) > 2f) {
      bloomPaint.maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
      lastBloomRadius[0] = blurRadius
    }
    bloomPaint.color = primaryColor.copy(alpha = animatedBloomAlpha).toArgb()
    drawIntoCanvas { canvas ->
      canvas.nativeCanvas.drawCircle(center.x, center.y, baseRadius * 1.12f, bloomPaint)
    }

    // Threat-detection segmented counter-rotating warning arcs
    if (threatArcAlpha > 0.01f) {
      val arcRadius = baseRadius * 1.56f
      val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
      val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
      val arcStroke = Stroke(width = 6f, cap = StrokeCap.Round)
      rotate(degrees = alertArcRotation, pivot = center) {
        for (segment in 0 until 3) {
          drawArc(
            color = primaryColor.copy(alpha = threatArcAlpha),
            startAngle = segment * 120f + 12f,
            sweepAngle = 56f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = arcStroke,
          )
        }
      }
      val innerArcRadius = baseRadius * 1.32f
      val innerTopLeft = Offset(center.x - innerArcRadius, center.y - innerArcRadius)
      val innerArcSize = Size(innerArcRadius * 2f, innerArcRadius * 2f)
      rotate(degrees = -alertArcRotation * 1.35f, pivot = center) {
        for (segment in 0 until 2) {
          drawArc(
            color = secondaryColor.copy(alpha = threatArcAlpha * 0.85f),
            startAngle = segment * 180f + 24f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = innerTopLeft,
            size = innerArcSize,
            style = Stroke(width = 3.5f, cap = StrokeCap.Round),
          )
        }
      }
    }

    // 2. PBR textures (metallic and depth shading with dark AO rim)
    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              coreHighlight,
              primaryColor,
              secondaryColor.copy(alpha = 0.88f),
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

    // 1. Instancing (70 orbiting particles with state-responsive orbit & wobble)
    val particleCount = 70
    val stepAngle = (2 * PI / particleCount).toFloat()
    val wobbleAmp = if (motionSpec.showThreatArcs) 0.24f else 0.15f
    val wobbleFreq = if (motionSpec.showThreatArcs) 3.2f else 2f
    val speedFactor = if (motionSpec.showThreatArcs) 2.0f else if (visualState == OrbVisualState.LISTENING) 1.35f else 1f
    for (i in 0 until particleCount) {
      val angle = phase * speedFactor + i * stepAngle
      val orbitOffset = sin(phase * wobbleFreq + i) * (baseRadius * wobbleAmp)
      val dist = baseRadius * animatedOrbitFactor + orbitOffset
      val px = center.x + cos(angle) * dist
      val py = center.y + sin(angle) * dist
      val pRadius = if (i % 5 == 0) 4.5f else 2.2f
      drawCircle(
        color =
          if (i % 2 == 0) primaryColor.copy(alpha = 0.78f)
          else Color.White.copy(alpha = 0.52f),
        radius = pRadius,
        center = Offset(px, py),
      )
    }
  }
}
