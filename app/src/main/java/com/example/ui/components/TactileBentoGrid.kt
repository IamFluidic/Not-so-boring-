package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AirQualitySummary
import com.example.data.model.UnitFormatter
import com.example.ui.theme.SkyPopTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun TactileBentoGrid(
  windSpeedKmh: Double,
  windGustsKmh: Double,
  windDirectionDeg: Int,
  uvIndex: Double,
  dayProgress: Float,
  sunriseDisplay: String,
  sunsetDisplay: String,
  humidity: Int,
  dewPointC: Double,
  precipProb: Int,
  pressureHpa: Double,
  visibilityKm: Double,
  airQuality: AirQualitySummary?,
  useFahrenheit: Boolean,
  useMph: Boolean,
  hapticsEnabled: Boolean,
  onCardPop: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Row 1: Wind Dial + Sun Arc
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      WindDialCard(
        windSpeedKmh = windSpeedKmh,
        windGustsKmh = windGustsKmh,
        windDirectionDeg = windDirectionDeg,
        useMph = useMph,
        hapticsEnabled = hapticsEnabled,
        onTap = onCardPop,
        modifier = Modifier.weight(1f),
      )
      SunArcCard(
        uvIndex = uvIndex,
        dayProgress = dayProgress,
        sunriseDisplay = sunriseDisplay,
        sunsetDisplay = sunsetDisplay,
        hapticsEnabled = hapticsEnabled,
        onTap = onCardPop,
        modifier = Modifier.weight(1f),
      )
    }

    // Row 2: Humidity & Dew Point + Barometer & Visibility
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      HumidityTankCard(
        humidity = humidity,
        dewPointC = dewPointC,
        precipProb = precipProb,
        useFahrenheit = useFahrenheit,
        hapticsEnabled = hapticsEnabled,
        onTap = onCardPop,
        modifier = Modifier.weight(1f),
      )
      PressureDialCard(
        pressureHpa = pressureHpa,
        visibilityKm = visibilityKm,
        hapticsEnabled = hapticsEnabled,
        onTap = onCardPop,
        modifier = Modifier.weight(1f),
      )
    }

    // Row 3: Full-width Air Quality Card (when available)
    if (airQuality != null) {
      AirQualityCard(
        airQuality = airQuality,
        hapticsEnabled = hapticsEnabled,
        onTap = onCardPop,
      )
    }
  }
}

@Composable
private fun WindDialCard(
  windSpeedKmh: Double,
  windGustsKmh: Double,
  windDirectionDeg: Int,
  useMph: Boolean,
  hapticsEnabled: Boolean,
  onTap: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SkyPopTheme.colors
  var extraSpin by remember { mutableFloatStateOf(0f) }
  val animatedAngle by
    animateFloatAsState(
      targetValue = windDirectionDeg.toFloat() + extraSpin,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
      label = "wind_needle",
    )

  TactileCard(
    modifier = modifier.height(176.dp).testTag("wind_dial_card"),
    hapticsEnabled = hapticsEnabled,
    onClick = {
      extraSpin += 360f
      onTap()
    },
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(16.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "WIND",
          style = MaterialTheme.typography.labelMedium,
          color = colors.textMuted,
        )
        Text(
          text = UnitFormatter.cardinalDirection(windDirectionDeg),
          style = MaterialTheme.typography.labelLarge,
          color = colors.accent,
        )
      }

      Box(
        modifier = Modifier.fillMaxWidth().height(72.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.size(68.dp)) {
          val r = size.minDimension / 2f
          val center = Offset(size.width / 2f, size.height / 2f)

          // Tick ring
          for (i in 0 until 12) {
            val a = i * 30.0 * PI / 180.0
            val inner = if (i % 3 == 0) r * 0.72f else r * 0.84f
            drawLine(
              color = if (i % 3 == 0) colors.textSecondary else colors.surfaceBorder,
              start =
                Offset(center.x + (cos(a) * inner).toFloat(), center.y + (sin(a) * inner).toFloat()),
              end = Offset(center.x + (cos(a) * r).toFloat(), center.y + (sin(a) * r).toFloat()),
              strokeWidth = if (i % 3 == 0) 3.5f else 2f,
              cap = StrokeCap.Round,
            )
          }

          rotate(degrees = animatedAngle, pivot = center) {
            drawLine(
              color = colors.accent,
              start = Offset(center.x, center.y + r * 0.45f),
              end = Offset(center.x, center.y - r * 0.62f),
              strokeWidth = 5.5f,
              cap = StrokeCap.Round,
            )
            // Arrow head
            val head =
              Path().apply {
                moveTo(center.x, center.y - r * 0.78f)
                lineTo(center.x - 9f, center.y - r * 0.45f)
                lineTo(center.x + 9f, center.y - r * 0.45f)
                close()
              }
            drawPath(head, color = colors.accent)
          }
          drawCircle(color = colors.surface, radius = 6.5f, center = center)
          drawCircle(color = colors.textPrimary, radius = 4f, center = center)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
      ) {
        Text(
          text =
            "${UnitFormatter.formatWind(windSpeedKmh, useMph)} ${UnitFormatter.windUnitLabel(useMph)}",
          style = MaterialTheme.typography.titleLarge,
          color = colors.textPrimary,
        )
        Text(
          text = "G ${UnitFormatter.formatWind(windGustsKmh, useMph)}",
          style = MaterialTheme.typography.labelSmall,
          color = colors.textMuted,
        )
      }
    }
  }
}

