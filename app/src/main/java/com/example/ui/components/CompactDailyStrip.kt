package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DailyForecast
import com.example.data.model.UnitFormatter
import com.example.data.model.WeatherCondition
import com.example.ui.theme.OswaldFontFamily
import com.example.ui.theme.SkyPopTheme
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.WeatherSkin

/**
 * Polished skin-aware weekly outlook dock with highlighted Today pill, 3D-shaded mini weather
 * glyphs, normalized weekly thermal range bars, clear 24H scrubber affordance, and pager dots.
 */
@Composable
fun CompactDailyStrip(
  daily: List<DailyForecast>,
  useFahrenheit: Boolean,
  cityCount: Int,
  currentCityPage: Int,
  hapticsEnabled: Boolean,
  onSelectCityPage: (Int) -> Unit,
  onOpenDetails: () -> Unit,
  modifier: Modifier = Modifier,
  backdropState: DynamicBackdropState? = null,
  backdropTickProvider: (() -> Long)? = null,
) {
  if (daily.isEmpty()) return
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  val visibleDays = daily.take(7)

  val weekMin = remember(visibleDays) { visibleDays.minOfOrNull { it.tempMinC } ?: 0.0 }
  val weekMax = remember(visibleDays) { visibleDays.maxOfOrNull { it.tempMaxC } ?: 1.0 }
  val weekSpan = (weekMax - weekMin).coerceAtLeast(1.0)

  val dockCornerRadius =
    when (colors.skin) {
      WeatherSkin.SUNLIT_CLAY -> 22.dp
      WeatherSkin.MIDNIGHT_ARCADE -> 14.dp
      WeatherSkin.MATCHA_MIST -> 26.dp
      WeatherSkin.COBALT_STUDIO -> 10.dp
    }
  val dockShape = RoundedCornerShape(dockCornerRadius)

  val dockBorderColor =
    when (colors.skin) {
      WeatherSkin.MIDNIGHT_ARCADE -> colors.accent.copy(alpha = 0.45f)
      WeatherSkin.COBALT_STUDIO -> colors.secondaryAccent.copy(alpha = 0.55f)
      else -> colors.surfaceBorder.copy(alpha = 0.85f)
    }

  Row(
    modifier = modifier.fillMaxWidth().testTag("compact_daily_strip"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    GlassmorphicPanel(
      modifier = Modifier.weight(1f),
      backdropState = backdropState,
      backdropTickProvider = backdropTickProvider,
      cornerRadius = dockCornerRadius,
      shape = dockShape,
      blurRadius = 24.dp,
      restingLipHeight = 4.dp,
      borderColor = dockBorderColor,
      hapticsEnabled = hapticsEnabled,
      onClick = onOpenDetails,
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 9.dp),
      ) {
        // Micro-header with skin-themed label + 24H scrubber trigger badge
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "7-DAY OUTLOOK",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colors.textSecondary,
          )

          Row(
            modifier =
              Modifier.clip(RoundedCornerShape(999.dp))
                .background(colors.accent.copy(alpha = 0.18f))
                .border(0.8.dp, colors.accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                .padding(horizontal = 7.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Schedule,
              contentDescription = "Open 24-hour haptic scrubber",
              tint = colors.accent,
              modifier = Modifier.size(10.dp),
            )
            Text(
              text = "24H SCRUB",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
              fontWeight = FontWeight.Bold,
              color = colors.accent,
            )
          }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(3.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          visibleDays.forEachIndexed { idx, day ->
            val isToday = idx == 0
            val lowFrac = ((day.tempMinC - weekMin) / weekSpan).toFloat().coerceIn(0f, 1f)
            val highFrac = ((day.tempMaxC - weekMin) / weekSpan).toFloat().coerceIn(0f, 1f)
            val itemShape =
              when (colors.skin) {
                WeatherSkin.COBALT_STUDIO -> RoundedCornerShape(6.dp)
                WeatherSkin.MIDNIGHT_ARCADE -> RoundedCornerShape(9.dp)
                else -> RoundedCornerShape(13.dp)
              }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier =
                Modifier.weight(1f)
                  .clip(itemShape)
                  .then(
                    if (isToday) {
                      Modifier.background(colors.accent.copy(alpha = 0.16f))
                        .border(1.dp, colors.accent.copy(alpha = 0.42f), itemShape)
                    } else {
                      Modifier
                    }
                  )
                  .padding(vertical = 5.dp, horizontal = 2.dp),
            ) {
              Text(
                text = if (isToday) "NOW" else day.dayLabel.uppercase(),
              style =
                TextStyle(
                  fontFamily = SpaceGroteskFontFamily,
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 9.5.sp,
                  letterSpacing = 0.4.sp,
                ),
              color = if (isToday) colors.accent else colors.textSecondary,
              maxLines = 1,
            )

            Spacer(modifier = Modifier.height(5.dp))

            MiniSculptWeatherGlyph(
              condition = day.condition,
              skin = colors.skin,
              cloudHi = lerp(colors.sculptCloud, Color.White, 0.25f),
              cloudColor = colors.sculptCloud,
              cloudShadow = colors.sculptCloudShadow,
              sunColor = colors.sculptSun,
              rainColor = colors.rainBlue,
              boltColor = colors.sunGold,
              accentColor = colors.accent,
              modifier = Modifier.size(21.dp),
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
              text = "${UnitFormatter.formatTemp(day.tempMaxC, useFahrenheit)}°",
              style =
                TextStyle(
                  fontFamily = OswaldFontFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.5.sp,
                ),
              color = colors.textPrimary,
            )

            // Normalized thermal range bar within the 7-day spread
            Canvas(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp).height(3.5.dp)) {
              val h = size.height
              val w = size.width
              drawRoundRect(
                color = colors.textMuted.copy(alpha = 0.20f),
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = CornerRadius(h / 2f, h / 2f),
              )
              val startX = lowFrac * w * 0.72f
              val segW = ((highFrac - lowFrac).coerceAtLeast(0.24f) * w).coerceAtMost(w - startX)
              drawRoundRect(
                brush =
                  Brush.horizontalGradient(
                    colors = listOf(colors.secondaryAccent, colors.accent),
                    startX = startX,
                    endX = startX + segW,
                  ),
                topLeft = Offset(startX, 0f),
                size = Size(segW.coerceAtLeast(h), h),
                cornerRadius = CornerRadius(h / 2f, h / 2f),
              )
            }

            Text(
              text = "${UnitFormatter.formatTemp(day.tempMinC, useFahrenheit)}°",
              style =
                TextStyle(
                  fontFamily = OswaldFontFamily,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 12.5.sp,
                ),
              color = colors.textSecondary,
            )
          }
        }
      }
    }
  }

    Spacer(modifier = Modifier.width(6.dp))

    // Vertical city pager indicator dots
    val dotCount = maxOf(cityCount.coerceAtMost(4), 4)
    Column(
      verticalArrangement = Arrangement.spacedBy(5.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier =
        Modifier.minimumInteractiveComponentSize()
          .padding(horizontal = 2.dp)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
              HapticDetents.engageScrubber(view, haptic, hapticsEnabled)
              if (cityCount > 1) {
                onSelectCityPage((currentCityPage + 1) % cityCount)
              } else {
                onOpenDetails()
              }
            },
          ),
    ) {
      repeat(dotCount) { idx ->
        val isActive =
          if (cityCount > 1) idx == (currentCityPage % dotCount)
          else idx == 0
        Box(
          modifier =
            Modifier.size(width = 5.dp, height = if (isActive) 12.dp else 5.dp)
              .clip(CircleShape)
              .background(
                if (isActive) colors.accent else colors.textMuted.copy(alpha = 0.40f)
              )
        )
      }
    }
  }
}

