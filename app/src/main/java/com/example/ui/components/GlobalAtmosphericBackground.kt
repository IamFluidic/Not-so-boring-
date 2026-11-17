package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition
import com.example.ui.theme.AtmosphereLighting
import com.example.ui.theme.SkyPopTheme
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure deterministic atmosphere math for the global animated weather background layer.
 * Extracted for predictable frame rendering and unit testing.
 */
internal object AtmosphericBackdropMath {
  private const val LIGHTNING_CYCLE_SECONDS = 12.6f

  fun cloudLayerOpacity(condition: WeatherCondition, cloudCoverPct: Int): Float {
    val cover = (cloudCoverPct / 100f).coerceIn(0f, 1f)
    return when (condition) {
      WeatherCondition.CLEAR -> if (cloudCoverPct <= 12) 0f else (cover - 0.12f) * 0.16f
      WeatherCondition.PARTLY_CLOUDY -> 0.17f + cover * 0.10f
      WeatherCondition.OVERCAST -> 0.25f + cover * 0.08f
      WeatherCondition.FOG -> 0.24f + cover * 0.06f
      WeatherCondition.DRIZZLE -> 0.22f + cover * 0.07f
      WeatherCondition.RAIN -> 0.25f + cover * 0.08f
      WeatherCondition.HEAVY_RAIN -> 0.28f + cover * 0.07f
      WeatherCondition.SNOW -> 0.22f + cover * 0.07f
      WeatherCondition.THUNDERSTORM -> 0.30f + cover * 0.07f
    }.coerceIn(0f, 0.38f)
  }

  fun cloudDriftSpeedFactor(windSpeedKmh: Double): Float {
    val normalized = (windSpeedKmh.toFloat() / 36f).coerceIn(0f, 1.8f)
    return 0.65f + normalized * 0.85f
  }

  fun mistOpacity(condition: WeatherCondition, hazeDensity: Float): Float {
    val base =
      when (condition) {
        WeatherCondition.FOG -> 0.28f
        WeatherCondition.DRIZZLE -> 0.15f
        WeatherCondition.OVERCAST -> 0.14f
        WeatherCondition.RAIN -> 0.16f
        WeatherCondition.HEAVY_RAIN -> 0.19f
        WeatherCondition.THUNDERSTORM -> 0.17f
        WeatherCondition.SNOW -> 0.18f
        WeatherCondition.PARTLY_CLOUDY -> 0.06f
        WeatherCondition.CLEAR -> 0f
      }
    return (base * (0.7f + hazeDensity * 0.55f)).coerceIn(0f, 0.32f)
  }

  fun stormPresenceTarget(condition: WeatherCondition): Float =
    when (condition) {
      WeatherCondition.THUNDERSTORM -> 1.0f
      WeatherCondition.HEAVY_RAIN -> 0.22f
      else -> 0f
    }

  /**
   * Computes subtle irregular distant sheet-lightning double-flicker pulses across a 12.6s loop.
   * Returns 0f during calm gaps and up to 1f at flash peaks.
   */
  fun lightningFlashEnvelope(timeSeconds: Float): Float {
    val t = ((timeSeconds % LIGHTNING_CYCLE_SECONDS) + LIGHTNING_CYCLE_SECONDS) % LIGHTNING_CYCLE_SECONDS
    val clusterA =
      pulseEnvelope(t, peakTime = 1.65f, rise = 0.05f, decay = 0.26f) * 1.00f +
        pulseEnvelope(t, peakTime = 1.93f, rise = 0.03f, decay = 0.19f) * 0.58f
    val clusterB =
      pulseEnvelope(t, peakTime = 6.85f, rise = 0.04f, decay = 0.25f) * 0.86f +
        pulseEnvelope(t, peakTime = 7.11f, rise = 0.04f, decay = 0.21f) * 0.44f
    val clusterC =
      pulseEnvelope(t, peakTime = 10.25f, rise = 0.04f, decay = 0.20f) * 0.64f
    return maxOf(clusterA, clusterB, clusterC).coerceIn(0f, 1f)
  }

  /**
   * Returns normalized (x, y) distant horizon cloud anchor for whichever flash cluster is active.
   */
  fun lightningStrikeAnchor(timeSeconds: Float): Pair<Float, Float> {
    val t = ((timeSeconds % LIGHTNING_CYCLE_SECONDS) + LIGHTNING_CYCLE_SECONDS) % LIGHTNING_CYCLE_SECONDS
    return when {
      t < 4.5f -> 0.22f to 0.20f
      t < 9.0f -> 0.79f to 0.17f
      else -> 0.48f to 0.23f
    }
  }

