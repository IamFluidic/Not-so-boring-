package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import com.example.data.model.WeatherCondition
import com.example.data.repository.MoonPhaseCalculator
import com.example.data.repository.MoonPhaseInfo
import com.example.ui.theme.AtmosphereLighting
import com.example.ui.theme.SkyPopTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interactive 3D-sculpted weather diorama featuring:
 * - Daytime crimson sun disc + matte charcoal clouds + floating orbs
 * - Nighttime true 3D spherical Moon model with astronomically accurate phase terminator,
 *   lunar maria/craters, earthshine, and silver-rimmed matte charcoal clouds
 */
@Composable
fun WeatherDioramaCanvas(
  condition: WeatherCondition,
  isDay: Boolean,
  windSpeedKmh: Double,
  hapticsEnabled: Boolean,
  onBounce: () -> Unit,
  modifier: Modifier = Modifier,
  moonPhase: MoonPhaseInfo = MoonPhaseCalculator.calculateNow(),
  atmosphere: AtmosphereLighting = SkyPopTheme.atmosphere,
) {
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current

  var rawTilt by remember { mutableStateOf(Offset.Zero) }
  var bounceToggle by remember { mutableStateOf(false) }

  val animatedTilt by
    animateOffsetAsState(
      targetValue = rawTilt,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
      label = "diorama_tilt",
    )

  val bounceScale by
    animateFloatAsState(
      targetValue = if (bounceToggle) 1.07f else 1f,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium),
      finishedListener = { bounceToggle = false },
      label = "diorama_bounce",
    )

  val infinite = rememberInfiniteTransition(label = "weather_motion")
  val driftPhase by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 7200, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "drift_phase",
    )

  val particlePhase by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation =
            tween(
              durationMillis = if (windSpeedKmh > 25) 1100 else 1550,
              easing = LinearEasing,
            ),
          repeatMode = RepeatMode.Restart,
        ),
      label = "particle_phase",
    )

  val pulse by
    infinite.animateFloat(
      initialValue = 0.97f,
      targetValue = 1.03f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "sun_pulse",
    )

  val smoothRainSlant by
    animateFloatAsState(
      targetValue = (windSpeedKmh.toFloat() * 0.4f).coerceIn(4f, 22f),
      animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
      label = "diorama_rain_slant",
    )

  val stormPresence by
    animateFloatAsState(
      targetValue = if (condition == WeatherCondition.THUNDERSTORM) 1f else 0f,
      animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
      label = "diorama_storm_presence",
    )

  Box(
    modifier =
      modifier
        .testTag("weather_diorama_stage")
        .pointerInput(Unit) {
          detectTapGestures(
            onTap = {
              bounceToggle = true
              if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              onBounce()
            }
          )
        }
        .pointerInput(Unit) {
          detectDragGestures(
            onDragEnd = { rawTilt = Offset.Zero },
            onDragCancel = { rawTilt = Offset.Zero },
            onDrag = { _, dragAmount ->
              rawTilt =
                Offset(
                  x = (rawTilt.x + dragAmount.x * 0.45f).coerceIn(-48f, 48f),
                  y = (rawTilt.y + dragAmount.y * 0.45f).coerceIn(-36f, 36f),
                )
            },
          )
        }
  ) {
    // Persistent ambient horizon wash so background light never flickers during scene cross-fades
    Canvas(modifier = Modifier.fillMaxSize()) {
      val cx = size.width * 0.5f
      val cy = size.height * 0.50f
      val baseRadius = minOf(size.width, size.height) * 0.315f * bounceScale
      val lightX = (atmosphere.keyLightX + animatedTilt.x * 0.004f).coerceIn(-1f, 1f)
      val stormFlashBoost =
        if (particlePhase in 0.15f..0.26f || particlePhase in 0.65f..0.72f) {
          0.32f * stormPresence
        } else {
          0f
        }

      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                atmosphere.horizonGlowColor.copy(
                  alpha = (0.28f + atmosphere.hazeDensity * 0.25f + stormFlashBoost).coerceAtMost(0.75f)
                ),
                Color.Transparent,
              ),
            center = Offset(cx + lightX * baseRadius * 0.45f, cy + baseRadius * 0.25f),
            radius = baseRadius * 2.4f,
          ),
        center = Offset(cx + lightX * baseRadius * 0.45f, cy + baseRadius * 0.25f),
        radius = baseRadius * 2.4f,
      )
    }

    // Fluid cross-fading & depth-breathing transition between 3D diorama weather states
    AnimatedContent(
      targetState = DioramaSceneKey(condition = condition, isDay = isDay),
      transitionSpec = {
        (fadeIn(animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)) +
          scaleIn(
            initialScale = 0.92f,
            animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
          ))
          .togetherWith(
            fadeOut(animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing)) +
              scaleOut(
                targetScale = 0.96f,
                animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing),
              )
          )
          .using(SizeTransform(clip = false))
      },
      label = "diorama_scene_crossfade",
    ) { scene ->
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawDioramaScene(
          condition = scene.condition,
          isDay = scene.isDay,
          rainSlant = smoothRainSlant,
          moonPhase = moonPhase,
          atmosphere = atmosphere,
          colors = colors,
          animatedTilt = animatedTilt,
          bounceScale = bounceScale,
          driftPhase = driftPhase,
          particlePhase = particlePhase,
          pulse = pulse,
        )
      }
    }
  }
}

