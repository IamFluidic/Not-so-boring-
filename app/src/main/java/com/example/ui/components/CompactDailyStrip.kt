package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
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

/**
 * Compact 8-day bottom forecast strip matching the reference screenshot:
 * Day label, bold miniature sculpted weather glyph, condensed high temp, muted low temp,
 * plus vertical pager indicator dots on the right.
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
) {
  if (daily.isEmpty()) return
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current
  val visibleDays = daily.take(8)

  Row(
    modifier = modifier.fillMaxWidth().testTag("compact_daily_strip"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Row(
      modifier =
        Modifier.weight(1f)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
              if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              onOpenDetails()
            },
          ),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      visibleDays.forEach { day ->
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = day.dayLabel.uppercase(),
            style =
              TextStyle(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.5.sp,
              ),
            color = colors.textSecondary,
            maxLines = 1,
          )

          Spacer(modifier = Modifier.height(6.dp))

          MiniSculptWeatherGlyph(
            condition = day.condition,
            cloudColor = colors.textPrimary,
            sunColor = colors.sculptSun,
            rainColor = colors.rainBlue,
            boltColor = colors.sunGold,
            modifier = Modifier.size(23.dp),
          )

          Spacer(modifier = Modifier.height(5.dp))

          Text(
            text = "${UnitFormatter.formatTemp(day.tempMaxC, useFahrenheit)}",
            style =
              TextStyle(
                fontFamily = OswaldFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
              ),
            color = colors.textPrimary,
          )

          Text(
            text = "${UnitFormatter.formatTemp(day.tempMinC, useFahrenheit)}",
            style =
              TextStyle(
                fontFamily = OswaldFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
              ),
            color = colors.textMuted,
          )
        }
      }
    }

    Spacer(modifier = Modifier.width(6.dp))

    // Vertical page indicator dots (matching right-edge 4 dots in reference screenshot)
    val dotCount = maxOf(cityCount.coerceAtMost(4), 4)
    Column(
      verticalArrangement = Arrangement.spacedBy(5.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier =
        Modifier.padding(start = 2.dp, end = 2.dp)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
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
            Modifier.size(5.dp)
              .clip(CircleShape)
              .background(
                if (isActive) colors.textPrimary else colors.textMuted.copy(alpha = 0.42f)
              )
        )
      }
    }
  }
}

@Composable
private fun MiniSculptWeatherGlyph(
  condition: WeatherCondition,
  cloudColor: Color,
  sunColor: Color,
  rainColor: Color,
  boltColor: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height

    when (condition) {
      WeatherCondition.CLEAR -> {
        drawCircle(color = sunColor, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.48f))
      }

      WeatherCondition.PARTLY_CLOUDY -> {
        drawCircle(color = sunColor, radius = w * 0.22f, center = Offset(w * 0.68f, h * 0.32f))
        drawMiniCloud(cloudColor, Offset(w * 0.45f, h * 0.55f), w * 0.36f)
      }

      WeatherCondition.OVERCAST,
      WeatherCondition.FOG -> {
        drawMiniCloud(cloudColor, Offset(w * 0.5f, h * 0.52f), w * 0.40f)
      }

      WeatherCondition.DRIZZLE,
      WeatherCondition.RAIN,
      WeatherCondition.HEAVY_RAIN -> {
        drawMiniCloud(cloudColor, Offset(w * 0.5f, h * 0.38f), w * 0.38f)
        val dropOffsets = listOf(-0.18f, 0f, 0.18f)
        dropOffsets.forEach { ox ->
          drawLine(
            color = rainColor,
            start = Offset(w * (0.5f + ox), h * 0.68f),
            end = Offset(w * (0.45f + ox), h * 0.88f),
            strokeWidth = 1.8.dp.toPx(),
            cap = StrokeCap.Round,
          )
        }
      }

      WeatherCondition.SNOW -> {
        drawMiniCloud(cloudColor, Offset(w * 0.5f, h * 0.38f), w * 0.38f)
        listOf(-0.18f, 0f, 0.18f).forEach { ox ->
          drawCircle(
            color = rainColor,
            radius = 1.6.dp.toPx(),
            center = Offset(w * (0.5f + ox), h * 0.78f),
          )
        }
      }

      WeatherCondition.THUNDERSTORM -> {
        drawMiniCloud(cloudColor, Offset(w * 0.5f, h * 0.36f), w * 0.38f)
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

private fun DrawScope.drawMiniCloud(color: Color, center: Offset, radius: Float) {
  drawCircle(color = color, radius = radius * 0.56f, center = Offset(center.x - radius * 0.45f, center.y + radius * 0.12f))
  drawCircle(color = color, radius = radius * 0.72f, center = Offset(center.x, center.y - radius * 0.12f))
  drawCircle(color = color, radius = radius * 0.54f, center = Offset(center.x + radius * 0.48f, center.y + radius * 0.14f))
  drawRect(
    color = color,
    topLeft = Offset(center.x - radius * 0.48f, center.y + radius * 0.04f),
    size = androidx.compose.ui.geometry.Size(radius * 0.96f, radius * 0.62f),
  )
}
