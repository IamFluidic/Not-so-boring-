package com.example.ui.components

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.data.model.WeatherCondition
import com.example.ui.theme.AtmosphereLighting
import com.example.ui.theme.SkyPopColors
import com.example.ui.theme.WeatherSkin
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Physical particle & splash-ripple pool for interactive 3D weather dioramas.
 * Positions are normalized to [0f, 1f] stage coordinates for zero-allocation physics ticks.
 */
@Stable
class DioramaParticleSimulation(
  private val maxParticles: Int = 34,
  private val maxRipples: Int = 10,
) {
  internal data class Particle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    val depth: Float, // [0.40f..1.0f] parallax multiplier
    val sizeScale: Float, // [0.65f..1.45f]
    var wobblePhase: Float,
    val wobbleFreq: Float,
    val baseAlpha: Float,
  )

  private data class SplashRipple(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var age: Float = 0f,
    var duration: Float = 0.42f,
    var maxRadiusScale: Float = 1f,
  )

  private val rng = Random(42_917)
  internal val particles: Array<Particle> =
    Array(maxParticles) { idx ->
      val seeded = Random(idx * 7919 + 131)
      Particle(
        x = seeded.nextFloat(),
        y = seeded.nextFloat(),
        vx = 0f,
        vy = 0.2f + seeded.nextFloat() * 0.25f,
        depth = 0.40f + seeded.nextFloat() * 0.60f,
        sizeScale = 0.65f + seeded.nextFloat() * 0.80f,
        wobblePhase = seeded.nextFloat() * (2f * PI).toFloat(),
        wobbleFreq = 1.6f + seeded.nextFloat() * 2.2f,
        baseAlpha = 0.42f + seeded.nextFloat() * 0.48f,
      )
    }

  private val ripples = Array(maxRipples) { SplashRipple() }
  private var rippleCursor = 0
  private var gustImpulse = 0f

  /** Read exclusively inside Canvas DrawScope so frame ticks trigger draw invalidation without recomposition. */
  var frameVersion by mutableLongStateOf(0L)
    private set

  fun triggerGustImpulse() {
    gustImpulse = 1f
  }

  fun activeCountFor(condition: WeatherCondition): Int {
    return when (condition) {
      WeatherCondition.CLEAR,
      WeatherCondition.PARTLY_CLOUDY -> 12
      WeatherCondition.OVERCAST,
      WeatherCondition.FOG -> 16
      WeatherCondition.DRIZZLE -> 14
      WeatherCondition.RAIN -> 24
      WeatherCondition.HEAVY_RAIN,
      WeatherCondition.THUNDERSTORM -> 32
      WeatherCondition.SNOW -> 26
    }.coerceAtMost(maxParticles)
  }

  fun step(
    dtSeconds: Float,
    condition: WeatherCondition,
    windSpeedKmh: Double,
    tiltX: Float,
    tiltY: Float,
    gravityDownFactor: Float,
  ) {
    val dt = dtSeconds.coerceIn(0.001f, 0.05f)
    val count = activeCountFor(condition)
    val normalizedWind = ((windSpeedKmh.toFloat() - 8f) / 38f).coerceIn(-0.15f, 0.85f)
    val clampedTiltX = tiltX.coerceIn(-1f, 1f)
    val clampedTiltY = tiltY.coerceIn(-1f, 1f)
    val clampedDown = gravityDownFactor.coerceIn(0.24f, 1.15f)
    val gust = gustImpulse
    gustImpulse = (gustImpulse - dt * 2.8f).coerceAtLeast(0f)

    val isRainLike =
      condition == WeatherCondition.DRIZZLE ||
        condition == WeatherCondition.RAIN ||
        condition == WeatherCondition.HEAVY_RAIN ||
        condition == WeatherCondition.THUNDERSTORM

    for (i in 0 until count) {
      val p = particles[i]
      p.wobblePhase += dt * p.wobbleFreq
      val depthFactor = 0.55f + p.depth * 0.72f

      when (condition) {
        WeatherCondition.DRIZZLE,
        WeatherCondition.RAIN,
        WeatherCondition.HEAVY_RAIN,
        WeatherCondition.THUNDERSTORM -> {
          val speedMultiplier =
            when (condition) {
              WeatherCondition.DRIZZLE -> 0.58f
              WeatherCondition.RAIN -> 0.88f
              else -> 1.16f
            }
          val targetVx = (clampedTiltX * 0.72f - normalizedWind * 0.24f) * depthFactor
          val targetVy =
            (0.85f * speedMultiplier * clampedDown + clampedTiltY * 0.18f).coerceAtLeast(0.22f) *
              depthFactor
          p.vx += (targetVx - p.vx) * (dt * 7.5f).coerceAtMost(1f)
          p.vy += (targetVy - p.vy) * (dt * 7.5f).coerceAtMost(1f)
          p.x += (p.vx + gust * (p.x - 0.5f) * 0.45f) * dt
          p.y += p.vy * dt

          // Raindrops emerge below cloud deck (y ~ 0.44) and hit lower horizon (y ~ 0.88)
          if (p.y > 0.88f) {
            if (p.depth > 0.72f && p.x in 0.12f..0.88f) {
              spawnRipple(x = p.x, y = 0.85f + (p.depth - 0.72f) * 0.14f, scale = p.sizeScale)
            }
            p.y = 0.36f + rng.nextFloat() * 0.10f
            p.x = 0.08f + rng.nextFloat() * 0.84f
          }
          if (p.y < 0.32f) {
            p.y = 0.44f
          }
        }

        WeatherCondition.SNOW -> {
          val flutter = cos(p.wobblePhase) * 0.09f
          val targetVx = (clampedTiltX * 0.48f - normalizedWind * 0.14f + flutter) * depthFactor
          val targetVy =
            (0.18f * clampedDown + clampedTiltY * 0.11f).coerceIn(0.05f, 0.36f) * depthFactor
          p.vx += (targetVx - p.vx) * (dt * 4.5f).coerceAtMost(1f)
          p.vy += (targetVy - p.vy) * (dt * 4.5f).coerceAtMost(1f)
          p.x += (p.vx + gust * (p.x - 0.5f) * 0.65f) * dt
          p.y += p.vy * dt

          if (p.y > 0.94f) {
            p.y = 0.28f + rng.nextFloat() * 0.08f
            p.x = 0.05f + rng.nextFloat() * 0.90f
          }
          if (p.y < 0.24f) {
            p.y = 0.92f
          }
        }

        WeatherCondition.FOG,
        WeatherCondition.OVERCAST -> {
          val waveX = sin(p.wobblePhase * 0.7f) * 0.045f
          val waveY = cos(p.wobblePhase * 0.9f) * 0.025f
          val targetVx = (clampedTiltX * 0.26f + waveX - normalizedWind * 0.08f) * depthFactor
          val targetVy = (clampedTiltY * 0.16f + waveY) * depthFactor
          p.vx += (targetVx - p.vx) * (dt * 3.8f).coerceAtMost(1f)
          p.vy += (targetVy - p.vy) * (dt * 3.8f).coerceAtMost(1f)
          p.x += (p.vx + gust * (p.x - 0.5f) * 0.40f) * dt
          p.y += p.vy * dt

          if (p.y > 0.88f) p.y = 0.22f
          if (p.y < 0.18f) p.y = 0.84f
        }

        WeatherCondition.CLEAR,
        WeatherCondition.PARTLY_CLOUDY -> {
          // Subtle ambient dust motes / botanical pollen / cyber sparks floating around the 3D diorama
          val driftX = sin(p.wobblePhase) * 0.032f
          val driftY = cos(p.wobblePhase * 0.82f) * 0.028f
          val targetVx = (clampedTiltX * 0.22f + driftX) * depthFactor
          val targetVy = (clampedTiltY * 0.18f + driftY - 0.015f) * depthFactor
          p.vx += (targetVx - p.vx) * (dt * 3.2f).coerceAtMost(1f)
          p.vy += (targetVy - p.vy) * (dt * 3.2f).coerceAtMost(1f)
          p.x += (p.vx + gust * (p.x - 0.5f) * 0.50f) * dt
          p.y += p.vy * dt

          if (p.y > 0.90f) p.y = 0.16f
          if (p.y < 0.14f) p.y = 0.88f
        }
      }

      // Wrap smoothly horizontally so tilting never empties the diorama stage
      if (p.x < 0.02f) p.x += 0.96f else if (p.x > 0.98f) p.x -= 0.96f
    }

    for (r in ripples) {
      if (r.active) {
        r.age += dt
        if (!isRainLike || r.age >= r.duration) {
          r.active = false
        }
      }
    }

    frameVersion++
  }

  private fun spawnRipple(x: Float, y: Float, scale: Float) {
    val slot = ripples[rippleCursor]
    rippleCursor = (rippleCursor + 1) % maxRipples
    slot.active = true
    slot.x = x
    slot.y = y
    slot.age = 0f
    slot.duration = 0.40f
    slot.maxRadiusScale = scale
  }

  fun drawParticles(
    scope: DrawScope,
    condition: WeatherCondition,
    isDay: Boolean,
    skin: WeatherSkin,
    colors: SkyPopColors,
    atmosphere: AtmosphereLighting,
  ) {
    // Subscribe this Canvas draw pass to particle frame updates without triggering Compose recomposition
    @Suppress("UNUSED_VARIABLE")
    val tick = frameVersion

    val count = activeCountFor(condition)
    val w = scope.size.width
    val h = scope.size.height
    val baseScale = minOf(w, h) * 0.014f

    with(scope) {
      when (condition) {
        WeatherCondition.DRIZZLE,
        WeatherCondition.RAIN,
        WeatherCondition.HEAVY_RAIN,
        WeatherCondition.THUNDERSTORM -> {
          val dropColor =
            when (skin) {
              WeatherSkin.MIDNIGHT_ARCADE -> colors.accent
              WeatherSkin.COBALT_STUDIO -> colors.secondaryAccent
              else -> colors.rainBlue
            }
          for (i in 0 until count) {
            val p = particles[i]
            val px = p.x * w
            val py = p.y * h
            val speedMag = kotlin.math.sqrt(p.vx * p.vx + p.vy * p.vy).coerceAtLeast(0.15f)
            val streakLen = baseScale * (2.6f + p.depth * 2.4f) * p.sizeScale
            val dx = (p.vx / speedMag) * streakLen
            val dy = (p.vy / speedMag) * streakLen
            val alpha = (p.baseAlpha * (0.45f + p.depth * 0.55f)).coerceIn(0.15f, 0.92f)
            val strokeW = (2.8f + p.depth * 3.4f) * p.sizeScale

            drawLine(
              color = dropColor.copy(alpha = alpha),
              start = Offset(px - dx * 0.5f, py - dy * 0.5f),
              end = Offset(px + dx * 0.5f, py + dy * 0.5f),
              strokeWidth = strokeW,
              cap = StrokeCap.Round,
            )
          }

          // Kinetic droplet splash ripples at horizon bottom
          for (r in ripples) {
            if (!r.active) continue
            val t = (r.age / r.duration).coerceIn(0f, 1f)
            val cx = r.x * w
            val cy = r.y * h
            val rx = baseScale * (0.65f + t * 2.1f) * r.maxRadiusScale
            val ry = rx * 0.34f
            drawOval(
              color = dropColor.copy(alpha = (1f - t) * 0.45f),
              topLeft = Offset(cx - rx, cy - ry),
              size = androidx.compose.ui.geometry.Size(rx * 2f, ry * 2f),
              style = Stroke(width = 1.8f),
            )
          }
        }

        WeatherCondition.SNOW -> {
          val coreTint = if (colors.isDark) Color(0xFFF8FAFC) else Color.White
          val rimTint =
            when (skin) {
              WeatherSkin.MIDNIGHT_ARCADE -> colors.accent
              WeatherSkin.MATCHA_MIST -> Color(0xFFE9F5D0)
              else -> atmosphere.rimLightColor
            }
          for (i in 0 until count) {
            val p = particles[i]
            val px = p.x * w
            val py = p.y * h
            val radius = baseScale * (0.80f + p.depth * 0.85f) * p.sizeScale
            val alpha = (p.baseAlpha * (0.50f + p.depth * 0.45f)).coerceIn(0.20f, 0.95f)
            drawCircle(
              color = rimTint.copy(alpha = alpha * 0.48f),
              center = Offset(px, py),
              radius = radius + 2.2f,
            )
            drawCircle(
              color = coreTint.copy(alpha = alpha),
              center = Offset(px, py),
              radius = radius,
            )
          }
        }

        WeatherCondition.FOG,
        WeatherCondition.OVERCAST -> {
          val moteColor =
            when (skin) {
              WeatherSkin.MIDNIGHT_ARCADE -> colors.secondaryAccent
              WeatherSkin.MATCHA_MIST -> Color(0xFFF3F8E4)
              WeatherSkin.COBALT_STUDIO -> colors.secondaryAccent
              WeatherSkin.SUNLIT_CLAY -> atmosphere.rimLightColor
            }
          for (i in 0 until count) {
            val p = particles[i]
            val px = p.x * w
            val py = p.y * h
            val radius = baseScale * (0.70f + p.depth * 1.15f) * p.sizeScale
            val alpha = (p.baseAlpha * 0.30f * (0.5f + p.depth * 0.5f)).coerceIn(0.08f, 0.34f)
            drawCircle(
              color = moteColor.copy(alpha = alpha),
              center = Offset(px, py),
              radius = radius,
            )
          }
        }

        WeatherCondition.CLEAR,
        WeatherCondition.PARTLY_CLOUDY -> {
          val moteTint =
            when (skin) {
              WeatherSkin.MIDNIGHT_ARCADE -> if (isDay) colors.sunGold else colors.accent
              WeatherSkin.MATCHA_MIST -> Color(0xFFF5FBE4)
              WeatherSkin.COBALT_STUDIO -> colors.secondaryAccent
              WeatherSkin.SUNLIT_CLAY -> if (isDay) atmosphere.sunCoreColor else Color(0xFFEAEFF7)
            }
          for (i in 0 until count) {
            val p = particles[i]
            val px = p.x * w
            val py = p.y * h
            val pulseAlpha =
              ((sin(p.wobblePhase) + 1f) * 0.5f * 0.55f + 0.45f) *
                p.baseAlpha *
                0.38f *
                (0.5f + p.depth * 0.5f)
            val radius = baseScale * (0.42f + p.depth * 0.52f) * p.sizeScale
            when (skin) {
              WeatherSkin.MIDNIGHT_ARCADE,
              WeatherSkin.COBALT_STUDIO -> {
                val arm = radius * 1.55f
                drawLine(
                  color = moteTint.copy(alpha = pulseAlpha.coerceIn(0.08f, 0.45f)),
                  start = Offset(px - arm, py),
                  end = Offset(px + arm, py),
                  strokeWidth = 1.6f,
                  cap = StrokeCap.Round,
                )
                drawLine(
                  color = moteTint.copy(alpha = pulseAlpha.coerceIn(0.08f, 0.45f)),
                  start = Offset(px, py - arm),
                  end = Offset(px, py + arm),
                  strokeWidth = 1.6f,
                  cap = StrokeCap.Round,
                )
              }
              else -> {
                drawCircle(
                  color = moteTint.copy(alpha = pulseAlpha.coerceIn(0.08f, 0.38f)),
                  center = Offset(px, py),
                  radius = radius,
                )
              }
            }
          }
        }
      }
    }
  }
}