@Immutable
private data class DioramaSceneKey(
  val condition: WeatherCondition,
  val isDay: Boolean,
)

private fun DrawScope.drawDioramaScene(
  condition: WeatherCondition,
  isDay: Boolean,
  rainSlant: Float,
  moonPhase: MoonPhaseInfo,
  atmosphere: AtmosphereLighting,
  colors: com.example.ui.theme.SkyPopColors,
  animatedTilt: Offset,
  bounceScale: Float,
  driftPhase: Float,
  particlePhase: Float,
  pulse: Float,
) {
  val cx = size.width * 0.5f
  val cy = size.height * 0.50f
  val baseRadius = minOf(size.width, size.height) * 0.315f * bounceScale

  val tiltBack = animatedTilt * 0.35f
  val tiltMid = animatedTilt * 0.72f
  val tiltFront = animatedTilt * 1.15f

  // Key light direction combines astronomical time-of-day angle with subtle user tilt
  val lightX = (atmosphere.keyLightX + animatedTilt.x * 0.004f).coerceIn(-1f, 1f)
  val lightY = (atmosphere.keyLightY + animatedTilt.y * 0.004f).coerceIn(-1f, 1f)

  val cloudHi = atmosphere.cloudHighlightColor
  val cloudMain = atmosphere.cloudBodyColor
  val cloudDeep = atmosphere.cloudShadowColor
  val sunCore = atmosphere.sunCoreColor
  val sunMid = atmosphere.sunMidColor
  val sunEdge = atmosphere.sunEdgeColor
  val rimLight = atmosphere.rimLightColor
  val rimAlpha = atmosphere.rimLightIntensity
  val nightRim = Color(0xFFEAEFF7)
  val shadowFloor = atmosphere.floorShadowColor.copy(alpha = atmosphere.shadowOpacity)

  val stormFlashBoost =
    if (condition == WeatherCondition.THUNDERSTORM &&
      (particlePhase in 0.15f..0.26f || particlePhase in 0.65f..0.72f)
    ) {
      0.32f
    } else {
      0f
    }

  when (condition) {
        WeatherCondition.CLEAR -> {
          if (isDay) {
            drawSculptedSun(
              center = Offset(cx + tiltMid.x, cy + tiltMid.y),
              radius = baseRadius * 1.22f * pulse,
              rayRotation = driftPhase * (180f / PI.toFloat()) * 0.22f,
              sunCore = sunCore,
              sunMid = sunMid,
              sunEdge = sunEdge,
              lightX = lightX,
              lightY = lightY,
            )
            drawFloatingSideOrbs(
              center = Offset(cx + tiltFront.x, cy + tiltFront.y),
              scale = baseRadius,
              phase = driftPhase,
              orbColor = cloudMain,
              orbShadow = cloudDeep,
              rimColor = rimLight,
              lightX = lightX,
              lightY = lightY,
            )
          } else {
            drawStarfield(driftPhase, tiltBack, nightRim, visibility = atmosphere.starVisibility)
            drawTrue3DMoon(
              center = Offset(cx + tiltMid.x, cy + tiltMid.y),
              radius = baseRadius * 1.16f,
              moonPhase = moonPhase,
            )
          }
        }

        WeatherCondition.PARTLY_CLOUDY -> {
          if (isDay) {
            val sunCenter =
              Offset(
                cx + lightX * baseRadius * 0.22f + tiltBack.x,
                cy - baseRadius * 0.28f + tiltBack.y,
              )
            val sunRad = baseRadius * 1.14f * pulse
            drawCircle(
              brush =
                Brush.radialGradient(
                  colors = listOf(sunMid.copy(alpha = 0.28f), Color.Transparent),
                  center = sunCenter,
                  radius = sunRad * 1.65f,
                ),
              center = sunCenter,
              radius = sunRad * 1.65f,
            )
            drawCircle(
              brush =
                Brush.radialGradient(
                  colors = listOf(sunCore, sunMid, sunEdge),
                  center = Offset(sunCenter.x + lightX * sunRad * 0.25f, sunCenter.y + lightY * sunRad * 0.22f),
                  radius = sunRad * 1.38f,
                ),
              center = sunCenter,
              radius = sunRad,
            )
            drawLine(
              color = cloudDeep.copy(alpha = 0.78f),
              start = Offset(sunCenter.x - sunRad * 0.65f, sunCenter.y - sunRad * 0.48f),
              end = Offset(sunCenter.x - sunRad * 0.08f, sunCenter.y - sunRad * 0.56f),
              strokeWidth = sunRad * 0.085f,
              cap = StrokeCap.Round,
            )
            drawLine(
              color = cloudDeep.copy(alpha = 0.82f),
              start = Offset(sunCenter.x - sunRad * 0.86f, sunCenter.y - sunRad * 0.08f),
              end = Offset(sunCenter.x - sunRad * 0.14f, sunCenter.y - sunRad * 0.14f),
              strokeWidth = sunRad * 0.095f,
              cap = StrokeCap.Round,
            )
          } else {
            drawStarfield(driftPhase, tiltBack, nightRim, visibility = atmosphere.starVisibility)
            val moonCenter = Offset(cx + tiltBack.x, cy - baseRadius * 0.22f + tiltBack.y)
            val moonRad = baseRadius * 1.16f
            drawTrue3DMoon(
              center = moonCenter,
              radius = moonRad,
              moonPhase = moonPhase,
            )
          }

          val driftX = sin(driftPhase) * 6f
          drawLowerSculptedCloud(
            center = Offset(cx + driftX + tiltFront.x, cy + baseRadius * 0.26f + tiltFront.y),
            scale = baseRadius,
            cloudHighlight = cloudHi,
            cloudColor = cloudMain,
            cloudShadow = cloudDeep,
            rimColor = rimLight,
            rimAlpha = rimAlpha,
            floorShadowColor = shadowFloor,
            lightX = lightX,
            lightY = lightY,
            specularStrength = atmosphere.specularStrength,
          )
          drawFloatingSideOrbs(
            center = Offset(cx + tiltFront.x, cy + baseRadius * 0.12f + tiltFront.y),
            scale = baseRadius,
            phase = driftPhase,
            orbColor = cloudMain,
            orbShadow = cloudDeep,
            rimColor = rimLight,
            lightX = lightX,
            lightY = lightY,
          )
        }

        WeatherCondition.OVERCAST -> {
          if (!isDay) {
            drawStarfield(driftPhase, tiltBack, nightRim, visibility = atmosphere.starVisibility)
            drawTrue3DMoon(
              center = Offset(cx + baseRadius * 0.12f + tiltBack.x, cy - baseRadius * 0.34f + tiltBack.y),
              radius = baseRadius * 0.88f,
              moonPhase = moonPhase,
            )
          }
          val driftA = sin(driftPhase) * 9f
          val driftB = cos(driftPhase) * 7f
          drawLowerSculptedCloud(
            center = Offset(cx - baseRadius * 0.16f + driftA + tiltBack.x, cy - baseRadius * 0.14f + tiltBack.y),
            scale = baseRadius * 0.88f,
            cloudHighlight = cloudHi,
            cloudColor = cloudMain.copy(alpha = 0.90f),
            cloudShadow = cloudDeep,
            rimColor = rimLight,
            rimAlpha = rimAlpha * 0.75f,
            floorShadowColor = Color.Transparent,
            lightX = lightX,
            lightY = lightY,
            specularStrength = atmosphere.specularStrength,
          )
          drawLowerSculptedCloud(
            center = Offset(cx + baseRadius * 0.08f + driftB + tiltFront.x, cy + baseRadius * 0.18f + tiltFront.y),
            scale = baseRadius * 1.06f,
            cloudHighlight = cloudHi,
            cloudColor = cloudMain,
            cloudShadow = cloudDeep,
            rimColor = rimLight,
            rimAlpha = rimAlpha,
            floorShadowColor = shadowFloor,
            lightX = lightX,
            lightY = lightY,
            specularStrength = atmosphere.specularStrength,
          )
        }

        WeatherCondition.FOG -> {
          if (!isDay) {
            drawStarfield(driftPhase, tiltBack, nightRim, visibility = atmosphere.starVisibility)
            drawTrue3DMoon(
              center = Offset(cx + tiltBack.x, cy - baseRadius * 0.25f + tiltBack.y),
              radius = baseRadius * 0.86f,
              moonPhase = moonPhase,
            )
          }
          drawLowerSculptedCloud(
            center = Offset(cx + tiltBack.x, cy - baseRadius * 0.08f + tiltBack.y),
            scale = baseRadius * 0.94f,
            cloudHighlight = cloudHi,
            cloudColor = cloudMain.copy(alpha = 0.85f),
            cloudShadow = cloudDeep,
            rimColor = rimLight,
            rimAlpha = rimAlpha * 0.8f,
            floorShadowColor = shadowFloor,
            lightX = lightX,
            lightY = lightY,
            specularStrength = atmosphere.specularStrength,
          )
          for (layer in 0..2) {
            val offsetX = sin(driftPhase + layer * 1.4f) * 18f
            val y = cy + baseRadius * (0.34f + layer * 0.26f) + tiltFront.y * 0.5f
            drawLine(
              color = atmosphere.rimLightColor.copy(alpha = (0.38f - layer * 0.09f) * atmosphere.hazeDensity.coerceAtLeast(0.4f)),
              start = Offset(cx - baseRadius * 1.3f + offsetX, y),
              end = Offset(cx + baseRadius * 1.3f + offsetX, y),
              strokeWidth = baseRadius * 0.18f,
              cap = StrokeCap.Round,
            )
          }
        }

        WeatherCondition.DRIZZLE,
        WeatherCondition.RAIN,
        WeatherCondition.HEAVY_RAIN -> {
          if (!isDay) {
            drawStarfield(driftPhase, tiltBack, nightRim, visibility = atmosphere.starVisibility)
            drawTrue3DMoon(
              center = Offset(cx - baseRadius * 0.28f + tiltBack.x, cy - baseRadius * 0.32f + tiltBack.y),
              radius = baseRadius * 0.78f,
              moonPhase = moonPhase,
            )
          }
          val dropCount =
            when (condition) {
              WeatherCondition.DRIZZLE -> 8
              WeatherCondition.RAIN -> 13
              else -> 18
            }
          drawRainStreaks(
            origin = Offset(cx + tiltMid.x, cy + baseRadius * 0.22f + tiltMid.y),
            width = baseRadius * 2.0f,
            height = baseRadius * 1.18f,
            phase = particlePhase,
            count = dropCount,
            dropColor = colors.rainBlue,
            slant = rainSlant,
          )
          drawLowerSculptedCloud(
            center = Offset(cx + tiltFront.x, cy - baseRadius * 0.06f + tiltFront.y),
            scale = baseRadius * 1.04f,
            cloudHighlight = cloudHi,
            cloudColor = cloudMain,
            cloudShadow = cloudDeep,
            rimColor = rimLight,
            rimAlpha = rimAlpha,
            floorShadowColor = shadowFloor,
            lightX = lightX,
            lightY = lightY,
            specularStrength = atmosphere.specularStrength,
          )
        }

        WeatherCondition.SNOW -> {
          if (!isDay) {
            drawStarfield(driftPhase, tiltBack, nightRim, visibility = atmosphere.starVisibility)
            drawTrue3DMoon(
              center = Offset(cx + baseRadius * 0.25f + tiltBack.x, cy - baseRadius * 0.32f + tiltBack.y),
              radius = baseRadius * 0.80f,
              moonPhase = moonPhase,
            )
          }
          drawSnowFlakes(
            origin = Offset(cx + tiltMid.x, cy + baseRadius * 0.16f + tiltMid.y),
            width = baseRadius * 2.1f,
            height = baseRadius * 1.25f,
            phase = particlePhase,
            flakeColor = if (colors.isDark) Color(0xFFF1F5F9) else Color(0xFFFFFFFF),
            rimColor = rimLight.copy(alpha = 0.60f),
          )
          drawLowerSculptedCloud(
            center = Offset(cx + tiltFront.x, cy - baseRadius * 0.10f + tiltFront.y),
            scale = baseRadius * 1.02f,
            cloudHighlight = cloudHi,
            cloudColor = cloudMain,
            cloudShadow = cloudDeep,
            rimColor = rimLight,
            rimAlpha = rimAlpha,
            floorShadowColor = shadowFloor,
            lightX = lightX,
            lightY = lightY,
            specularStrength = atmosphere.specularStrength,
          )
        }

        WeatherCondition.THUNDERSTORM -> {
          drawRainStreaks(
            origin = Offset(cx + tiltMid.x, cy + baseRadius * 0.20f + tiltMid.y),
            width = baseRadius * 2.0f,
            height = baseRadius * 1.15f,
            phase = particlePhase,
            count = 14,
            dropColor = colors.rainBlue,
            slant = 14f,
          )
          drawLightningBolt(
            topCenter = Offset(cx + tiltMid.x, cy + baseRadius * 0.20f + tiltMid.y),
            scale = baseRadius * 0.88f,
            boltColor = colors.sunGold,
            flashAlpha = if (stormFlashBoost > 0f) 1f else 0.78f,
          )
          drawLowerSculptedCloud(
            center = Offset(cx + tiltFront.x, cy - baseRadius * 0.12f + tiltFront.y),
            scale = baseRadius * 1.06f,
            cloudHighlight = if (stormFlashBoost > 0f) colors.sunGold.copy(alpha = 0.45f) else cloudHi,
            cloudColor = cloudMain,
            cloudShadow = cloudDeep,
            rimColor = rimLight,
            rimAlpha = (rimAlpha + stormFlashBoost).coerceAtMost(1f),
            floorShadowColor = shadowFloor,
            lightX = lightX,
            lightY = lightY,
            specularStrength = atmosphere.specularStrength,
          )
        }
  }
}

