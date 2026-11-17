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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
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
import com.example.ui.theme.WeatherSkin
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

internal class DioramaDrawScratch {
  val moonSphereClip = Path()
  val moonLitPath = Path()
  val lightningBoltPath = Path()
  val moonOrbitDashEffect: PathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
  val sunOrbitDashEffect: PathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
}

internal object DioramaStageGeometry {
  data class StageMetrics(
    val cx: Float,
    val cy: Float,
    val baseRadius: Float,
  )

  const val CLEAR_SUN_SCALE = 0.90f
  const val CLEAR_MOON_SCALE = 0.88f
  const val PARTLY_CLOUDY_SUN_SCALE = 0.88f
  const val PARTLY_CLOUDY_MOON_SCALE = 0.88f

  fun computeMetrics(
    width: Float,
    height: Float,
    isFullStageBackdrop: Boolean,
    bounceScale: Float = 1f,
  ): StageMetrics {
    val cx = width * 0.5f
    val cy = if (isFullStageBackdrop) height * 0.16f else height * 0.50f
    val effectiveStageH = if (isFullStageBackdrop) height * 0.36f else height
    val scaleFactor = if (isFullStageBackdrop) 0.255f else 0.30f
    val baseRadius = minOf(width, effectiveStageH) * scaleFactor * bounceScale
    return StageMetrics(cx = cx, cy = cy, baseRadius = baseRadius)
  }
}

/**
 * Interactive 3D-sculpted weather diorama featuring:
 * - Daytime crimson sun disc + matte charcoal clouds + floating orbs
 * - Nighttime true 3D spherical Moon model with astronomically accurate phase terminator,
 *   lunar maria/craters, earthshine, and silver-rimmed matte charcoal clouds
 * - Hardware accelerometer tilt parallax + interactive kinetic particle physics
 */