  private fun pulseEnvelope(t: Float, peakTime: Float, rise: Float, decay: Float): Float {
    val dt = t - peakTime
    return when {
      dt < -rise || dt > decay -> 0f
      dt < 0f -> ((dt + rise) / rise).coerceIn(0f, 1f)
      else -> {
        val rem = (1f - dt / decay).coerceIn(0f, 1f)
        rem * rem
      }
    }
  }

  /**
   * Subtle full-layer atmospheric color tint filter tuned per weather condition and day/night phase
   * (e.g. cold glacial blue for snow, warm sunlit amber for clear sunny days, slate/indigo for storms).
   */
  fun conditionTintFilter(
    condition: WeatherCondition,
    isDay: Boolean,
    timeOfDay: TimeOfDayPhase,
  ): Color {
    val isNightOrDusk = !isDay || timeOfDay == TimeOfDayPhase.NIGHT || timeOfDay == TimeOfDayPhase.DUSK
    return when (condition) {
      WeatherCondition.CLEAR ->
        when {
          isNightOrDusk -> Color(0xFF3E56A8).copy(alpha = 0.09f)
          timeOfDay == TimeOfDayPhase.DAWN || timeOfDay == TimeOfDayPhase.GOLDEN_HOUR ->
            Color(0xFFFFA73B).copy(alpha = 0.15f)
          else -> Color(0xFFFFB74D).copy(alpha = 0.13f)
        }
      WeatherCondition.PARTLY_CLOUDY ->
        if (isNightOrDusk) Color(0xFF475B8E).copy(alpha = 0.09f)
        else Color(0xFFFFC978).copy(alpha = 0.09f)
      WeatherCondition.OVERCAST ->
        Color(0xFF7D8FA8).copy(alpha = if (isNightOrDusk) 0.08f else 0.11f)
      WeatherCondition.FOG ->
        Color(0xFF9FB8C4).copy(alpha = if (isNightOrDusk) 0.09f else 0.12f)
      WeatherCondition.DRIZZLE ->
        Color(0xFF5E93C2).copy(alpha = if (isNightOrDusk) 0.09f else 0.11f)
      WeatherCondition.RAIN ->
        Color(0xFF3C82D6).copy(alpha = if (isNightOrDusk) 0.11f else 0.13f)
      WeatherCondition.HEAVY_RAIN ->
        Color(0xFF2B62B5).copy(alpha = if (isNightOrDusk) 0.12f else 0.15f)
      WeatherCondition.SNOW ->
        if (isNightOrDusk) Color(0xFF5CA8FF).copy(alpha = 0.12f)
        else Color(0xFF7EC8FF).copy(alpha = 0.14f)
      WeatherCondition.THUNDERSTORM ->
        Color(0xFF5A49B8).copy(alpha = if (isNightOrDusk) 0.13f else 0.15f)
    }
  }
}

@Immutable
private data class CloudDeckSpec(
  val baseX: Float,
  val baseY: Float,
  val widthFactor: Float,
  val heightFactor: Float,
  val speedScale: Float,
  val bobFreq: Float,
  val bobPhase: Float,
  val lobeShift: Float,
)

@Immutable
private data class MistBandSpec(
  val baseY: Float,
  val speedScale: Float,
  val phase: Float,
  val thicknessFactor: Float,
)

@Immutable
private data class SkyStarSpec(
  val x: Float,
  val y: Float,
  val radiusPx: Float,
  val twinkleSpeed: Float,
  val phase: Float,
)

@Immutable
private data class VirgaStreakSpec(
  val baseX: Float,
  val baseY: Float,
  val lengthFactor: Float,
  val speedScale: Float,
  val alphaScale: Float,
)

private class AtmosphericBackdropScratch {
  val distantBoltPath = Path()
  val secondaryBoltPath = Path()