/**
 * True 3D spherical Moon renderer using exact synodic phase angle & elliptical terminator geometry:
 * - Renders the full matte-dark 3D lunar sphere (earthshine + dark lunar maria)
 * - Clips & renders the astronomically exact illuminated hemisphere (New -> Waxing -> Full -> Waning)
 * - Adds 3D spherical limb darkening, craters, and directional lunar glow
 */
fun DrawScope.drawTrue3DMoon(
  center: Offset,
  radius: Float,
  moonPhase: MoonPhaseInfo,
) {
  val phase = ((moonPhase.phase % 1.0) + 1.0) % 1.0
  val theta = phase * 2.0 * PI
  val cosTheta = cos(theta)
  val litSideOffset = if (phase < 0.5) radius * 0.25f else -radius * 0.25f

  // Soft directional atmospheric glow along the illuminated limb
  if (moonPhase.illuminationPct > 3) {
    val glowAlpha = (0.12f + 0.18f * (moonPhase.illuminationPct / 100f)).coerceIn(0f, 0.30f)
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(Color(0xFFE6ECF7).copy(alpha = glowAlpha), Color.Transparent),
          center = Offset(center.x + litSideOffset, center.y),
          radius = radius * 1.55f,
        ),
      center = Offset(center.x + litSideOffset, center.y),
      radius = radius * 1.55f,
    )
  }

  val sphereClip =
    Path().apply {
      addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
    }

  clipPath(sphereClip) {
    // 1. Unlit matte-charcoal lunar sphere (always visible as a full 3D sphere with earthshine)
    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              Color(0xFF33363E),
              Color(0xFF212328),
              Color(0xFF131417),
            ),
          center = Offset(center.x - radius * 0.15f, center.y - radius * 0.25f),
          radius = radius * 1.35f,
        ),
      center = center,
      radius = radius,
    )

    // Subtle dark-side lunar maria (earthshine texture)
    drawMoonMaria(center = center, radius = radius, tint = Color(0xFF141518).copy(alpha = 0.38f))

    // 2. Astronomically exact illuminated spherical lune / gibbous / full path
    if (phase in 0.015..0.985) {
      val ovalBounds = Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius)
      val rx = (radius * abs(cosTheta).toFloat()).coerceAtLeast(0.5f)
      val terminatorBounds = Rect(center.x - rx, center.y - radius, center.x + rx, center.y + radius)

      val litPath =
        Path().apply {
          if (phase in 0.485..0.515) {
            addOval(ovalBounds)
          } else if (phase < 0.5) {
            // Waxing: Right limb is illuminated (12 -> 3 -> 6 o'clock)
            arcTo(ovalBounds, startAngleDegrees = -90f, sweepAngleDegrees = 180f, forceMoveTo = true)
            // Terminator from 6 -> 12 o'clock
            val sweepBack = if (cosTheta >= 0.0) -180f else 180f
            arcTo(terminatorBounds, startAngleDegrees = 90f, sweepAngleDegrees = sweepBack, forceMoveTo = false)
            close()
          } else {
            // Waning: Left limb is illuminated (6 -> 9 -> 12 o'clock)
            arcTo(ovalBounds, startAngleDegrees = 90f, sweepAngleDegrees = 180f, forceMoveTo = true)
            // Terminator from 12 -> 6 o'clock
            val sweepBack = if (cosTheta >= 0.0) -180f else 180f
            arcTo(terminatorBounds, startAngleDegrees = -90f, sweepAngleDegrees = sweepBack, forceMoveTo = false)
            close()
          }
        }

      clipPath(litPath) {
        // 3D lit surface gradient (matte-pearl white with crisp spherical shading)
        val highlightCenter =
          Offset(
            center.x + (if (phase < 0.5) radius * 0.38f else -radius * 0.38f),
            center.y - radius * 0.22f,
          )
        drawRect(
          brush =
            Brush.radialGradient(
              colors =
                listOf(
                  Color(0xFFFFFFFF),
                  Color(0xFFE7ECF3),
                  Color(0xFFC7CFD9),
                  Color(0xFF9EA6B4),
                ),
              center = highlightCenter,
              radius = radius * 1.45f,
            ),
          topLeft = Offset(center.x - radius, center.y - radius),
          size = Size(radius * 2f, radius * 2f),
        )

        // Subtle sunlit lunar craters / maria
        drawMoonMaria(center = center, radius = radius, tint = Color(0xFF9EA7B6).copy(alpha = 0.28f))
      }
    }

    // Subtle crisp dark wind-whisk accent near top-right of sphere matching night sculpture art
    drawLine(
      color = Color(0xFF121316).copy(alpha = 0.62f),
      start = Offset(center.x + radius * 0.18f, center.y - radius * 0.58f),
      end = Offset(center.x + radius * 0.68f, center.y - radius * 0.48f),
      strokeWidth = radius * 0.06f,
      cap = StrokeCap.Round,
    )
  }
}