@Composable
fun WeatherDioramaCanvas(
  condition: WeatherCondition,
  isDay: Boolean,
  windSpeedKmh: Double,
  hapticsEnabled: Boolean,
  onBounce: () -> Unit,
  modifier: Modifier = Modifier,
  cloudCoverPct: Int = 40,
  moonPhase: MoonPhaseInfo = MoonPhaseCalculator.calculateNow(),
  atmosphere: AtmosphereLighting = SkyPopTheme.atmosphere,
  isStageActive: Boolean = true,
  isOccludedByModal: Boolean = false,
  isFullStageBackdrop: Boolean = false,
  handlePointerGestures: Boolean = true,
  externalBounceTrigger: Int = 0,
  externalDragTilt: Offset = Offset.Zero,
  externalSensorTilt: AccelerometerTiltState? = null,
  particleSystem: DioramaParticleSimulation = remember { DioramaParticleSimulation() },
) {
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var isLifecycleStarted by remember(lifecycleOwner) {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
  }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> isLifecycleStarted = true
        Lifecycle.Event.ON_STOP -> isLifecycleStarted = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val isActivelyRunning = isStageActive && isLifecycleStarted && !isOccludedByModal
  val sensorTilt =
    externalSensorTilt ?: rememberAccelerometerTiltState(enabled = isActivelyRunning)
  val drawScratch = remember { DioramaDrawScratch() }

  var rawTilt by remember { mutableStateOf(Offset.Zero) }
  var bounceToggle by remember { mutableStateOf(false) }

  LaunchedEffect(externalBounceTrigger) {
    if (externalBounceTrigger > 0) {
      bounceToggle = true
      particleSystem.triggerGustImpulse()
    }
  }

  val animatedTilt by
    animateOffsetAsState(
      targetValue = if (handlePointerGestures) rawTilt else externalDragTilt,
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

  val driftPhase: Float
  val particlePhase: Float
  val pulse: Float
  if (isActivelyRunning) {
    val infinite = rememberInfiniteTransition(label = "weather_motion")
    val animDrift by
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

    val animParticle by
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

    val animPulse by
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
    driftPhase = animDrift
    particlePhase = animParticle
    pulse = animPulse
  } else {
    driftPhase = 0f
    particlePhase = 0f
    pulse = 1f
  }

  val stormPresence by
    animateFloatAsState(
      targetValue = if (condition == WeatherCondition.THUNDERSTORM) 1f else 0f,
      animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
      label = "diorama_storm_presence",
    )

  LaunchedEffect(isActivelyRunning, condition, windSpeedKmh) {
    if (!isActivelyRunning) return@LaunchedEffect
    // Step all weather particles at a smooth ~60fps (~15.5ms) cadence
    val minStepNanos = 15_500_000L
    var lastStepNanos = 0L
    while (isActive) {
      withFrameNanos { frameNanos ->
        if (lastStepNanos == 0L) {
          lastStepNanos = frameNanos
        } else {
          val elapsed = frameNanos - lastStepNanos
          if (elapsed >= minStepNanos) {
            val dt = elapsed / 1_000_000_000f
            val dragTiltX = (animatedTilt.x / 48f).coerceIn(-1f, 1f)
            val dragTiltY = (animatedTilt.y / 36f).coerceIn(-1f, 1f)
            particleSystem.step(
              dtSeconds = dt,
              condition = condition,
              windSpeedKmh = windSpeedKmh,
              tiltX = (sensorTilt.tiltX + dragTiltX * 0.85f).coerceIn(-1.2f, 1.2f),
              tiltY = (sensorTilt.tiltY + dragTiltY * 0.85f).coerceIn(-1.2f, 1.2f),
              gravityDownFactor = sensorTilt.gravityDownFactor,
            )
            lastStepNanos = frameNanos
          }
        }
      }
    }
  }

  val gestureModifier =
    if (handlePointerGestures) {
      Modifier.testTag("weather_diorama_stage")
        .pointerInput(Unit) {
          detectTapGestures(
            onTap = {
              bounceToggle = true
              particleSystem.triggerGustImpulse()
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
    } else {
      Modifier
    }

  Box(modifier = modifier.then(gestureModifier)) {
    // Persistent ambient horizon wash so background light never flickers during scene cross-fades
    Canvas(modifier = Modifier.fillMaxSize()) {
      val metrics =
        DioramaStageGeometry.computeMetrics(
          width = size.width,
          height = size.height,
          isFullStageBackdrop = isFullStageBackdrop,
          bounceScale = bounceScale,
        )
      val cx = metrics.cx
      val cy = metrics.cy
      val baseRadius = metrics.baseRadius
      val effectiveTiltX = animatedTilt.x + sensorTilt.tiltX * 26f
      val lightX = (atmosphere.keyLightX + effectiveTiltX * 0.004f).coerceIn(-1f, 1f)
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

    // Fluid cross-fading & depth-breathing transition between 3D diorama weather & skin states
    AnimatedContent(
      targetState = DioramaSceneKey(condition = condition, isDay = isDay, skin = colors.skin),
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
        val combinedTilt =
          Offset(
            x = animatedTilt.x + sensorTilt.tiltX * 26f,
            y = animatedTilt.y + sensorTilt.tiltY * 18f,
          )
        drawDioramaScene(
          condition = scene.condition,
          isDay = scene.isDay,
          skin = scene.skin,
          cloudCoverPct = cloudCoverPct,
          moonPhase = moonPhase,
          atmosphere = atmosphere,
          colors = colors,
          animatedTilt = combinedTilt,
          bounceScale = bounceScale,
          driftPhase = driftPhase,
          particlePhase = particlePhase,
          pulse = pulse,
          particleSystem = particleSystem,
          isFullStageBackdrop = isFullStageBackdrop,
          scratch = drawScratch,
        )
      }
    }
  }
}

@Immutable
private data class DioramaSceneKey(
  val condition: WeatherCondition,
  val isDay: Boolean,
  val skin: WeatherSkin,
)

private fun DrawScope.drawDioramaScene(
  condition: WeatherCondition,
  isDay: Boolean,
  skin: WeatherSkin,
  cloudCoverPct: Int,
  moonPhase: MoonPhaseInfo,
  atmosphere: AtmosphereLighting,
  colors: com.example.ui.theme.SkyPopColors,
  animatedTilt: Offset,
  bounceScale: Float,
  driftPhase: Float,
  particlePhase: Float,
  pulse: Float,
  particleSystem: DioramaParticleSimulation,
  isFullStageBackdrop: Boolean,
  scratch: DioramaDrawScratch,
) {
  val metrics =
    DioramaStageGeometry.computeMetrics(
      width = size.width,
      height = size.height,
      isFullStageBackdrop = isFullStageBackdrop,
      bounceScale = bounceScale,
    )
  val cx = metrics.cx
  val cy = metrics.cy
  val baseRadius = metrics.baseRadius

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

  drawSkinStageBackdrop(
    skin = skin,
    center = Offset(cx + tiltBack.x * 0.4f, cy + tiltBack.y * 0.4f),
    baseRadius = baseRadius,
    pulse = pulse,
    driftPhase = driftPhase,
    accent = colors.accent,
    secondaryAccent = colors.secondaryAccent,
  )

  if (isFullStageBackdrop) {
    drawLowerDioramaHorizonAccent(
      driftPhase = driftPhase,
      tilt = tiltMid,
      accent = if (isDay) sunMid else colors.accent,
      secondaryAccent = colors.secondaryAccent,
      cloudColor = cloudMain,
      horizonColor = atmosphere.horizonGlowColor,
    )
  }

  when (condition) {
        WeatherCondition.CLEAR -> {
          if (isDay) {
            drawSculptedSun(
              center = Offset(cx + tiltMid.x, cy + tiltMid.y),
              radius = baseRadius * DioramaStageGeometry.CLEAR_SUN_SCALE * pulse,
              rayRotation = driftPhase * (180f / PI.toFloat()) * 0.22f,
              sunCore = sunCore,
              sunMid = sunMid,
              sunEdge = sunEdge,
              lightX = lightX,
              lightY = lightY,
              skin = skin,
              accent = colors.accent,
              secondaryAccent = colors.secondaryAccent,
              surfaceBg = colors.background,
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
              skin = skin,
              accent = colors.accent,
              secondaryAccent = colors.secondaryAccent,
            )
            if (cloudCoverPct >= 15) {
              val wispScale = baseRadius * (0.48f + (cloudCoverPct.coerceAtMost(60) / 100f) * 0.28f)
              val driftX = sin(driftPhase) * 7f
              drawLowerSculptedCloud(
                center = Offset(cx + baseRadius * 0.34f + driftX + tiltFront.x, cy + baseRadius * 0.30f + tiltFront.y),
                scale = wispScale,
                cloudHighlight = cloudHi,
                cloudColor = cloudMain.copy(alpha = 0.88f),
                cloudShadow = cloudDeep,
                rimColor = rimLight,
                rimAlpha = rimAlpha * 0.85f,
                floorShadowColor = Color.Transparent,
                lightX = lightX,
                lightY = lightY,
                specularStrength = atmosphere.specularStrength,
                skin = skin,
                accent = colors.accent,
                secondaryAccent = colors.secondaryAccent,
              )
            }
          } else {
            drawStarfield(
              phase = driftPhase,
              tilt = tiltBack,
              starColor = nightRim,
              visibility = atmosphere.starVisibility,
              skin = skin,
              accent = colors.accent,
            )
            val moonCenter = Offset(cx + tiltMid.x, cy + tiltMid.y)
            val moonRadius = baseRadius * DioramaStageGeometry.CLEAR_MOON_SCALE
            drawSkinMoonOrbit(
              center = moonCenter,
              radius = moonRadius,
              skin = skin,
              pulse = pulse,
              driftPhase = driftPhase,
              accent = colors.accent,
              secondaryAccent = colors.secondaryAccent,
              dashEffect = scratch.moonOrbitDashEffect,
            )
            drawTrue3DMoon(
              center = moonCenter,
              radius = moonRadius,
              moonPhase = moonPhase,
              sphereClip = scratch.moonSphereClip,
              litPath = scratch.moonLitPath,
            )
            if (cloudCoverPct >= 15) {
              val wispScale = baseRadius * (0.46f + (cloudCoverPct.coerceAtMost(60) / 100f) * 0.25f)
              val driftX = sin(driftPhase) * 6f
              drawLowerSculptedCloud(
                center = Offset(cx + baseRadius * 0.32f + driftX + tiltFront.x, cy + baseRadius * 0.28f + tiltFront.y),
                scale = wispScale,
                cloudHighlight = cloudHi,
                cloudColor = cloudMain.copy(alpha = 0.86f),
                cloudShadow = cloudDeep,
                rimColor = rimLight,
                rimAlpha = rimAlpha * 0.85f,
                floorShadowColor = Color.Transparent,
                lightX = lightX,
                lightY = lightY,
                specularStrength = atmosphere.specularStrength,
                skin = skin,
                accent = colors.accent,
                secondaryAccent = colors.secondaryAccent,
              )
            }
          }
        }

        WeatherCondition.PARTLY_CLOUDY -> {
          val driftBackX = cos(driftPhase * 0.85f) * 8f
          if (isDay) {
            val sunCenter =
              Offset(
                cx + lightX * baseRadius * 0.22f + tiltBack.x,
                cy - baseRadius * 0.24f + tiltBack.y,
              )
            val sunRad = baseRadius * DioramaStageGeometry.PARTLY_CLOUDY_SUN_SCALE * pulse
            drawPartlyCloudySunOrb(
              sunCenter = sunCenter,
              sunRad = sunRad,
              rayRotation = driftPhase * (180f / PI.toFloat()) * 0.16f,
              sunCore = sunCore,
              sunMid = sunMid,
              sunEdge = sunEdge,
              cloudDeep = cloudDeep,
              lightX = lightX,
              lightY = lightY,
              skin = skin,
              accent = colors.accent,
              secondaryAccent = colors.secondaryAccent,
              surfaceBg = colors.background,
              dashEffect = scratch.sunOrbitDashEffect,
            )
          } else {
            drawStarfield(
              phase = driftPhase,
              tilt = tiltBack,
              starColor = nightRim,
              visibility = atmosphere.starVisibility,
              skin = skin,
              accent = colors.accent,
            )
            val moonCenter = Offset(cx + tiltBack.x, cy - baseRadius * 0.20f + tiltBack.y)
            val moonRad = baseRadius * DioramaStageGeometry.PARTLY_CLOUDY_MOON_SCALE
            drawSkinMoonOrbit(
              center = moonCenter,
              radius = moonRad,
              skin = skin,
              pulse = pulse,
              driftPhase = driftPhase,
              accent = colors.accent,
              secondaryAccent = colors.secondaryAccent,
              dashEffect = scratch.moonOrbitDashEffect,
            )
            drawTrue3DMoon(
              center = moonCenter,
              radius = moonRad,
              moonPhase = moonPhase,
              sphereClip = scratch.moonSphereClip,
              litPath = scratch.moonLitPath,
            )
          }

          if (cloudCoverPct >= 45) {
            drawLowerSculptedCloud(
              center = Offset(cx - baseRadius * 0.34f + driftBackX + tiltMid.x, cy + baseRadius * 0.04f + tiltMid.y),
              scale = baseRadius * 0.68f,
              cloudHighlight = cloudHi,
              cloudColor = cloudMain.copy(alpha = 0.90f),
              cloudShadow = cloudDeep,
              rimColor = rimLight,
              rimAlpha = rimAlpha * 0.80f,
              floorShadowColor = Color.Transparent,
              lightX = lightX,
              lightY = lightY,
              specularStrength = atmosphere.specularStrength,
              skin = skin,
              accent = colors.accent,
              secondaryAccent = colors.secondaryAccent,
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
            skin = skin,
            accent = colors.accent,
            secondaryAccent = colors.secondaryAccent,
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
            skin = skin,
            accent = colors.accent,
            secondaryAccent = colors.secondaryAccent,
          )
        }

        WeatherCondition.OVERCAST -> {
          if (isDay) {
            // Diffused daytime sun peeking softly from behind the upper overcast cloud bank
            val diffusedSunCenter = Offset(cx - baseRadius * 0.22f + tiltBack.x, cy - baseRadius * 0.32f + tiltBack.y)
            val diffusedSunRad = baseRadius * 0.64f * pulse
            drawPartlyCloudySunOrb(
              sunCenter = diffusedSunCenter,
              sunRad = diffusedSunRad,
              rayRotation = driftPhase * (180f / PI.toFloat()) * 0.12f,
              sunCore = sunCore.copy(alpha = 0.85f),
              sunMid = sunMid.copy(alpha = 0.80f),
              sunEdge = sunEdge.copy(alpha = 0.75f),
              cloudDeep = cloudDeep,
              lightX = lightX,
              lightY = lightY,
              skin = skin,
              accent = colors.accent,
              secondaryAccent = colors.secondaryAccent,
              surfaceBg = colors.background,
              dashEffect = scratch.sunOrbitDashEffect,
            )
          } else {
            drawStarfield(
              phase = driftPhase,
              tilt = tiltBack,
              starColor = nightRim,
              visibility = atmosphere.starVisibility,
              skin = skin,
              accent = colors.accent,
            )
            val moonCenter = Offset(cx + baseRadius * 0.12f + tiltBack.x, cy - baseRadius * 0.34f + tiltBack.y)
            val moonRad = baseRadius * 0.72f
            drawSkinMoonOrbit(
              center = moonCenter,
              radius = moonRad,
              skin = skin,
              pulse = pulse,
              driftPhase = driftPhase,
              accent = colors.accent,
              secondaryAccent = colors.secondaryAccent,
              dashEffect = scratch.moonOrbitDashEffect,
            )
            drawTrue3DMoon(
              center = moonCenter,
              radius = moonRad,
              moonPhase = moonPhase,
              sphereClip = scratch.moonSphereClip,
              litPath = scratch.moonLitPath,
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
            skin = skin,
            accent = colors.accent,
            secondaryAccent = colors.secondaryAccent,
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
            skin = skin,
            accent = colors.accent,
            secondaryAccent = colors.secondaryAccent,
          )
        }

        WeatherCondition.FOG -> {
          if (!isDay) {
            drawStarfield(
              phase = driftPhase,
              tilt = tiltBack,
              starColor = nightRim,
              visibility = atmosphere.starVisibility,
              skin = skin,
              accent = colors.accent,
            )
            val moonCenter = Offset(cx + tiltBack.x, cy - baseRadius * 0.25f + tiltBack.y)
            val moonRad = baseRadius * 0.70f
            drawSkinMoonOrbit(
              center = moonCenter,
              radius = moonRad,
              skin = skin,
              pulse = pulse,
              driftPhase = driftPhase,
              accent = colors.accent,
              secondaryAccent = colors.secondaryAccent,
              dashEffect = scratch.moonOrbitDashEffect,
            )
            drawTrue3DMoon(
              center = moonCenter,
              radius = moonRad,
              moonPhase = moonPhase,
              sphereClip = scratch.moonSphereClip,
              litPath = scratch.moonLitPath,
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
            skin = skin,
            accent = colors.accent,
            secondaryAccent = colors.secondaryAccent,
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
            drawStarfield(
              phase = driftPhase,
              tilt = tiltBack,
              starColor = nightRim,
              visibility = atmosphere.starVisibility,
              skin = skin,
              accent = colors.accent,
            )
            val moonCenter = Offset(cx - baseRadius * 0.28f + tiltBack.x, cy - baseRadius * 0.32f + tiltBack.y)
            val moonRad = baseRadius * 0.66f
            drawSkinMoonOrbit(
              center = moonCenter,
              radius = moonRad,
              skin = skin,
              pulse = pulse,
              driftPhase = driftPhase,
              accent = colors.accent,
              secondaryAccent = colors.secondaryAccent,
              dashEffect = scratch.moonOrbitDashEffect,
            )
            drawTrue3DMoon(
              center = moonCenter,
              radius = moonRad,
              moonPhase = moonPhase,
              sphereClip = scratch.moonSphereClip,
              litPath = scratch.moonLitPath,
            )
          }
          // Interactive accelerometer-driven raindrops + kinetic splash ripples behind the 3D cloud deck
          particleSystem.drawParticles(
            scope = this,
            condition = condition,
            isDay = isDay,
            skin = skin,
            colors = colors,
            atmosphere = atmosphere,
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
            skin = skin,
            accent = colors.accent,
            secondaryAccent = colors.secondaryAccent,
          )
        }

        WeatherCondition.SNOW -> {
          if (!isDay) {
            drawStarfield(
              phase = driftPhase,
              tilt = tiltBack,
              starColor = nightRim,
              visibility = atmosphere.starVisibility,
              skin = skin,
              accent = colors.accent,
            )
            val moonCenter = Offset(cx + baseRadius * 0.25f + tiltBack.x, cy - baseRadius * 0.32f + tiltBack.y)
            val moonRad = baseRadius * 0.68f
            drawSkinMoonOrbit(
              center = moonCenter,
              radius = moonRad,
              skin = skin,
              pulse = pulse,
              driftPhase = driftPhase,
              accent = colors.accent,
              secondaryAccent = colors.secondaryAccent,
              dashEffect = scratch.moonOrbitDashEffect,
            )
            drawTrue3DMoon(
              center = moonCenter,
              radius = moonRad,
              moonPhase = moonPhase,
              sphereClip = scratch.moonSphereClip,
              litPath = scratch.moonLitPath,
            )
          }
          // Interactive accelerometer-driven blowing snow drifting from behind and around the clouds
          particleSystem.drawParticles(
            scope = this,
            condition = condition,
            isDay = isDay,
            skin = skin,
            colors = colors,
            atmosphere = atmosphere,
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
            skin = skin,
            accent = colors.accent,
            secondaryAccent = colors.secondaryAccent,
          )
        }

        WeatherCondition.THUNDERSTORM -> {
          particleSystem.drawParticles(
            scope = this,
            condition = condition,
            isDay = isDay,
            skin = skin,
            colors = colors,
            atmosphere = atmosphere,
          )
          drawLightningBolt(
            topCenter = Offset(cx + tiltMid.x, cy + baseRadius * 0.20f + tiltMid.y),
            scale = baseRadius * 0.88f,
            boltColor = colors.sunGold,
            flashAlpha = if (stormFlashBoost > 0f) 1f else 0.78f,
            boltPath = scratch.lightningBoltPath,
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
            skin = skin,
            accent = colors.accent,
            secondaryAccent = colors.secondaryAccent,
          )
        }
  }

  // Subtle tilt-reactive foreground air motes for Clear / Partly Cloudy / Overcast / Fog
  if (condition == WeatherCondition.CLEAR ||
    condition == WeatherCondition.PARTLY_CLOUDY ||
    condition == WeatherCondition.OVERCAST ||
    condition == WeatherCondition.FOG
  ) {
    particleSystem.drawParticles(
      scope = this,
      condition = condition,
      isDay = isDay,
      skin = skin,
      colors = colors,
      atmosphere = atmosphere,
    )
  }
}

private fun DrawScope.drawLowerDioramaHorizonAccent(
  driftPhase: Float,
  tilt: Offset,
  accent: Color,
  secondaryAccent: Color,
  cloudColor: Color,
  horizonColor: Color,
) {
  val w = size.width
  val h = size.height
  val horizonY = h * 0.90f
  val driftX = sin(driftPhase) * (w * 0.03f)

  val orbs =
    listOf(
      Triple(Offset(w * 0.18f + driftX + tilt.x * 0.65f, horizonY - h * 0.03f + tilt.y * 0.4f), w * 0.19f, accent.copy(alpha = 0.42f)),
      Triple(Offset(w * 0.52f - driftX * 0.7f + tilt.x * 0.45f, horizonY + h * 0.01f + tilt.y * 0.35f), w * 0.24f, horizonColor.copy(alpha = 0.38f)),
      Triple(Offset(w * 0.84f + driftX * 0.5f + tilt.x * 0.75f, horizonY - h * 0.02f + tilt.y * 0.45f), w * 0.17f, secondaryAccent.copy(alpha = 0.36f)),
      Triple(Offset(w * 0.34f - driftX * 0.4f + tilt.x * 0.55f, horizonY + h * 0.02f + tilt.y * 0.30f), w * 0.13f, cloudColor.copy(alpha = 0.32f)),
    )

  orbs.forEach { (center, radius, tint) ->
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(tint, tint.copy(alpha = tint.alpha * 0.35f), Color.Transparent),
          center = center,
          radius = radius,
        ),
      center = center,
      radius = radius,
    )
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
  sphereClip: Path = Path(),
  litPath: Path = Path(),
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

  sphereClip.reset()
  sphereClip.addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))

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

      litPath.reset()
      if (phase in 0.485..0.515) {
        litPath.addOval(ovalBounds)
      } else if (phase < 0.5) {
        // Waxing: Right limb is illuminated (12 -> 3 -> 6 o'clock)
        litPath.arcTo(ovalBounds, startAngleDegrees = -90f, sweepAngleDegrees = 180f, forceMoveTo = true)
        // Terminator from 6 -> 12 o'clock
        val sweepBack = if (cosTheta >= 0.0) -180f else 180f
        litPath.arcTo(terminatorBounds, startAngleDegrees = 90f, sweepAngleDegrees = sweepBack, forceMoveTo = false)
        litPath.close()
      } else {
        // Waning: Left limb is illuminated (6 -> 9 -> 12 o'clock)
        litPath.arcTo(ovalBounds, startAngleDegrees = 90f, sweepAngleDegrees = 180f, forceMoveTo = true)
        // Terminator from 12 -> 6 o'clock
        val sweepBack = if (cosTheta >= 0.0) -180f else 180f
        litPath.arcTo(terminatorBounds, startAngleDegrees = -90f, sweepAngleDegrees = sweepBack, forceMoveTo = false)
        litPath.close()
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

private fun DrawScope.drawSkinStageBackdrop(
  skin: WeatherSkin,
  center: Offset,
  baseRadius: Float,
  pulse: Float,
  driftPhase: Float,
  accent: Color,
  secondaryAccent: Color,
) {
  when (skin) {
    WeatherSkin.SUNLIT_CLAY -> Unit

    WeatherSkin.MIDNIGHT_ARCADE -> {
      // Subtle CRT scanline horizon disc & retro arcade corner target brackets
      val stageRad = baseRadius * 1.56f * pulse
      val bracketLen = baseRadius * 0.22f
      val halfW = baseRadius * 1.62f
      val halfH = baseRadius * 1.32f
      val corners =
        listOf(
          Triple(Offset(center.x - halfW, center.y - halfH), 1f, 1f),
          Triple(Offset(center.x + halfW, center.y - halfH), -1f, 1f),
          Triple(Offset(center.x - halfW, center.y + halfH), 1f, -1f),
          Triple(Offset(center.x + halfW, center.y + halfH), -1f, -1f),
        )
      corners.forEach { (pt, dx, dy) ->
        drawLine(
          color = accent.copy(alpha = 0.48f),
          start = pt,
          end = Offset(pt.x + dx * bracketLen, pt.y),
          strokeWidth = 2.6f,
          cap = StrokeCap.Square,
        )
        drawLine(
          color = accent.copy(alpha = 0.48f),
          start = pt,
          end = Offset(pt.x, pt.y + dy * bracketLen),
          strokeWidth = 2.6f,
          cap = StrokeCap.Square,
        )
      }
      for (i in -5..5) {
        val y = center.y + i * baseRadius * 0.20f
        val halfSpan = stageRad * 0.92f
        drawLine(
          color = secondaryAccent.copy(alpha = 0.08f),
          start = Offset(center.x - halfSpan, y),
          end = Offset(center.x + halfSpan, y),
          strokeWidth = 2f,
        )
      }
    }

    WeatherSkin.MATCHA_MIST -> {
      // Breathing concentric botanical mist rings
      val ringScales = listOf(1.22f, 1.52f, 1.82f)
      ringScales.forEachIndexed { idx, factor ->
        val r = baseRadius * factor * (1f + sin(driftPhase + idx * 0.9f) * 0.03f)
        drawCircle(
          color = secondaryAccent.copy(alpha = 0.24f - idx * 0.06f),
          center = center,
          radius = r,
          style = Stroke(width = (3.5f - idx * 0.8f).coerceAtLeast(1.2f)),
        )
      }
    }

    WeatherSkin.COBALT_STUDIO -> {
      // Drafted architectural blueprint reticle, compass crosshairs & dashed orbit
      val orbitRad = baseRadius * 1.55f
      drawCircle(
        color = secondaryAccent.copy(alpha = 0.28f),
        center = center,
        radius = orbitRad,
        style =
          Stroke(
            width = 2.2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), phase = driftPhase * 16f),
          ),
      )
      drawLine(
        color = secondaryAccent.copy(alpha = 0.18f),
        start = Offset(center.x - orbitRad * 1.15f, center.y),
        end = Offset(center.x + orbitRad * 1.15f, center.y),
        strokeWidth = 1.6f,
      )
      drawLine(
        color = secondaryAccent.copy(alpha = 0.18f),
        start = Offset(center.x, center.y - orbitRad * 1.05f),
        end = Offset(center.x, center.y + orbitRad * 1.05f),
        strokeWidth = 1.6f,
      )
      for (i in 0 until 8) {
        val ang = (i * 45.0) * (PI / 180.0)
        val inner = orbitRad * 0.93f
        val outer = orbitRad * 1.04f
        drawLine(
          color = secondaryAccent.copy(alpha = 0.34f),
          start = Offset(center.x + (cos(ang) * inner).toFloat(), center.y + (sin(ang) * inner).toFloat()),
          end = Offset(center.x + (cos(ang) * outer).toFloat(), center.y + (sin(ang) * outer).toFloat()),
          strokeWidth = 2.0f,
          cap = StrokeCap.Round,
        )
      }
    }
  }
}

private fun DrawScope.drawSkinMoonOrbit(
  center: Offset,
  radius: Float,
  skin: WeatherSkin,
  pulse: Float,
  driftPhase: Float,
  accent: Color,
  secondaryAccent: Color,
  dashEffect: PathEffect,
) {
  when (skin) {
    WeatherSkin.SUNLIT_CLAY -> Unit
    WeatherSkin.MIDNIGHT_ARCADE -> {
      drawArc(
        color = accent.copy(alpha = 0.65f),
        startAngle = driftPhase * (180f / PI.toFloat()) * 0.5f,
        sweepAngle = 210f,
        useCenter = false,
        topLeft = Offset(center.x - radius * 1.26f, center.y - radius * 1.26f),
        size = Size(radius * 2.52f, radius * 2.52f),
        style = Stroke(width = 3.2f, cap = StrokeCap.Round),
      )
    }
    WeatherSkin.MATCHA_MIST -> {
      drawCircle(
        color = secondaryAccent.copy(alpha = 0.30f),
        center = center,
        radius = radius * 1.32f * pulse,
        style = Stroke(width = radius * 0.10f),
      )
    }
    WeatherSkin.COBALT_STUDIO -> {
      drawCircle(
        color = secondaryAccent.copy(alpha = 0.45f),
        center = center,
        radius = radius * 1.24f,
        style = Stroke(width = 2.2f, pathEffect = dashEffect),
      )
    }
  }
}

private fun DrawScope.drawPartlyCloudySunOrb(
  sunCenter: Offset,
  sunRad: Float,
  rayRotation: Float,
  sunCore: Color,
  sunMid: Color,
  sunEdge: Color,
  cloudDeep: Color,
  lightX: Float,
  lightY: Float,
  skin: WeatherSkin,
  accent: Color,
  secondaryAccent: Color,
  surfaceBg: Color,
  dashEffect: PathEffect,
) {
  if (skin == WeatherSkin.MATCHA_MIST) {
    // Soft botanical petal halo behind warm sun orb
    rotate(degrees = rayRotation, pivot = sunCenter) {
      val petalCount = 8
      for (i in 0 until petalCount) {
        val ang = (i * (360f / petalCount)) * (PI / 180.0)
        val px = sunCenter.x + (cos(ang) * sunRad * 0.90f).toFloat()
        val py = sunCenter.y + (sin(ang) * sunRad * 0.90f).toFloat()
        drawCircle(
          color = sunMid.copy(alpha = 0.30f),
          center = Offset(px, py),
          radius = sunRad * 0.38f,
        )
      }
    }
  }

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

  when (skin) {
    WeatherSkin.MIDNIGHT_ARCADE -> {
      // Synthwave scan cuts + cyan orbit ring
      for (stripe in 0..2) {
        val sy = sunCenter.y + sunRad * (0.18f + stripe * 0.24f)
        val halfW = sunRad * (0.86f - stripe * 0.14f)
        drawLine(
          color = surfaceBg.copy(alpha = 0.88f),
          start = Offset(sunCenter.x - halfW, sy),
          end = Offset(sunCenter.x + halfW, sy),
          strokeWidth = sunRad * (0.06f + stripe * 0.025f),
        )
      }
      drawCircle(
        color = accent.copy(alpha = 0.72f),
        center = sunCenter,
        radius = sunRad * 1.12f,
        style = Stroke(width = 3.2f),
      )
    }

    WeatherSkin.COBALT_STUDIO -> {
      drawCircle(
        color = secondaryAccent.copy(alpha = 0.72f),
        center = sunCenter,
        radius = sunRad * 1.16f,
        style = Stroke(width = 2.6f, pathEffect = dashEffect),
      )
    }

    WeatherSkin.SUNLIT_CLAY,
    WeatherSkin.MATCHA_MIST -> {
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
    }
  }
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
  skin: WeatherSkin = WeatherSkin.SUNLIT_CLAY,
  accent: Color = rimColor,
  secondaryAccent: Color = rimColor,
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

  spheres.forEachIndexed { idx, s ->
    val pos = Offset(center.x + scale * s.dx, center.y + scale * s.dy)
    val rad = scale * s.r

    if (skin == WeatherSkin.MIDNIGHT_ARCADE) {
      drawCircle(
        color = accent.copy(alpha = 0.20f),
        center = pos,
        radius = rad + 4f,
      )
    }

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
      val effectiveRimColor =
        when (skin) {
          WeatherSkin.MIDNIGHT_ARCADE -> accent
          WeatherSkin.MATCHA_MIST -> Color(0xFFF3F8E4)
          WeatherSkin.COBALT_STUDIO -> secondaryAccent
          WeatherSkin.SUNLIT_CLAY -> rimColor
        }
      val effectiveRimSweep =
        when (skin) {
          WeatherSkin.MIDNIGHT_ARCADE -> 125f
          WeatherSkin.MATCHA_MIST -> 98f
          WeatherSkin.COBALT_STUDIO -> 360f
          WeatherSkin.SUNLIT_CLAY -> 72f
        }
      val effectiveRimAlpha =
        when (skin) {
          WeatherSkin.MIDNIGHT_ARCADE -> 0.78f
          WeatherSkin.MATCHA_MIST -> (rimAlpha + 0.16f).coerceIn(0.28f, 0.92f)
          WeatherSkin.COBALT_STUDIO -> 0.38f
          WeatherSkin.SUNLIT_CLAY -> rimAlpha.coerceIn(0.15f, 0.90f)
        }
      drawArc(
        color = effectiveRimColor.copy(alpha = effectiveRimAlpha),
        startAngle = if (skin == WeatherSkin.COBALT_STUDIO) 0f else rimStartAngle,
        sweepAngle = effectiveRimSweep,
        useCenter = false,
        topLeft = Offset(pos.x - rad + 2f, pos.y - rad + 2f),
        size = Size((rad - 2f) * 2f, (rad - 2f) * 2f),
        style =
          Stroke(
            width =
              when (skin) {
                WeatherSkin.COBALT_STUDIO -> 2.2f
                WeatherSkin.MATCHA_MIST -> rad * 0.10f
                else -> rad * 0.08f
              },
            cap = StrokeCap.Round,
          ),
      )

      // Drafted sphere-center architectural pin for Cobalt Studio clouds
      if (skin == WeatherSkin.COBALT_STUDIO && idx % 2 == 1) {
        drawCircle(
          color = secondaryAccent.copy(alpha = 0.55f),
          center = pos,
          radius = 3.2f,
        )
      }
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
  skin: WeatherSkin = WeatherSkin.SUNLIT_CLAY,
  accent: Color = rimColor,
  secondaryAccent: Color = rimColor,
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
          colors =
            listOf(
              if (skin == WeatherSkin.MIDNIGHT_ARCADE) accent.copy(alpha = 0.82f)
              else rimColor.copy(alpha = 0.72f),
              orbColor,
              orbShadow,
            ),
          center = Offset(pos.x + lightX * rad * 0.40f, pos.y + lightY * rad * 0.35f),
          radius = rad * 1.45f,
        ),
      center = pos,
      radius = rad,
    )
    when (skin) {
      WeatherSkin.MIDNIGHT_ARCADE ->
        drawCircle(
          color = accent.copy(alpha = 0.70f),
          center = pos,
          radius = rad + 1.5f,
          style = Stroke(width = 2.0f),
        )
      WeatherSkin.COBALT_STUDIO -> {
        drawCircle(
          color = secondaryAccent.copy(alpha = 0.60f),
          center = pos,
          radius = rad,
          style = Stroke(width = 1.8f),
        )
        drawCircle(color = secondaryAccent.copy(alpha = 0.65f), center = pos, radius = 2.6f)
      }
      WeatherSkin.MATCHA_MIST ->
        drawCircle(
          color = Color(0xFFF3F8E4).copy(alpha = 0.42f),
          center = Offset(pos.x - rad * 0.28f, pos.y - rad * 0.28f),
          radius = rad * 0.24f,
        )
      WeatherSkin.SUNLIT_CLAY -> Unit
    }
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
  skin: WeatherSkin = WeatherSkin.SUNLIT_CLAY,
  accent: Color = sunMid,
  secondaryAccent: Color = sunCore,
  surfaceBg: Color = Color.Black,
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

  when (skin) {
    WeatherSkin.SUNLIT_CLAY -> {
      rotate(degrees = rayRotation, pivot = center) {
        val rayCount = 10
        for (i in 0 until rayCount) {
          val angle = (i * (360f / rayCount)) * (PI / 180.0)
          val inner = radius * 1.16f
          val outer = radius * 1.38f
          drawLine(
            color = sunMid.copy(alpha = 0.75f),
            start = Offset(center.x + (cos(angle) * inner).toFloat(), center.y + (sin(angle) * inner).toFloat()),
            end = Offset(center.x + (cos(angle) * outer).toFloat(), center.y + (sin(angle) * outer).toFloat()),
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

    WeatherSkin.MIDNIGHT_ARCADE -> {
      // Synthwave outer cyan reticle + sliced outrun sun disc
      rotate(degrees = -rayRotation * 0.6f, pivot = center) {
        drawArc(
          color = accent.copy(alpha = 0.85f),
          startAngle = 20f,
          sweepAngle = 140f,
          useCenter = false,
          topLeft = Offset(center.x - radius * 1.28f, center.y - radius * 1.28f),
          size = Size(radius * 2.56f, radius * 2.56f),
          style = Stroke(width = 3.5f, cap = StrokeCap.Round),
        )
        drawArc(
          color = secondaryAccent.copy(alpha = 0.75f),
          startAngle = 200f,
          sweepAngle = 140f,
          useCenter = false,
          topLeft = Offset(center.x - radius * 1.28f, center.y - radius * 1.28f),
          size = Size(radius * 2.56f, radius * 2.56f),
          style = Stroke(width = 3.5f, cap = StrokeCap.Round),
        )
      }
      drawCircle(
        brush =
          Brush.verticalGradient(
            colors = listOf(sunCore, sunMid, sunEdge),
            startY = center.y - radius,
            endY = center.y + radius,
          ),
        center = center,
        radius = radius,
      )
      // Synthwave horizontal cutouts on lower half
      for (slice in 0..3) {
        val sy = center.y + radius * (0.14f + slice * 0.21f)
        val halfSpan = radius * (0.94f - slice * 0.15f)
        drawLine(
          color = surfaceBg.copy(alpha = 0.90f),
          start = Offset(center.x - halfSpan, sy),
          end = Offset(center.x + halfSpan, sy),
          strokeWidth = radius * (0.048f + slice * 0.022f),
        )
      }
    }

    WeatherSkin.MATCHA_MIST -> {
      // Soft overlapping botanical scallop petals behind warm cream-core sun
      rotate(degrees = rayRotation, pivot = center) {
        val petalCount = 8
        for (i in 0 until petalCount) {
          val angle = (i * (360f / petalCount)) * (PI / 180.0)
          val px = center.x + (cos(angle) * radius * 0.86f).toFloat()
          val py = center.y + (sin(angle) * radius * 0.86f).toFloat()
          drawCircle(
            color = sunMid.copy(alpha = 0.36f),
            center = Offset(px, py),
            radius = radius * 0.42f,
          )
        }
      }
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(Color(0xFFFAFDF2), sunCore, sunMid),
            center = Offset(center.x + lightX * radius * 0.28f, center.y + lightY * radius * 0.28f),
            radius = radius * 1.35f,
          ),
        center = center,
        radius = radius,
      )
    }

    WeatherSkin.COBALT_STUDIO -> {
      // Precision architectural degree dial + coral-flare studio sphere
      rotate(degrees = rayRotation * 0.45f, pivot = center) {
        drawCircle(
          color = secondaryAccent.copy(alpha = 0.70f),
          center = center,
          radius = radius * 1.24f,
          style = Stroke(width = 2.4f),
        )
        for (i in 0 until 12) {
          val angle = (i * 30.0) * (PI / 180.0)
          val inner = radius * 1.24f
          val outer = radius * (if (i % 3 == 0) 1.44f else 1.34f)
          drawLine(
            color = secondaryAccent.copy(alpha = if (i % 3 == 0) 0.9f else 0.55f),
            start = Offset(center.x + (cos(angle) * inner).toFloat(), center.y + (sin(angle) * inner).toFloat()),
            end = Offset(center.x + (cos(angle) * outer).toFloat(), center.y + (sin(angle) * outer).toFloat()),
            strokeWidth = if (i % 3 == 0) 3.4f else 2.0f,
            cap = StrokeCap.Round,
          )
        }
      }
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(sunCore, sunMid, sunEdge),
            center = Offset(center.x + lightX * radius * 0.28f, center.y + lightY * radius * 0.28f),
            radius = radius * 1.4f,
          ),
        center = center,
        radius = radius,
      )
      drawCircle(
        color = Color.White.copy(alpha = 0.55f),
        center = center,
        radius = radius * 0.94f,
        style = Stroke(width = 2.0f),
      )
    }
  }
}

private fun DrawScope.drawStarfield(
  phase: Float,
  tilt: Offset,
  starColor: Color,
  visibility: Float = 1f,
  skin: WeatherSkin = WeatherSkin.SUNLIT_CLAY,
  accent: Color = starColor,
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
    val c = Offset(cx + pos.x * spread + tilt.x * 0.6f, cy + pos.y * spread + tilt.y * 0.6f)
    val alpha = (twinkle * 0.68f * visibility).coerceIn(0f, 1f)
    when (skin) {
      WeatherSkin.MIDNIGHT_ARCADE,
      WeatherSkin.COBALT_STUDIO -> {
        val tint = if (skin == WeatherSkin.MIDNIGHT_ARCADE && idx % 2 == 0) accent else starColor
        val arm = r * 2.2f
        drawLine(
          color = tint.copy(alpha = alpha),
          start = Offset(c.x - arm, c.y),
          end = Offset(c.x + arm, c.y),
          strokeWidth = 1.8f,
          cap = StrokeCap.Round,
        )
        drawLine(
          color = tint.copy(alpha = alpha),
          start = Offset(c.x, c.y - arm),
          end = Offset(c.x, c.y + arm),
          strokeWidth = 1.8f,
          cap = StrokeCap.Round,
        )
      }
      WeatherSkin.MATCHA_MIST -> {
        drawCircle(
          color = Color(0xFFEAF6CE).copy(alpha = alpha),
          center = c,
          radius = r * 1.25f,
        )
      }
      WeatherSkin.SUNLIT_CLAY -> {
        drawCircle(
          color = starColor.copy(alpha = alpha),
          center = c,
          radius = r,
        )
      }
    }
  }
}

private fun DrawScope.drawLightningBolt(
  topCenter: Offset,
  scale: Float,
  boltColor: Color,
  flashAlpha: Float,
  boltPath: Path,
) {
  boltPath.reset()
  boltPath.moveTo(topCenter.x + scale * 0.06f, topCenter.y)
  boltPath.lineTo(topCenter.x - scale * 0.22f, topCenter.y + scale * 0.48f)
  boltPath.lineTo(topCenter.x + scale * 0.04f, topCenter.y + scale * 0.48f)
  boltPath.lineTo(topCenter.x - scale * 0.16f, topCenter.y + scale * 0.98f)
  boltPath.lineTo(topCenter.x + scale * 0.28f, topCenter.y + scale * 0.34f)
  boltPath.lineTo(topCenter.x + scale * 0.02f, topCenter.y + scale * 0.34f)
  boltPath.close()
  drawPath(path = boltPath, color = boltColor.copy(alpha = flashAlpha))
}