  val backCloudSpecs: List<CloudDeckSpec> =
    listOf(
      CloudDeckSpec(0.10f, 0.13f, 0.56f, 0.12f, 0.011f, 0.35f, 0.2f, 0.16f),
      CloudDeckSpec(0.58f, 0.22f, 0.64f, 0.14f, 0.009f, 0.28f, 1.7f, -0.14f),
      CloudDeckSpec(1.06f, 0.16f, 0.52f, 0.11f, 0.013f, 0.31f, 3.1f, 0.12f),
      CloudDeckSpec(0.32f, 0.38f, 0.68f, 0.15f, 0.008f, 0.24f, 4.4f, -0.18f),
      CloudDeckSpec(0.84f, 0.50f, 0.62f, 0.14f, 0.010f, 0.27f, 5.5f, 0.15f),
    )

  val midCloudSpecs: List<CloudDeckSpec> =
    listOf(
      CloudDeckSpec(0.05f, 0.28f, 0.48f, 0.10f, 0.020f, 0.44f, 0.9f, -0.14f),
      CloudDeckSpec(0.46f, 0.14f, 0.44f, 0.095f, 0.023f, 0.48f, 2.3f, 0.17f),
      CloudDeckSpec(0.92f, 0.32f, 0.52f, 0.11f, 0.018f, 0.39f, 3.8f, -0.11f),
      CloudDeckSpec(0.24f, 0.68f, 0.58f, 0.13f, 0.015f, 0.33f, 5.1f, 0.14f),
      CloudDeckSpec(0.76f, 0.78f, 0.54f, 0.12f, 0.017f, 0.36f, 1.4f, -0.16f),
    )

  val mistBandSpecs: List<MistBandSpec> =
    listOf(
      MistBandSpec(0.28f, 0.016f, 0.0f, 0.22f),
      MistBandSpec(0.46f, -0.012f, 1.8f, 0.26f),
      MistBandSpec(0.66f, 0.019f, 3.4f, 0.24f),
      MistBandSpec(0.84f, -0.014f, 4.9f, 0.28f),
    )

  val starSpecs: List<SkyStarSpec> =
    List(24) { idx ->
      val rng = Random(idx * 4999 + 37)
      SkyStarSpec(
        x = 0.04f + rng.nextFloat() * 0.92f,
        y = 0.03f + rng.nextFloat() * 0.40f,
        radiusPx = 1.4f + rng.nextFloat() * 2.1f,
        twinkleSpeed = 0.7f + rng.nextFloat() * 1.4f,
        phase = rng.nextFloat() * (2f * PI).toFloat(),
      )
    }

  val virgaSpecs: List<VirgaStreakSpec> =
    List(14) { idx ->
      val rng = Random(idx * 3571 + 91)
      VirgaStreakSpec(
        baseX = rng.nextFloat(),
        baseY = rng.nextFloat(),
        lengthFactor = 0.09f + rng.nextFloat() * 0.12f,
        speedScale = 0.20f + rng.nextFloat() * 0.18f,
        alphaScale = 0.55f + rng.nextFloat() * 0.45f,
      )
    }
}

/**
 * Full-screen global atmospheric sky backdrop behind headers, pagers, dioramas, and glass panels.
 * Subtly renders multi-depth shifting cloud decks, undulating fog/mist veils, distant storm sheet
 * lightning & horizon bolts, nocturnal stars, and daytime sunbeams at a battery-friendly ~30fps
 * draw-only tick cadence with zero per-frame allocations.
 */