private fun DrawScope.drawMoonMaria(center: Offset, radius: Float, tint: Color) {
  drawCircle(color = tint, radius = radius * 0.22f, center = Offset(center.x - radius * 0.24f, center.y - radius * 0.18f))
  drawCircle(color = tint, radius = radius * 0.16f, center = Offset(center.x + radius * 0.28f, center.y - radius * 0.08f))
  drawCircle(color = tint, radius = radius * 0.19f, center = Offset(center.x - radius * 0.10f, center.y + radius * 0.28f))
  drawCircle(color = tint, radius = radius * 0.11f, center = Offset(center.x + radius * 0.22f, center.y + radius * 0.34f))
}

private fun DrawScope.drawLowerSculptedCloud(
  center: Offset,
  scale: Float,
  cloudHighlight: Color,
  cloudColor: Color,
  cloudShadow: Color,
  rimColor: Color,
  rimAlpha: Float,
  floorShadowColor: Color,
  lightX: Float,
  lightY: Float,
  specularStrength: Float,
) {
  if (floorShadowColor != Color.Transparent) {
    val shadowShiftX = -lightX * scale * 0.24f
    val puffs = listOf(-0.92f to 0.36f, -0.35f to 0.42f, 0.32f to 0.38f, 0.88f to 0.28f)
    puffs.forEach { (ox, r) ->
      drawCircle(
        color = floorShadowColor,
        center = Offset(center.x + scale * ox + shadowShiftX, center.y + scale * 0.42f),
        radius = scale * r,
      )
    }
  }

  data class SphereSpec(val dx: Float, val dy: Float, val r: Float, val hasRim: Boolean)
  val spheres =
    listOf(
      SphereSpec(-1.02f, -0.18f, 0.38f, true),
      SphereSpec(-0.62f, 0.08f, 0.48f, true),
      SphereSpec(-0.18f, 0.18f, 0.38f, true),
      SphereSpec(0.32f, 0.14f, 0.44f, true),
      SphereSpec(-0.48f, -0.14f, 0.34f, true),
      SphereSpec(0.08f, -0.02f, 0.26f, true),
    )

  val rimCenterAngle = (atan2(lightY.toDouble(), lightX.toDouble()) * 180.0 / PI).toFloat()
  val rimStartAngle = rimCenterAngle - 36f

  spheres.forEach { s ->
    val pos = Offset(center.x + scale * s.dx, center.y + scale * s.dy)
    val rad = scale * s.r

    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              cloudHighlight.copy(alpha = (0.75f + specularStrength * 0.25f).coerceIn(0f, 1f)),
              cloudColor,
              cloudShadow,
            ),
          center =
            Offset(
              pos.x + lightX * rad * 0.36f,
              pos.y + lightY * rad * 0.34f,
            ),
          radius = rad * (1.25f + (1f - specularStrength) * 0.55f),
        ),
      center = pos,
      radius = rad,
    )

    if (s.hasRim) {
      drawArc(
        color = rimColor.copy(alpha = rimAlpha.coerceIn(0.15f, 0.90f)),
        startAngle = rimStartAngle,
        sweepAngle = 72f,
        useCenter = false,
        topLeft = Offset(pos.x - rad + 2f, pos.y - rad + 2f),
        size = Size((rad - 2f) * 2f, (rad - 2f) * 2f),
        style = Stroke(width = rad * 0.08f, cap = StrokeCap.Round),
      )
    }
  }
}