@Composable
private fun MiniSculptWeatherGlyph(
  condition: WeatherCondition,
  skin: WeatherSkin,
  cloudHi: Color,
  cloudColor: Color,
  cloudShadow: Color,
  sunColor: Color,
  rainColor: Color,
  boltColor: Color,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height

    when (condition) {
      WeatherCondition.CLEAR -> {
        drawMiniSun(Offset(w * 0.5f, h * 0.5f), w * 0.36f, sunColor, skin)
      }

      WeatherCondition.PARTLY_CLOUDY -> {
        drawMiniSun(Offset(w * 0.68f, h * 0.34f), w * 0.23f, sunColor, skin)
        drawMiniCloud3D(Offset(w * 0.44f, h * 0.58f), w * 0.36f, cloudHi, cloudColor, cloudShadow, accentColor, skin)
      }

      WeatherCondition.OVERCAST,
      WeatherCondition.FOG -> {
        drawMiniCloud3D(Offset(w * 0.5f, h * 0.54f), w * 0.40f, cloudHi, cloudColor, cloudShadow, accentColor, skin)
      }

      WeatherCondition.DRIZZLE,
      WeatherCondition.RAIN,
      WeatherCondition.HEAVY_RAIN -> {
        drawMiniCloud3D(Offset(w * 0.5f, h * 0.38f), w * 0.37f, cloudHi, cloudColor, cloudShadow, accentColor, skin)
        listOf(-0.20f, 0f, 0.20f).forEach { ox ->
          drawLine(
            color = rainColor,
            start = Offset(w * (0.5f + ox), h * 0.68f),
            end = Offset(w * (0.44f + ox), h * 0.90f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round,
          )
        }
      }

      WeatherCondition.SNOW -> {
        drawMiniCloud3D(Offset(w * 0.5f, h * 0.38f), w * 0.37f, cloudHi, cloudColor, cloudShadow, accentColor, skin)
        listOf(-0.20f, 0f, 0.20f).forEach { ox ->
          drawCircle(
            color = rainColor,
            radius = 1.8.dp.toPx(),
            center = Offset(w * (0.5f + ox), h * 0.78f),
          )
        }
      }

      WeatherCondition.THUNDERSTORM -> {
        drawMiniCloud3D(Offset(w * 0.5f, h * 0.36f), w * 0.37f, cloudHi, cloudColor, cloudShadow, accentColor, skin)
        val bolt =
          Path().apply {
            moveTo(w * 0.52f, h * 0.58f)
            lineTo(w * 0.38f, h * 0.76f)
            lineTo(w * 0.50f, h * 0.76f)
            lineTo(w * 0.42f, h * 0.94f)
            lineTo(w * 0.62f, h * 0.70f)
            lineTo(w * 0.50f, h * 0.70f)
            close()
          }
        drawPath(bolt, color = boltColor)
      }
    }
  }
}