@Composable
fun GlobalAtmosphericBackground(
  condition: WeatherCondition,
  isDay: Boolean,
  windSpeedKmh: Double,
  cloudCoverPct: Int,
  atmosphere: AtmosphereLighting = SkyPopTheme.atmosphere,
  isPaused: Boolean = false,
  modifier: Modifier = Modifier,
) {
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

  val isAnimating = isLifecycleStarted && !isPaused
  val scratch = remember { AtmosphericBackdropScratch() }

  val animCloudOpacity by
    animateFloatAsState(
      targetValue = AtmosphericBackdropMath.cloudLayerOpacity(condition, cloudCoverPct),
      animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
      label = "global_cloud_opacity",
    )
  val animMistOpacity by
    animateFloatAsState(
      targetValue = AtmosphericBackdropMath.mistOpacity(condition, atmosphere.hazeDensity),
      animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
      label = "global_mist_opacity",
    )
  val animStormPresence by
    animateFloatAsState(
      targetValue = AtmosphericBackdropMath.stormPresenceTarget(condition),
      animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
      label = "global_storm_presence",
    )
  val animStarVisibility by
    animateFloatAsState(
      targetValue = atmosphere.starVisibility,
      animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
      label = "global_star_visibility",
    )
  val animSunbeamVisibility by
    animateFloatAsState(
      targetValue =
        if (isDay && (condition == WeatherCondition.CLEAR || condition == WeatherCondition.PARTLY_CLOUDY)) {
          if (condition == WeatherCondition.CLEAR) 1f else 0.55f
        } else {
          0f
        },
      animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
      label = "global_sunbeam_visibility",
    )
  val animVirgaPresence by
    animateFloatAsState(
      targetValue =
        when (condition) {
          WeatherCondition.HEAVY_RAIN, WeatherCondition.THUNDERSTORM -> 1f
          WeatherCondition.RAIN -> 0.72f
          WeatherCondition.DRIZZLE -> 0.42f
          WeatherCondition.SNOW -> 0.50f
          else -> 0f
        },
      animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
      label = "global_virga_presence",
    )
  val animConditionTint by
    animateColorAsState(
      targetValue =
        AtmosphericBackdropMath.conditionTintFilter(
          condition = condition,
          isDay = isDay,
          timeOfDay = atmosphere.timeOfDay,
        ),
      animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
      label = "global_condition_tint",
    )

  // Continuous time + wind-integrated drift phase, read strictly inside Canvas DrawScope to avoid recomposition
  var animTimeSeconds by remember { mutableFloatStateOf(0f) }
  var cloudDriftPhase by remember { mutableFloatStateOf(0f) }

  LaunchedEffect(isAnimating, windSpeedKmh) {
    if (!isAnimating) return@LaunchedEffect
    val speedFactor = AtmosphericBackdropMath.cloudDriftSpeedFactor(windSpeedKmh)
    val minStepNanos = 16_000_000L // ~60fps for ultra-fluid cloud, sunbeam, and star motion
    var lastNanos = 0L
    while (isActive) {
      withFrameNanos { frameNanos ->
        if (lastNanos == 0L) {
          lastNanos = frameNanos
        } else {
          val elapsed = frameNanos - lastNanos
          if (elapsed >= minStepNanos) {
            val dt = (elapsed / 1_000_000_000f).coerceIn(0.001f, 0.1f)
            animTimeSeconds += dt
            cloudDriftPhase += dt * speedFactor
            lastNanos = frameNanos
          }
        }
      }
    }
  }

  val isSnowCondition = condition == WeatherCondition.SNOW

  Canvas(modifier = modifier) {
    val time = animTimeSeconds
    val drift = cloudDriftPhase
    val stormFlash =
      if (animStormPresence > 0.01f) {
        AtmosphericBackdropMath.lightningFlashEnvelope(time) * animStormPresence
      } else {
        0f
      }

    // 1. Base vertical sky gradient
    drawRect(
      brush =
        Brush.verticalGradient(
          0.0f to atmosphere.backdropTop,
          0.48f to atmosphere.backdropMid,
          1.0f to atmosphere.backdropBottom,
        )
    )

    // 2. Breathing ambient & horizon sky glow
    val breathX = sin(time * 0.22f) * size.width * 0.025f
    val breathY = cos(time * 0.17f) * size.height * 0.015f
    val glowCenter =
      Offset(
        x = size.width * atmosphere.ambientGlowCenterX + breathX,
        y = size.height * atmosphere.ambientGlowCenterY + breathY,
      )
    val glowRadius = size.maxDimension * atmosphere.ambientGlowRadiusFactor
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(atmosphere.ambientGlowColor, Color.Transparent),
          center = glowCenter,
          radius = glowRadius,
        ),
      center = glowCenter,
      radius = glowRadius,
    )

    val horizonCenter = Offset(size.width * 0.5f - breathX * 0.6f, size.height * 0.42f)
    val horizonRadius = size.width * 0.95f
    val horizonPulseAlpha = (atmosphere.horizonGlowColor.alpha + stormFlash * 0.12f).coerceAtMost(0.85f)
    drawCircle(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              atmosphere.horizonGlowColor.copy(alpha = horizonPulseAlpha),
              Color.Transparent,
            ),
          center = horizonCenter,
          radius = horizonRadius,
        ),
      center = horizonCenter,
      radius = horizonRadius,
    )

    // 3. Distant nocturnal starfield
    if (animStarVisibility > 0.01f) {
      drawDistantStars(
        stars = scratch.starSpecs,
        time = time,
        visibility = animStarVisibility,
        tint = lerp(Color(0xFFF3F6FF), atmosphere.rimLightColor, 0.18f),
      )
    }

    // 4. Subtle daytime crepuscular sunbeams
    if (animSunbeamVisibility > 0.01f) {
      drawCrepuscularSunbeams(
        time = time,
        keyLightX = atmosphere.keyLightX,
        visibility = animSunbeamVisibility,
        beamColor = lerp(atmosphere.sunCoreColor, atmosphere.horizonGlowColor, 0.45f),
      )
    }

    // 5. Deep distant cloud deck + foreground atmospheric cloud bands
    if (animCloudOpacity > 0.005f) {
      drawShiftingCloudLayer(
        specs = scratch.backCloudSpecs,
        drift = drift,
        time = time,
        baseAlpha = animCloudOpacity * 0.78f,
        bodyColor = atmosphere.cloudShadowColor,
        highlightColor = atmosphere.cloudBodyColor,
      )
      drawShiftingCloudLayer(
        specs = scratch.midCloudSpecs,
        drift = drift * 1.18f,
        time = time + 1.3f,
        baseAlpha = animCloudOpacity,
        bodyColor = atmosphere.cloudBodyColor,
        highlightColor = atmosphere.cloudHighlightColor,
      )
    }

    // 6. Distant sheet lightning & faint horizon forked bolts inside storm cloud decks
    if (stormFlash > 0.01f) {
      val (anchorXFrac, anchorYFrac) = AtmosphericBackdropMath.lightningStrikeAnchor(time)
      drawDistantLightningFlash(
        anchor = Offset(size.width * anchorXFrac, size.height * anchorYFrac),
        flashIntensity = stormFlash,
        rimColor = atmosphere.rimLightColor,
        boltPath = scratch.distantBoltPath,
        branchPath = scratch.secondaryBoltPath,
      )
    }

    // 7. Distant rain virga / drifting snow curtain
    if (animVirgaPresence > 0.01f) {
      drawDistantVirgaCurtain(
        specs = scratch.virgaSpecs,
        time = time,
        windFactor = AtmosphericBackdropMath.cloudDriftSpeedFactor(windSpeedKmh),
        presence = animVirgaPresence,
        isSnow = isSnowCondition,
        tint = lerp(atmosphere.cloudHighlightColor, atmosphere.rimLightColor, 0.35f),
      )
    }

    // 8. Low-to-mid undulating fog & haze ribbons
    if (animMistOpacity > 0.005f) {
      drawDriftingMistRibbons(
        specs = scratch.mistBandSpecs,
        drift = drift,
        time = time,
        baseAlpha = animMistOpacity,
        mistColor = lerp(atmosphere.cloudHighlightColor, atmosphere.horizonGlowColor, 0.35f),
      )
    }

    // 9. Subtle condition-based full-background color tint filter (warm amber for sunny, cold blue for snow, etc.)
    if (animConditionTint.alpha > 0.004f) {
      drawConditionColorTintFilter(
        tintColor = animConditionTint,
        stormFlash = stormFlash,
      )
    }
  }
}