private fun DrawScope.drawFloatingSideOrbs(
  center: Offset,
  scale: Float,
  phase: Float,
  orbColor: Color,
  orbShadow: Color,
  rimColor: Color,
  lightX: Float,
  lightY: Float,
) {
  val specs =
    listOf(
      Triple(-1.14f, 0.42f, 0.22f),
      Triple(1.16f, -0.16f, 0.22f),
      Triple(1.18f, 0.28f, 0.19f),
    )
  specs.forEachIndexed { idx, (dx, dy, rFrac) ->
    val bob = sin(phase + idx * 1.5f) * 5f
    val pos = Offset(center.x + scale * dx, center.y + scale * dy + bob)
    val rad = scale * rFrac
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(rimColor.copy(alpha = 0.72f), orbColor, orbShadow),
          center = Offset(pos.x + lightX * rad * 0.40f, pos.y + lightY * rad * 0.35f),
          radius = rad * 1.45f,
        ),
      center = pos,
      radius = rad,
    )
  }
}

private fun DrawScope.drawSculptedSun(
  center: Offset,
  radius: Float,
  rayRotation: Float,
  sunCore: Color,
  sunMid: Color,
  sunEdge: Color,
  lightX: Float,
  lightY: Float,
) {
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(sunMid.copy(alpha = 0.34f), Color.Transparent),
        center = center,
        radius = radius * 1.85f,
      ),
    center = center,
    radius = radius * 1.85f,
  )

  rotate(degrees = rayRotation, pivot = center) {
    val rayCount = 10
    for (i in 0 until rayCount) {
      val angle = (i * (360f / rayCount)) * (PI / 180.0)
      val inner = radius * 1.16f
      val outer = radius * 1.38f
      drawLine(
        color = sunMid.copy(alpha = 0.75f),
        start =
          Offset(
            center.x + (cos(angle) * inner).toFloat(),
            center.y + (sin(angle) * inner).toFloat(),
          ),
        end =
          Offset(
            center.x + (cos(angle) * outer).toFloat(),
            center.y + (sin(angle) * outer).toFloat(),
          ),
        strokeWidth = radius * 0.11f,
        cap = StrokeCap.Round,
      )
    }
  }

  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(sunCore, sunMid, sunEdge),
        center = Offset(center.x + lightX * radius * 0.30f, center.y + lightY * radius * 0.30f),
        radius = radius * 1.4f,
      ),
    center = center,
    radius = radius,
  )
}