@Composable
private fun SunArcCard(
  uvIndex: Double,
  dayProgress: Float,
  sunriseDisplay: String,
  sunsetDisplay: String,
  hapticsEnabled: Boolean,
  onTap: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SkyPopTheme.colors
  val uvCategory =
    when {
      uvIndex < 3 -> "Low"
      uvIndex < 6 -> "Moderate"
      uvIndex < 8 -> "High"
      else -> "Very High"
    }
  val uvBadgeColor =
    when {
      uvIndex < 3 -> colors.mintGood
      uvIndex < 6 -> colors.sunGold
      else -> colors.coralAlert
    }

  TactileCard(
    modifier = modifier.height(176.dp).testTag("sun_arc_card"),
    hapticsEnabled = hapticsEnabled,
    onClick = onTap,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(16.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "SOLAR & UV",
          style = MaterialTheme.typography.labelMedium,
          color = colors.textMuted,
        )
        Box(
          modifier =
            Modifier.clip(RoundedCornerShape(999.dp))
              .background(uvBadgeColor.copy(alpha = 0.16f))
              .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
          Text(
            text = "UV ${uvIndex.roundToInt()}",
            style = MaterialTheme.typography.labelSmall,
            color = uvBadgeColor,
          )
        }
      }

      Canvas(modifier = Modifier.fillMaxWidth().height(64.dp)) {
        val pad = 10.dp.toPx()
        val arcWidth = size.width - pad * 2f
        val arcHeight = size.height * 1.35f
        val topLeft = Offset(pad, size.height * 0.25f)

        // Horizon baseline
        drawLine(
          color = colors.surfaceBorder,
          start = Offset(0f, size.height * 0.88f),
          end = Offset(size.width, size.height * 0.88f),
          strokeWidth = 2.dp.toPx(),
          cap = StrokeCap.Round,
        )

        // Arc track
        drawArc(
          color = colors.surfaceBorder,
          startAngle = 180f,
          sweepAngle = 180f,
          useCenter = false,
          topLeft = topLeft,
          size = Size(arcWidth, arcHeight),
          style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
        )

        // Elapsed sun path
        drawArc(
          color = colors.sunGold,
          startAngle = 180f,
          sweepAngle = 180f * dayProgress.coerceIn(0.05f, 1f),
          useCenter = false,
          topLeft = topLeft,
          size = Size(arcWidth, arcHeight),
          style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round),
        )

        // Sun dot on arc
        val theta = PI + PI * dayProgress.coerceIn(0f, 1f)
        val cx = topLeft.x + arcWidth / 2f + (arcWidth / 2f) * cos(theta).toFloat()
        val cy = topLeft.y + arcHeight / 2f + (arcHeight / 2f) * sin(theta).toFloat()
        drawCircle(color = colors.sunGold.copy(alpha = 0.28f), radius = 12.dp.toPx(), center = Offset(cx, cy))
        drawCircle(color = colors.sunGold, radius = 6.5.dp.toPx(), center = Offset(cx, cy))
      }

      Column {
        Text(
          text = uvCategory,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = colors.textPrimary,
        )
        Text(
          text = "$sunriseDisplay · $sunsetDisplay",
          style = MaterialTheme.typography.labelSmall,
          color = colors.textMuted,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun HumidityTankCard(
  humidity: Int,
  dewPointC: Double,
  precipProb: Int,
  useFahrenheit: Boolean,
  hapticsEnabled: Boolean,
  onTap: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SkyPopTheme.colors
  val infinite = rememberInfiniteTransition(label = "water_wave")
  val waveShift by
    infinite.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 3000, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "wave_shift",
    )

  TactileCard(
    modifier = modifier.height(164.dp).testTag("humidity_card"),
    hapticsEnabled = hapticsEnabled,
    onClick = onTap,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      // Animated liquid fill rising according to humidity %
      Canvas(modifier = Modifier.fillMaxSize()) {
        val fillFrac = (humidity.coerceIn(10, 95) / 100f) * 0.55f
        val waterTop = size.height * (1f - fillFrac)
        val path = Path().apply {
          moveTo(0f, size.height)
          lineTo(0f, waterTop)
          val steps = 16
          for (i in 0..steps) {
            val x = (i.toFloat() / steps) * size.width
            val y = waterTop + sin(waveShift + i * 0.6f) * 6.dp.toPx()
            lineTo(x, y)
          }
          lineTo(size.width, size.height)
          close()
        }
        drawPath(
          path = path,
          brush =
            Brush.verticalGradient(
              colors =
                listOf(
                  colors.rainBlue.copy(alpha = 0.22f),
                  colors.rainBlue.copy(alpha = 0.08f),
                ),
              startY = waterTop,
              endY = size.height,
            ),
        )
      }

      Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "HUMIDITY",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
          )
          Text(
            text = "RAIN $precipProb%",
            style = MaterialTheme.typography.labelSmall,
            color = colors.rainBlue,
          )
        }

        Text(
          text = "$humidity%",
          style = MaterialTheme.typography.displayMedium,
          color = colors.textPrimary,
        )

        Text(
          text = "Dew point ${UnitFormatter.formatTemp(dewPointC, useFahrenheit)}°",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
      }
    }
  }
}