private fun DrawScope.drawDistantStars(
  stars: List<SkyStarSpec>,
  time: Float,
  visibility: Float,
  tint: Color,
) {
  val w = size.width
  val h = size.height
  for (i in stars.indices) {
    val s = stars[i]
    val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * sin(time * s.twinkleSpeed + s.phase))
    val alpha = (visibility * twinkle * 0.42f).coerceIn(0f, 0.55f)
    if (alpha > 0.015f) {
      drawCircle(
        color = tint.copy(alpha = alpha),
        radius = s.radiusPx,
        center = Offset(s.x * w, s.y * h),
      )
    }
  }
}

private fun DrawScope.drawCrepuscularSunbeams(
  time: Float,
  keyLightX: Float,
  visibility: Float,
  beamColor: Color,
) {
  val w = size.width
  val h = size.height
  val originX = w * (0.5f + keyLightX * 0.36f)
  val originY = h * 0.14f
  val driftShift = sin(time * 0.25f) * w * 0.06f

  // Radiant solar corona bloom around the upper sky sun position
  drawCircle(
    brush =
      Brush.radialGradient(
        colors =
          listOf(
            Color.White.copy(alpha = 0.22f * visibility),
            beamColor.copy(alpha = 0.18f * visibility),
            Color.Transparent,
          ),
        center = Offset(originX + driftShift * 0.35f, originY),
        radius = w * 0.65f,
      ),
    center = Offset(originX + driftShift * 0.35f, originY),
    radius = w * 0.65f,
  )

  // Soft angled crepuscular light shafts streaming down from the sun
  for (i in 0 until 4) {
    val sway = sin(time * (0.18f + i * 0.05f) + i * 1.4f) * w * 0.05f
    val targetX = w * (0.16f + i * 0.22f) + driftShift + sway
    val beamCenter = Offset((originX + targetX) * 0.5f, h * (0.24f + i * 0.065f))
    val radius = w * (0.50f + i * 0.07f)
    val alpha = (0.065f + 0.030f * sin(time * 0.4f + i)) * visibility
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(beamColor.copy(alpha = alpha), Color.Transparent),
          center = beamCenter,
          radius = radius,
        ),
      center = beamCenter,
      radius = radius,
    )
  }
}