private fun DrawScope.drawStarfield(
  phase: Float,
  tilt: Offset,
  starColor: Color,
  visibility: Float = 1f,
) {
  if (visibility <= 0.02f) return
  val stars =
    listOf(
      Offset(-0.95f, -0.75f) to 2.5f,
      Offset(0.88f, -0.68f) to 3.0f,
      Offset(-0.72f, 0.25f) to 2.0f,
      Offset(0.92f, 0.18f) to 2.2f,
      Offset(0.24f, -0.88f) to 2.8f,
      Offset(-0.35f, -0.92f) to 1.8f,
    )
  val cx = size.width * 0.5f
  val cy = size.height * 0.46f
  val spread = minOf(size.width, size.height) * 0.42f
  stars.forEachIndexed { idx, (pos, r) ->
    val twinkle = 0.35f + 0.55f * ((sin(phase * 2f + idx * 1.3f) + 1f) * 0.5f)
    drawCircle(
      color = starColor.copy(alpha = (twinkle * 0.65f * visibility).coerceIn(0f, 1f)),
      center = Offset(cx + pos.x * spread + tilt.x * 0.6f, cy + pos.y * spread + tilt.y * 0.6f),
      radius = r,
    )
  }
}

private fun DrawScope.drawRainStreaks(
  origin: Offset,
  width: Float,
  height: Float,
  phase: Float,
  count: Int,
  dropColor: Color,
  slant: Float,
) {
  for (i in 0 until count) {
    val lane = (i + 0.5f) / count.toFloat()
    val xBase = origin.x - width * 0.46f + lane * width * 0.92f
    val progress = (phase + (i * 0.37f)) % 1f
    val yStart = origin.y + progress * height * 0.72f
    val len = height * 0.24f
    val alpha = (1f - progress).coerceIn(0.18f, 0.95f)
    drawLine(
      color = dropColor.copy(alpha = alpha),
      start = Offset(xBase, yStart),
      end = Offset(xBase - slant, yStart + len),
      strokeWidth = 7f,
      cap = StrokeCap.Round,
    )
  }
}

