package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HourlyPoint
import com.example.data.model.UnitFormatter
import com.example.data.model.WeatherCondition
import com.example.ui.theme.OswaldFontFamily
import com.example.ui.theme.SkyPopTheme
import kotlin.math.roundToInt

/**
 * Sleek rounded capsule hourly timeline bar with segmented weather states,
 * high/low endpoints, sun/moon phase indicator, and physical haptic detent scrubbing.
 */
@Composable
fun CapsuleTimelineBar(
  hourly: List<HourlyPoint>,
  selectedIndex: Int,
  todayHighC: Double,
  todayLowC: Double,
  useFahrenheit: Boolean,
  hapticsEnabled: Boolean,
  onSelectHour: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (hourly.isEmpty()) return
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  val safeIndex = selectedIndex.coerceIn(0, hourly.lastIndex)
  var trackWidthPx by remember { mutableFloatStateOf(1f) }
  var isDragging by remember { mutableStateOf(false) }
  var lastTrackedIndex by remember { mutableIntStateOf(safeIndex) }

  LaunchedEffect(safeIndex) {
    lastTrackedIndex = safeIndex
  }

  val currentHapticsEnabled by rememberUpdatedState(hapticsEnabled)
  val currentHourly by rememberUpdatedState(hourly)
  val currentOnSelectHour by rememberUpdatedState(onSelectHour)

  val dotScale by animateFloatAsState(
    targetValue = if (isDragging) 1.30f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "capsule_dot_scale",
  )

  fun scrubFromX(xPx: Float) {
    val list = currentHourly
    if (list.isEmpty()) return
    val frac = (xPx / trackWidthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val idx = (frac * list.lastIndex).roundToInt().coerceIn(0, list.lastIndex)
    if (idx != lastTrackedIndex) {
      val prevIdx = lastTrackedIndex.coerceIn(0, list.lastIndex)
      val isMilestone = idx == 0 || list[idx].isDay != list[prevIdx].isDay
      lastTrackedIndex = idx
      HapticDetents.hourTick(
        view = view,
        haptics = haptic,
        enabled = currentHapticsEnabled,
        isMilestone = isMilestone,
      )
      currentOnSelectHour(idx)
    }
  }

  val highLabel = "${UnitFormatter.formatTemp(todayHighC, useFahrenheit)}"
  val lowLabel = "${UnitFormatter.formatTemp(todayLowC, useFahrenheit)}"

  Column(
    modifier = modifier.widthIn(max = 400.dp).fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(colors.backgroundDeep)
          .border(1.5.dp, colors.surfaceBorder, RoundedCornerShape(999.dp))
          .testTag("capsule_timeline_bar")
          .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
          .pointerInput(hourly.size) {
            detectTapGestures { offset ->
              HapticDetents.engageScrubber(view, haptic, currentHapticsEnabled)
              scrubFromX(offset.x)
            }
          }
          .pointerInput(hourly.size) {
            detectHorizontalDragGestures(
              onDragStart = { startOffset ->
                isDragging = true
                HapticDetents.engageScrubber(view, haptic, currentHapticsEnabled)
                scrubFromX(startOffset.x)
              },
              onDragEnd = {
                isDragging = false
                HapticDetents.releaseScrubber(view, haptic, currentHapticsEnabled)
              },
              onDragCancel = {
                isDragging = false
              },
              onHorizontalDrag = { change, _ ->
                change.consume()
                scrubFromX(change.position.x)
              },
            )
          }
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val segCount = hourly.size.coerceAtLeast(1)
        val segW = size.width / segCount.toFloat()

        hourly.forEachIndexed { idx, pt ->
          val segColor =
            when {
              idx == safeIndex -> colors.rainBlue
              pt.condition == WeatherCondition.RAIN ||
                pt.condition == WeatherCondition.HEAVY_RAIN ||
                pt.condition == WeatherCondition.DRIZZLE ||
                pt.condition == WeatherCondition.THUNDERSTORM -> colors.rainBlue.copy(alpha = 0.85f)
              pt.condition == WeatherCondition.CLEAR && pt.isDay ->
                colors.sculptSun.copy(alpha = 0.25f)
              pt.condition == WeatherCondition.SNOW -> colors.secondaryAccent.copy(alpha = 0.55f)
              idx % 4 == 3 -> colors.backgroundDeep
              else ->
                if (colors.isDark) Color(0xFF283244) else Color(0xFFD2D5DC)
            }

          drawRect(
            color = segColor,
            topLeft = Offset(idx * segW, 0f),
            size = Size(segW + 0.5f, size.height),
          )
        }

        // Crisp subtle divider ticks every 3 hours
        for (idx in 3 until segCount step 3) {
          val x = idx * segW
          drawLine(
            color = colors.background.copy(alpha = 0.8f),
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 2.dp.toPx(),
          )
        }

        // Selected hour sun/moon phase indicator dot
        val dotX = ((safeIndex + 0.5f) / segCount.toFloat()) * size.width
        val dotY = size.height / 2f
        val dotR = 7.5.dp.toPx() * dotScale
        if (isDragging) {
          drawCircle(
            color = colors.accent.copy(alpha = 0.28f),
            radius = dotR + 6.dp.toPx(),
            center = Offset(dotX, dotY),
          )
        }
        drawCircle(color = Color.White, radius = dotR + 2.dp.toPx(), center = Offset(dotX, dotY))
        drawCircle(color = Color(0xFF1A1B1F), radius = dotR, center = Offset(dotX, dotY))
        drawArc(
          color = Color.White,
          startAngle = -90f,
          sweepAngle = 180f,
          useCenter = true,
          topLeft = Offset(dotX - dotR, dotY - dotR),
          size = Size(dotR * 2f, dotR * 2f),
        )
      }

      // Left High & Right Low temperature anchors inside the capsule
      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = highLabel,
          style =
            TextStyle(
              fontFamily = OswaldFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 19.sp,
            ),
          color = colors.textPrimary,
        )
        Text(
          text = lowLabel,
          style =
            TextStyle(
              fontFamily = OswaldFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 19.sp,
            ),
          color = colors.textPrimary,
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Time labels row beneath capsule: NOW  3P  6  9  12A  3  6
    val tickIndices = listOf(0, 3, 6, 9, 12, 15, 18, 21).filter { it < hourly.size }
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      tickIndices.forEach { idx ->
        val isActive = idx == safeIndex
        Text(
          text = hourly[idx].hourLabel.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = if (isActive) colors.accent else colors.textMuted,
        )
      }
    }
  }
}
