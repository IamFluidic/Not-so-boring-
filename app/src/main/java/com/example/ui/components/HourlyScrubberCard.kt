package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.HourlyPoint
import com.example.data.model.UnitFormatter
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.SkyPopTheme
import kotlin.math.roundToInt

/**
 * Interactive 24-hour Bezier temperature curve + precipitation bar track.
 * Drag or tap anywhere along the timeline to scrub hours with physical detent haptic feedback.
 */
@Composable
fun HourlyScrubberCard(
  hourly: List<HourlyPoint>,
  selectedIndex: Int,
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
  val selectedPoint = hourly[safeIndex]

  var chartWidthPx by remember { mutableFloatStateOf(1f) }
  var isDragging by remember { mutableStateOf(false) }
  var lastTrackedIndex by remember { mutableIntStateOf(safeIndex) }

  LaunchedEffect(safeIndex) {
    lastTrackedIndex = safeIndex
  }

  val currentHapticsEnabled by rememberUpdatedState(hapticsEnabled)
  val currentHourly by rememberUpdatedState(hourly)
  val currentOnSelectHour by rememberUpdatedState(onSelectHour)

  val peakHighIdx = remember(hourly) {
    hourly.indices.maxByOrNull { hourly[it].tempC } ?: 0
  }
  val peakLowIdx = remember(hourly) {
    hourly.indices.minByOrNull { hourly[it].tempC } ?: 0
  }

  val thumbScale by animateFloatAsState(
    targetValue = if (isDragging) 1.38f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "scrubber_thumb_scale",
  )

  val padHPx = with(LocalDensity.current) { 14.dp.toPx() }

  fun updateFromX(xPx: Float) {
    val list = currentHourly
    if (list.isEmpty()) return
    val usable = (chartWidthPx - padHPx * 2f).coerceAtLeast(1f)
    val frac = ((xPx - padHPx) / usable).coerceIn(0f, 1f)
    val idx = (frac * list.lastIndex).roundToInt().coerceIn(0, list.lastIndex)
    if (idx != lastTrackedIndex) {
      val prevIdx = lastTrackedIndex.coerceIn(0, list.lastIndex)
      val isMilestone =
        idx == 0 ||
          list[idx].isDay != list[prevIdx].isDay ||
          idx == peakHighIdx ||
          idx == peakLowIdx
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

  TactileCard(modifier = modifier.fillMaxWidth().testTag("hourly_scrubber_card")) {
    Column(modifier = Modifier.padding(18.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "TIMELINE SCRUBBER",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "${UnitFormatter.formatTemp(selectedPoint.tempC, useFahrenheit)}°",
              style =
                TextStyle(
                  fontFamily = AntonFontFamily,
                  fontWeight = FontWeight.Black,
                  fontSize = 26.sp,
                  letterSpacing = (-0.5).sp,
                ),
              color = colors.textPrimary,
            )
            Text(
              text = if (safeIndex == 0) "Right Now" else selectedPoint.fullTimeLabel,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = colors.textPrimary,
            )
            if (selectedPoint.precipProb > 0) {
              Row(
                modifier =
                  Modifier.clip(RoundedCornerShape(999.dp))
                    .background(colors.rainBlue.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.WaterDrop,
                  contentDescription = "Precipitation chance",
                  tint = colors.rainBlue,
                  modifier = Modifier.size(12.dp),
                )
                Text(
                  text = "${selectedPoint.precipProb}%",
                  style = MaterialTheme.typography.labelMedium,
                  color = colors.rainBlue,
                )
              }
            }
          }
        }

        AnimatedVisibility(visible = safeIndex != 0) {
          Row(
            modifier =
              Modifier.testTag("reset_live_button")
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(999.dp))
                .background(colors.accent)
                .clickable {
                  HapticDetents.engageScrubber(view, haptic, hapticsEnabled)
                  onSelectHour(0)
                }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "Snap back to live weather",
              tint = colors.onAccent,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = "LIVE",
              style = MaterialTheme.typography.labelMedium,
              color = colors.onAccent,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Interactive Canvas Chart
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(132.dp)
            .testTag("hourly_scrubber_track")
            .onSizeChanged { chartWidthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(hourly.size) {
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                isDragging = true
                HapticDetents.engageScrubber(view, haptic, currentHapticsEnabled)
                updateFromX(down.position.x)
                down.consume()

                while (true) {
                  val event = awaitPointerEvent()
                  val active = event.changes.firstOrNull { it.id == down.id }
                  if (active == null || !active.pressed) {
                    isDragging = false
                    HapticDetents.releaseScrubber(view, haptic, currentHapticsEnabled)
                    break
                  }
                  if (active.position != active.previousPosition) {
                    active.consume()
                    updateFromX(active.position.x)
                  }
                }
              }
            }
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val padH = 14.dp.toPx()
          val padTop = 18.dp.toPx()
          val padBottom = 20.dp.toPx()
          val usableW = (size.width - padH * 2f).coerceAtLeast(1f)
          val usableH = (size.height - padTop - padBottom).coerceAtLeast(1f)

          val temps = hourly.map { UnitFormatter.formatTemp(it.tempC, useFahrenheit).toFloat() }
          val minT = (temps.minOrNull() ?: 0f) - 1.5f
          val maxT = (temps.maxOrNull() ?: 1f) + 1.5f
          val span = (maxT - minT).coerceAtLeast(2f)

          val points =
            hourly.indices.map { i ->
              val x = padH + (i.toFloat() / hourly.lastIndex.coerceAtLeast(1)) * usableW
              val normY = (temps[i] - minT) / span
              val y = padTop + (1f - normY) * usableH
              Offset(x, y)
            }

          // Subtle tick notches along timeline baseline for tactile ruler feel
          for (i in hourly.indices) {
            val x = points[i].x
            val notchH = if (i % 3 == 0) 7.dp.toPx() else 3.5.dp.toPx()
            drawLine(
              color = colors.textMuted.copy(alpha = if (i % 3 == 0) 0.45f else 0.22f),
              start = Offset(x, size.height - padBottom + 3.dp.toPx()),
              end = Offset(x, size.height - padBottom + 3.dp.toPx() + notchH),
              strokeWidth = if (i % 3 == 0) 2.dp.toPx() else 1.2.dp.toPx(),
              cap = StrokeCap.Round,
            )
          }

          // Subtle rain probability mini-bars along baseline
          hourly.forEachIndexed { idx, pt ->
            if (pt.precipProb > 5) {
              val barH = (pt.precipProb / 100f) * (usableH * 0.45f)
              val x = points[idx].x
              drawRoundRect(
                color = colors.rainBlue.copy(alpha = 0.24f),
                topLeft = Offset(x - 3.dp.toPx(), size.height - padBottom - barH),
                size = Size(6.dp.toPx(), barH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
              )
            }
          }

          // Smooth cubic Bezier path
          val curvePath = Path()
          val fillPath = Path()
          if (points.isNotEmpty()) {
            curvePath.moveTo(points.first().x, points.first().y)
            fillPath.moveTo(points.first().x, size.height - padBottom)
            fillPath.lineTo(points.first().x, points.first().y)

            for (i in 0 until points.lastIndex) {
              val p0 = points[i]
              val p1 = points[i + 1]
              val ctrlX = (p0.x + p1.x) * 0.5f
              curvePath.cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
              fillPath.cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
            }

            fillPath.lineTo(points.last().x, size.height - padBottom)
            fillPath.close()

            drawPath(
              path = fillPath,
              brush =
                Brush.verticalGradient(
                  colors =
                    listOf(
                      colors.accent.copy(alpha = 0.28f),
                      colors.accent.copy(alpha = 0.01f),
                    ),
                  startY = padTop,
                  endY = size.height - padBottom,
                ),
            )

            drawPath(
              path = curvePath,
              color = colors.accent,
              style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round),
            )
          }

          // Vertical guide line & tactile thumb at selected hour
          val thumb = points[safeIndex]
          drawLine(
            color = colors.textMuted.copy(alpha = 0.42f),
            start = Offset(thumb.x, padTop * 0.4f),
            end = Offset(thumb.x, size.height - padBottom + 6.dp.toPx()),
            strokeWidth = 1.8.dp.toPx(),
          )

          drawCircle(
            color = colors.accent.copy(alpha = if (isDragging) 0.30f else 0.22f),
            center = thumb,
            radius = 15.dp.toPx() * thumbScale,
          )
          drawCircle(
            color = colors.surface,
            center = thumb,
            radius = 9.dp.toPx() * (1f + (thumbScale - 1f) * 0.55f),
          )
          drawCircle(
            color = colors.accent,
            center = thumb,
            radius = 5.5.dp.toPx() * (1f + (thumbScale - 1f) * 0.45f),
          )
        }
      }

      // Tick markers row (5 key anchor hours)
      val markerIndices =
        listOf(0, 6, 12, 18, hourly.lastIndex).distinct().filter { it in hourly.indices }
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        markerIndices.forEach { idx ->
          val isActive = idx == safeIndex
          Text(
            text = hourly[idx].hourLabel,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (isActive) colors.accent else colors.textMuted,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Quick tactile hour pills for single-tap jumps
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val quickOffsets = listOf(0, 3, 6, 12, 18).filter { it < hourly.size }
        quickOffsets.forEach { idx ->
          val pt = hourly[idx]
          val active = idx == safeIndex
          val tempStr = "${UnitFormatter.formatTemp(pt.tempC, useFahrenheit)}°"
          Column(
            modifier =
              Modifier.weight(1f)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(16.dp))
                .background(if (active) colors.accent else colors.backgroundDeep.copy(alpha = 0.65f))
                .border(
                  width = 1.dp,
                  color = if (active) colors.accent else colors.surfaceBorder,
                  shape = RoundedCornerShape(16.dp),
                )
                .clickable {
                  HapticDetents.hourTick(
                    view = view,
                    haptics = haptic,
                    enabled = hapticsEnabled,
                    isMilestone = idx == 0 || pt.isDay != selectedPoint.isDay,
                  )
                  onSelectHour(idx)
                }
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text(
              text = pt.hourLabel,
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.Bold,
              color = if (active) colors.onAccent.copy(alpha = 0.88f) else colors.textMuted,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = tempStr,
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
              color = if (active) colors.onAccent else colors.textPrimary,
            )
          }
        }
      }
    }
  }
}