private fun DrawScope.drawSnowFlakes(
  origin: Offset,
  width: Float,
  height: Float,
  phase: Float,
  flakeColor: Color,
  rimColor: Color,
) {
  val count = 16
  for (i in 0 until count) {
    val lane = (i + 0.5f) / count.toFloat()
    val progress = (phase + (i * 0.29f)) % 1f
    val sway = sin((progress * 2f * PI + i).toDouble()).toFloat() * 14f
    val x = origin.x - width * 0.46f + lane * width * 0.92f + sway
    val y = origin.y + progress * height * 0.85f
    val radius = 6f + (i % 3) * 2.5f
    val alpha = (1f - progress * 0.85f).coerceIn(0.2f, 1f)
    drawCircle(color = rimColor.copy(alpha = alpha), center = Offset(x, y), radius = radius + 2f)
    drawCircle(color = flakeColor.copy(alpha = alpha), center = Offset(x, y), radius = radius)
  }
}

private fun DrawScope.drawLightningBolt(
  topCenter: Offset,
  scale: Float,
  boltColor: Color,
  flashAlpha: Float,
) {
  val path =
    Path().apply {
      moveTo(topCenter.x + scale * 0.06f, topCenter.y)
      lineTo(topCenter.x - scale * 0.22f, topCenter.y + scale * 0.48f)
      lineTo(topCenter.x + scale * 0.04f, topCenter.y + scale * 0.48f)
      lineTo(topCenter.x - scale * 0.16f, topCenter.y + scale * 0.98f)
      lineTo(topCenter.x + scale * 0.28f, topCenter.y + scale * 0.34f)
      lineTo(topCenter.x + scale * 0.02f, topCenter.y + scale * 0.34f)
      close()
    }
  drawPath(path = path, color = boltColor.copy(alpha = flashAlpha))
}