private fun DrawScope.drawShiftingCloudLayer(
  specs: List<CloudDeckSpec>,
  drift: Float,
  time: Float,
  baseAlpha: Float,
  bodyColor: Color,
  highlightColor: Color,
) {
  val w = size.width
  val h = size.height
  val wrapSpan = 1.70f

  for (i in specs.indices) {
    val spec = specs[i]
    val raw = (spec.baseX + drift * spec.speedScale) % wrapSpan
    val normX = -0.35f + (if (raw < 0f) raw + wrapSpan else raw)
    val bobY = sin(time * spec.bobFreq + spec.bobPhase) * h * 0.012f
    val cx = normX * w
    val cy = spec.baseY * h + bobY
    val cloudW = spec.widthFactor * w
    val cloudH = spec.heightFactor * h

    // Soft primary cloud volume
    drawOval(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              bodyColor.copy(alpha = baseAlpha),
              bodyColor.copy(alpha = baseAlpha * 0.45f),
              Color.Transparent,
            ),
          center = Offset(cx, cy),
          radius = cloudW * 0.62f,
        ),
      topLeft = Offset(cx - cloudW * 0.5f, cy - cloudH * 0.5f),
      size = Size(cloudW, cloudH),
    )

    // Secondary offset billow with top rim highlight
    val subCx = cx + cloudW * spec.lobeShift
    val subCy = cy - cloudH * 0.24f
    val subW = cloudW * 0.68f
    val subH = cloudH * 0.78f
    drawOval(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              highlightColor.copy(alpha = baseAlpha * 0.78f),
              bodyColor.copy(alpha = baseAlpha * 0.30f),
              Color.Transparent,
            ),
          center = Offset(subCx, subCy),
          radius = subW * 0.58f,
        ),
      topLeft = Offset(subCx - subW * 0.5f, subCy - subH * 0.5f),
      size = Size(subW, subH),
    )
  }
}

private fun DrawScope.drawDistantLightningFlash(
  anchor: Offset,
  flashIntensity: Float,
  rimColor: Color,
  boltPath: Path,
  branchPath: Path,
) {
  val w = size.width
  val h = size.height
  val flashTint = lerp(Color(0xFFDCEBFF), rimColor, 0.32f)

  // Subtle global sky sheet wash so lightning atmospheric glow softly embraces the entire stage
  drawRect(
    brush =
      Brush.verticalGradient(
        0.0f to flashTint.copy(alpha = 0.09f * flashIntensity),
        0.55f to flashTint.copy(alpha = 0.045f * flashIntensity),
        1.0f to Color.Transparent,
      )
  )

  // Localized storm anvil cloud-base illumination bloom
  val bloomRadius = w * 0.68f
  drawCircle(
    brush =
      Brush.radialGradient(
        colors =
          listOf(
            Color.White.copy(alpha = 0.22f * flashIntensity),
            flashTint.copy(alpha = 0.14f * flashIntensity),
            Color.Transparent,
          ),
        center = anchor,
        radius = bloomRadius,
      ),
    center = anchor,
    radius = bloomRadius,
  )

  // Faint, softened distant horizon bolt tucked behind the cloud layer
  val boltTopY = (anchor.y - h * 0.09f).coerceAtLeast(h * 0.03f)
  val boltHeight = h * 0.16f
  val dirSign = if (anchor.x > w * 0.5f) -1f else 1f

  boltPath.reset()
  boltPath.moveTo(anchor.x, boltTopY)
  boltPath.lineTo(anchor.x + dirSign * w * 0.024f, boltTopY + boltHeight * 0.28f)
  boltPath.lineTo(anchor.x - dirSign * w * 0.015f, boltTopY + boltHeight * 0.52f)
  boltPath.lineTo(anchor.x + dirSign * w * 0.028f, boltTopY + boltHeight * 0.78f)
  boltPath.lineTo(anchor.x + dirSign * w * 0.008f, boltTopY + boltHeight)

  branchPath.reset()
  val branchStartX = anchor.x - dirSign * w * 0.015f
  val branchStartY = boltTopY + boltHeight * 0.52f
  branchPath.moveTo(branchStartX, branchStartY)
  branchPath.lineTo(branchStartX - dirSign * w * 0.034f, branchStartY + boltHeight * 0.19f)
  branchPath.lineTo(branchStartX - dirSign * w * 0.022f, branchStartY + boltHeight * 0.34f)

  val outerGlowStroke = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
  val coreStroke = Stroke(width = 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)

  drawPath(
    path = boltPath,
    color = flashTint.copy(alpha = 0.11f * flashIntensity),
    style = outerGlowStroke,
  )
  drawPath(
    path = branchPath,
    color = flashTint.copy(alpha = 0.08f * flashIntensity),
    style = outerGlowStroke,
  )
  drawPath(
    path = boltPath,
    color = Color.White.copy(alpha = 0.30f * flashIntensity),
    style = coreStroke,
  )
  drawPath(
    path = branchPath,
    color = Color.White.copy(alpha = 0.20f * flashIntensity),
    style = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round),
  )
}