@Composable
private fun PressureDialCard(
  pressureHpa: Double,
  visibilityKm: Double,
  hapticsEnabled: Boolean,
  onTap: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SkyPopTheme.colors
  val pressureTrend =
    when {
      pressureHpa >= 1020.0 -> "High · Crisp"
      pressureHpa <= 1005.0 -> "Low · Unsettled"
      else -> "Steady"
    }
  val norm = ((pressureHpa - 975.0) / 70.0).toFloat().coerceIn(0f, 1f)

  TactileCard(
    modifier = modifier.height(164.dp).testTag("pressure_card"),
    hapticsEnabled = hapticsEnabled,
    onClick = onTap,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(16.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "PRESSURE",
          style = MaterialTheme.typography.labelMedium,
          color = colors.textMuted,
        )
        Text(
          text = "VIS ${visibilityKm.roundToInt()}km",
          style = MaterialTheme.typography.labelSmall,
          color = colors.textMuted,
        )
      }

      Column {
        Text(
          text = "${pressureHpa.roundToInt()}",
          style = MaterialTheme.typography.displayMedium,
          color = colors.textPrimary,
        )
        Text(
          text = "hPa · $pressureTrend",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
      }

      // Tactile barometer scale bar
      Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
        val barH = 7.dp.toPx()
        val y = size.height / 2f
        drawLine(
          color = colors.surfaceBorder,
          start = Offset(0f, y),
          end = Offset(size.width, y),
          strokeWidth = barH,
          cap = StrokeCap.Round,
        )
        val dotX = (norm * (size.width - 12.dp.toPx())) + 6.dp.toPx()
        drawCircle(color = colors.accent, radius = 6.dp.toPx(), center = Offset(dotX, y))
      }
    }
  }
}

@Composable
private fun AirQualityCard(
  airQuality: AirQualitySummary,
  hapticsEnabled: Boolean,
  onTap: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SkyPopTheme.colors
  val badgeColor =
    when {
      airQuality.usAqi <= 50 -> colors.mintGood
      airQuality.usAqi <= 100 -> colors.amberWarn
      else -> colors.coralAlert
    }
  val fillFraction = (airQuality.usAqi / 200f).coerceIn(0.06f, 1f)

  TactileCard(
    modifier = modifier.fillMaxWidth().testTag("air_quality_card"),
    hapticsEnabled = hapticsEnabled,
    onClick = onTap,
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "AIR QUALITY · US AQI",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "${airQuality.usAqi}",
              style = MaterialTheme.typography.headlineMedium,
              color = colors.textPrimary,
            )
            Box(
              modifier =
                Modifier.clip(RoundedCornerShape(999.dp))
                  .background(badgeColor.copy(alpha = 0.16f))
                  .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
              Text(
                text = airQuality.categoryLabel,
                style = MaterialTheme.typography.labelMedium,
                color = badgeColor,
              )
            }
          }
        }

        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = "PM2.5  ${airQuality.pm25.roundToInt()} µg/m³",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "PM10   ${airQuality.pm10.roundToInt()} µg/m³",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(9.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(colors.backgroundDeep)
      ) {
        Box(
          modifier =
            Modifier.fillMaxWidth(fillFraction)
              .height(9.dp)
              .clip(RoundedCornerShape(999.dp))
              .background(
                Brush.horizontalGradient(
                  colors = listOf(colors.mintGood, badgeColor)
                )
              )
        )
      }
    }
  }
}