private fun DrawScope.drawMiniSun(
  center: Offset,
  radius: Float,
  sunColor: Color,
  skin: WeatherSkin,
) {
  drawCircle(
    brush =
      Brush.radialGradient(
        colors = listOf(lerp(sunColor, Color.White, 0.45f), sunColor, lerp(sunColor, Color.Black, 0.18f)),
        center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
        radius = radius * 1.35f,
      ),
    radius = radius,
    center = center,
  )
  if (skin == WeatherSkin.MIDNIGHT_ARCADE || skin == WeatherSkin.COBALT_STUDIO) {
    drawCircle(
      color = sunColor.copy(alpha = 0.65f),
      radius = radius * 1.28f,
      center = center,
      style = Stroke(width = 1.dp.toPx()),
    )
  }
}

private fun DrawScope.drawMiniCloud3D(
  center: Offset,
  radius: Float,
  cloudHi: Color,
  cloudColor: Color,
  cloudShadow: Color,
  accentColor: Color,
  skin: WeatherSkin,
) {
  val puffs =
    listOf(
      Triple(Offset(center.x - radius * 0.45f, center.y + radius * 0.12f), radius * 0.56f, false),
      Triple(Offset(center.x + radius * 0.48f, center.y + radius * 0.14f), radius * 0.54f, false),
      Triple(Offset(center.x, center.y - radius * 0.12f), radius * 0.72f, true),
    )
  puffs.forEach { (pos, r, _) ->
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(cloudHi, cloudColor, cloudShadow),
          center = Offset(pos.x - r * 0.30f, pos.y - r * 0.30f),
          radius = r * 1.35f,
        ),
      radius = r,
      center = pos,
    )
  }
  drawRect(
    color = cloudColor,
    topLeft = Offset(center.x - radius * 0.48f, center.y + radius * 0.04f),
    size = Size(radius * 0.96f, radius * 0.60f),
  )
  if (skin == WeatherSkin.MIDNIGHT_ARCADE) {
    drawArc(
      color = accentColor.copy(alpha = 0.80f),
      startAngle = 200f,
      sweepAngle = 140f,
      useCenter = false,
      topLeft = Offset(center.x - radius * 0.72f, center.y - radius * 0.84f),
      size = Size(radius * 1.44f, radius * 1.44f),
      style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round),
    )
  }
}