private fun DrawScope.drawDistantVirgaCurtain(
  specs: List<VirgaStreakSpec>,
  time: Float,
  windFactor: Float,
  presence: Float,
  isSnow: Boolean,
  tint: Color,
) {
  val w = size.width
  val h = size.height
  val slant = if (isSnow) w * 0.045f * windFactor else w * 0.024f * windFactor
  val fallSpeed = if (isSnow) 0.055f else 0.28f

  for (i in specs.indices) {
    val s = specs[i]
    val progressY = (s.baseY + time * s.speedScale * fallSpeed) % 1.15f
    val x = ((s.baseX + time * 0.015f * windFactor + sin(time + i) * if (isSnow) 0.02f else 0f) % 1.0f) * w
    val y = (progressY - 0.1f) * h
    val len = s.lengthFactor * h * (if (isSnow) 0.45f else 1f)
    val alpha = (if (isSnow) 0.07f else 0.055f) * presence * s.alphaScale

    drawLine(
      color = tint.copy(alpha = alpha),
      start = Offset(x, y),
      end = Offset(x - slant, y + len),
      strokeWidth = if (isSnow) 3.5f else 1.8f,
      cap = StrokeCap.Round,
    )
  }
}

private fun DrawScope.drawDriftingMistRibbons(
  specs: List<MistBandSpec>,
  drift: Float,
  time: Float,
  baseAlpha: Float,
  mistColor: Color,
) {
  val w = size.width
  val h = size.height
  for (i in specs.indices) {
    val band = specs[i]
    val shiftX = sin(drift * band.speedScale * 8f + band.phase) * w * 0.16f
    val y = band.baseY * h + cos(time * 0.35f + band.phase) * h * 0.015f
    val center = Offset(w * 0.5f + shiftX, y)
    val bandW = w * 1.35f
    val bandH = h * band.thicknessFactor
    drawOval(
      brush =
        Brush.radialGradient(
          colors =
            listOf(
              mistColor.copy(alpha = baseAlpha * 0.72f),
              mistColor.copy(alpha = baseAlpha * 0.25f),
              Color.Transparent,
            ),
          center = center,
          radius = bandW * 0.48f,
        ),
      topLeft = Offset(center.x - bandW * 0.5f, center.y - bandH * 0.5f),
      size = Size(bandW, bandH),
    )
  }
}

private fun DrawScope.drawConditionColorTintFilter(
  tintColor: Color,
  stormFlash: Float,
) {
  val baseAlpha = (tintColor.alpha + stormFlash * 0.03f).coerceIn(0f, 0.22f)
  drawRect(
    brush =
      Brush.verticalGradient(
        0.0f to tintColor.copy(alpha = baseAlpha),
        0.50f to tintColor.copy(alpha = baseAlpha * 0.85f),
        1.0f to tintColor.copy(alpha = (baseAlpha * 1.15f).coerceAtMost(0.24f)),
      )
  )
}
