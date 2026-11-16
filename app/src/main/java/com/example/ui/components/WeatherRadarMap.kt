package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.RadarGridData
import com.example.data.model.RadarLayer
import com.example.data.model.RadarLoadState
import com.example.data.model.UnitFormatter
import com.example.ui.theme.SkyPopTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private data class SampledRadarCell(
  val lat: Double,
  val lon: Double,
  val precipMm: Double,
  val cloudPct: Double,
  val windKmh: Double,
  val windDirDeg: Int,
)

@Composable
fun WeatherRadarMapCard(
  radarState: RadarLoadState,
  selectedLayer: RadarLayer,
  useMph: Boolean,
  hapticsEnabled: Boolean,
  onSelectLayer: (RadarLayer) -> Unit,
  onRetryRadar: () -> Unit,
  onCardPop: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = SkyPopTheme.colors
  var showFullscreen by remember { mutableStateOf(false) }

  TactileCard(
    modifier = modifier.fillMaxWidth().testTag("weather_radar_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "LIVE RADAR MAP",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
          )
          Text(
            text = "Regional weather systems",
            style = MaterialTheme.typography.titleLarge,
            color = colors.textPrimary,
          )
        }

        if (radarState is RadarLoadState.Ready) {
          Box(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .size(38.dp)
                .clip(CircleShape)
                .background(colors.backgroundDeep)
                .clickable {
                  onCardPop()
                  showFullscreen = true
                }
                .testTag("expand_radar_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.OpenInFull,
              contentDescription = "Expand radar map",
              tint = colors.textPrimary,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      RadarLayerSelector(
        selectedLayer = selectedLayer,
        hapticsEnabled = hapticsEnabled,
        onSelectLayer = onSelectLayer,
      )

      Spacer(modifier = Modifier.height(12.dp))

      when (radarState) {
        is RadarLoadState.Loading -> {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(250.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.backgroundDeep.copy(alpha = 0.6f)),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(
                modifier = Modifier.size(26.dp),
                color = colors.accent,
                strokeWidth = 2.5.dp,
              )
              Text(
                text = "Scanning regional weather grid...",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
              )
            }
          }
        }

        is RadarLoadState.Error -> {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colors.backgroundDeep.copy(alpha = 0.6f))
                .padding(16.dp),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = radarState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
              )
              TactilePillButton(
                onClick = onRetryRadar,
                containerColor = colors.accent,
                hapticsEnabled = hapticsEnabled,
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Retry radar",
                    tint = colors.onAccent,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = "Reload Radar",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onAccent,
                  )
                }
              }
            }
          }
        }

        is RadarLoadState.Ready -> {
          InteractiveRadarViewport(
            grid = radarState.data,
            layer = selectedLayer,
            useMph = useMph,
            hapticsEnabled = hapticsEnabled,
            mapHeight = 270.dp,
            onTick = onCardPop,
          )
        }
      }
    }
  }

  if (showFullscreen && radarState is RadarLoadState.Ready) {
    WeatherRadarFullScreenSheet(
      grid = radarState.data,
      selectedLayer = selectedLayer,
      useMph = useMph,
      hapticsEnabled = hapticsEnabled,
      onSelectLayer = onSelectLayer,
      onTick = onCardPop,
      onDismiss = { showFullscreen = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherRadarFullScreenSheet(
  grid: RadarGridData,
  selectedLayer: RadarLayer,
  useMph: Boolean,
  hapticsEnabled: Boolean,
  onSelectLayer: (RadarLayer) -> Unit,
  onTick: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SkyPopTheme.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.background,
    contentColor = colors.textPrimary,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 24.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "REGIONAL RADAR · ${grid.cityName.uppercase()}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
          )
          Text(
            text = "Pinch, pan & tap to inspect",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_radar_sheet")) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close fullscreen radar",
            tint = colors.textSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      RadarLayerSelector(
        selectedLayer = selectedLayer,
        hapticsEnabled = hapticsEnabled,
        onSelectLayer = onSelectLayer,
      )

      Spacer(modifier = Modifier.height(14.dp))

      InteractiveRadarViewport(
        grid = grid,
        layer = selectedLayer,
        useMph = useMph,
        hapticsEnabled = hapticsEnabled,
        mapHeight = 390.dp,
        onTick = onTick,
      )
    }
  }
}

@Composable
private fun RadarLayerSelector(
  selectedLayer: RadarLayer,
  hapticsEnabled: Boolean,
  onSelectLayer: (RadarLayer) -> Unit,
) {
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    RadarLayer.entries.forEach { layer ->
      val active = layer == selectedLayer
      val icon =
        when (layer) {
          RadarLayer.PRECIPITATION -> Icons.Rounded.WaterDrop
          RadarLayer.CLOUD_COVER -> Icons.Rounded.Cloud
          RadarLayer.WIND -> Icons.Rounded.Air
        }
      Row(
        modifier =
          Modifier.weight(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) colors.textPrimary else colors.backgroundDeep.copy(alpha = 0.7f))
            .border(
              1.dp,
              if (active) colors.textPrimary else colors.surfaceBorder,
              RoundedCornerShape(14.dp),
            )
            .clickable {
              if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              onSelectLayer(layer)
            }
            .padding(horizontal = 8.dp, vertical = 9.dp)
            .testTag("radar_layer_${layer.name.lowercase()}"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = layer.title,
          tint = if (active) colors.background else colors.textSecondary,
          modifier = Modifier.size(14.dp),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
          text =
            when (layer) {
              RadarLayer.PRECIPITATION -> "Precip"
              RadarLayer.CLOUD_COVER -> "Clouds"
              RadarLayer.WIND -> "Wind"
            },
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.Bold,
          color = if (active) colors.background else colors.textPrimary,
          maxLines = 1,
        )
      }
    }
  }
}

@Composable
private fun InteractiveRadarViewport(
  grid: RadarGridData,
  layer: RadarLayer,
  useMph: Boolean,
  hapticsEnabled: Boolean,
  mapHeight: Dp,
  onTick: () -> Unit,
) {
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current

  var frameIndex by remember(grid.cityId) { mutableIntStateOf(0) }
  var isPlaying by remember(grid.cityId) { mutableStateOf(true) }
  var zoom by remember(grid.cityId) { mutableFloatStateOf(1f) }
  var pan by remember(grid.cityId) { mutableStateOf(Offset.Zero) }
  var canvasSize by remember { mutableStateOf(Size(1f, 1f)) }
  var inspectedNorm by remember(grid.cityId) { mutableStateOf(Offset(0.5f, 0.5f)) }

  val maxFrames = grid.timeLabels.size.coerceAtLeast(1)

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

  val isAnimating = isPlaying && isLifecycleStarted

  LaunchedEffect(isAnimating, maxFrames) {
    if (isAnimating && maxFrames > 1) {
      while (true) {
        delay(1050L)
        frameIndex = (frameIndex + 1) % maxFrames
      }
    }
  }

  val sweepPhase: Float
  val windPhase: Float
  if (isAnimating) {
    val infinite = rememberInfiniteTransition(label = "radar_anim")
    val animSweep by
      infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
          ),
        label = "radar_sweep",
      )

    val animWind by
      infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec =
          infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
          ),
        label = "wind_flow",
      )
    sweepPhase = animSweep
    windPhase = animWind
  } else {
    sweepPhase = 0f
    windPhase = 0f
  }

  val safeFrame = frameIndex.coerceIn(0, maxFrames - 1)
  val sampled = remember(grid, safeFrame, inspectedNorm) {
    sampleGridAt(grid, safeFrame, inspectedNorm.x, inspectedNorm.y)
  }

  val mapBackdrop =
    if (colors.isDark) Color(0xFF0A111D) else Color(0xFF101826)
  val gridLineColor = Color(0xFF283852)

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Box(
      modifier =
        Modifier.fillMaxWidth()
          .height(mapHeight)
          .clip(RoundedCornerShape(22.dp))
          .background(mapBackdrop)
          .border(1.2.dp, colors.surfaceBorder, RoundedCornerShape(22.dp))
          .testTag("radar_map_canvas")
          .onSizeChanged {
            canvasSize = Size(it.width.toFloat().coerceAtLeast(1f), it.height.toFloat().coerceAtLeast(1f))
          }
          .pointerInput(grid.cityId) {
            detectTransformGestures { _, panChange, zoomChange, _ ->
              val nextZoom = (zoom * zoomChange).coerceIn(1f, 3.2f)
              val maxPanX = (canvasSize.width * (nextZoom - 1f)) * 0.5f
              val maxPanY = (canvasSize.height * (nextZoom - 1f)) * 0.5f
              zoom = nextZoom
              pan =
                Offset(
                  x = (pan.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                  y = (pan.y + panChange.y).coerceIn(-maxPanY, maxPanY),
                )
            }
          }
          .pointerInput(grid.cityId) {
            detectTapGestures { tapOffset ->
              val normX =
                ((tapOffset.x - canvasSize.width * 0.5f - pan.x) / (canvasSize.width * zoom) + 0.5f)
                  .coerceIn(0.02f, 0.98f)
              val normY =
                ((tapOffset.y - canvasSize.height * 0.5f - pan.y) / (canvasSize.height * zoom) + 0.5f)
                  .coerceIn(0.02f, 0.98f)
              inspectedNorm = Offset(normX, normY)
              if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              onTick()
            }
          }
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        clipRect {
          val w = size.width
          val h = size.height

          fun mapToScreen(nx: Float, ny: Float): Offset {
            val sx = w * 0.5f + (nx - 0.5f) * w * zoom + pan.x
            val sy = h * 0.5f + (ny - 0.5f) * h * zoom + pan.y
            return Offset(sx, sy)
          }

          // 1. Cartographic latitude/longitude reference grid & range rings
          val gridDivs = 6
          for (i in 1 until gridDivs) {
            val f = i / gridDivs.toFloat()
            val vStart = mapToScreen(f, 0f)
            val vEnd = mapToScreen(f, 1f)
            drawLine(gridLineColor.copy(alpha = 0.55f), vStart, vEnd, strokeWidth = 1.dp.toPx())

            val hStart = mapToScreen(0f, f)
            val hEnd = mapToScreen(1f, f)
            drawLine(gridLineColor.copy(alpha = 0.55f), hStart, hEnd, strokeWidth = 1.dp.toPx())
          }

          // Subtle topographic contour rings around the city
          val centerPt = mapToScreen(0.5f, 0.5f)
          listOf(0.18f, 0.34f, 0.50f).forEach { ringFrac ->
            drawCircle(
              color = gridLineColor.copy(alpha = 0.7f),
              radius = minOf(w, h) * ringFrac * zoom,
              center = centerPt,
              style = Stroke(width = 1.dp.toPx()),
            )
          }

          // 2. Active Weather Radar Layer
          when (layer) {
            RadarLayer.PRECIPITATION -> {
              drawPrecipitationField(
                grid = grid,
                frame = safeFrame,
                sweepPhase = sweepPhase,
                mapToScreen = ::mapToScreen,
                zoom = zoom,
              )
            }

            RadarLayer.CLOUD_COVER -> {
              drawCloudCoverField(
                grid = grid,
                frame = safeFrame,
                driftPhase = windPhase,
                mapToScreen = ::mapToScreen,
                zoom = zoom,
              )
            }

            RadarLayer.WIND -> {
              drawWindFlowField(
                grid = grid,
                frame = safeFrame,
                flowPhase = windPhase,
                mapToScreen = ::mapToScreen,
                zoom = zoom,
              )
            }
          }

          // 3. Center city beacon pin
          val beaconPulse = 8.dp.toPx() + sweepPhase * 16.dp.toPx()
          drawCircle(
            color = colors.sculptSun.copy(alpha = (1f - sweepPhase) * 0.55f),
            radius = beaconPulse,
            center = centerPt,
          )
          drawCircle(color = Color.White, radius = 6.dp.toPx(), center = centerPt)
          drawCircle(color = colors.sculptSun, radius = 4.dp.toPx(), center = centerPt)

          // 4. Inspected coordinate crosshair
          val inspectPt = mapToScreen(inspectedNorm.x, inspectedNorm.y)
          drawCircle(
            color = Color(0xFF1FA2FF),
            radius = 9.dp.toPx(),
            center = inspectPt,
            style = Stroke(width = 2.dp.toPx()),
          )
          drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = inspectPt)
        }
      }

      // Top-left live telemetry badge for tapped coordinate
      Row(
        modifier =
          Modifier.align(Alignment.TopStart)
            .padding(10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xCC0D131F))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        val readout =
          when (layer) {
            RadarLayer.PRECIPITATION ->
              String.format(Locale.US, "%.1f mm/h", sampled.precipMm)
            RadarLayer.CLOUD_COVER ->
              "${sampled.cloudPct.roundToInt()}% cloud cover"
            RadarLayer.WIND ->
              "${UnitFormatter.formatWind(sampled.windKmh, useMph)} ${UnitFormatter.windUnitLabel(useMph)} ${UnitFormatter.cardinalDirection(sampled.windDirDeg)}"
          }
        Text(
          text = readout,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = Color.White,
        )
        Text(
          text = String.format(Locale.US, "%.2f°, %.2f°", sampled.lat, sampled.lon),
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFF94A3B8),
        )
      }

      // Top-right compass + recenter button
      Row(
        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(32.dp)
              .clip(CircleShape)
              .background(Color(0xCC0D131F))
              .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "N",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colors.sculptSun,
          )
        }
        if (zoom > 1.05f || pan != Offset.Zero) {
          Box(
            modifier =
              Modifier.minimumInteractiveComponentSize()
                .size(32.dp)
                .clip(CircleShape)
                .background(Color(0xCC0D131F))
                .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .clickable {
                  zoom = 1f
                  pan = Offset.Zero
                  inspectedNorm = Offset(0.5f, 0.5f)
                }
                .testTag("recenter_radar_button"),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.CenterFocusStrong,
              contentDescription = "Recenter map",
              tint = Color.White,
              modifier = Modifier.size(16.dp),
            )
          }
        }
      }

      // Bottom-left scale indicator & city label
      Row(
        modifier =
          Modifier.align(Alignment.BottomStart)
            .padding(10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xB30D131F))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier =
            Modifier.width(26.dp)
              .height(2.dp)
              .background(Color.White.copy(alpha = 0.85f))
        )
        Text(
          text = "${(100 / zoom).roundToInt()} km",
          style = MaterialTheme.typography.labelSmall,
          color = Color.White,
        )
      }

      // Bottom-right active frame timestamp pill
      Box(
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .padding(10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xCC0D131F))
            .padding(horizontal = 9.dp, vertical = 4.dp)
      ) {
        Text(
          text = grid.timeLabels.getOrElse(safeFrame) { "Now" },
          style = MaterialTheme.typography.labelMedium,
          color = Color(0xFF38BDF8),
        )
      }
    }

    // Play/Pause + Time-Lapse Frame Scrubber
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(colors.backgroundDeep.copy(alpha = 0.68f))
          .padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .size(36.dp)
            .clip(CircleShape)
            .background(colors.accent)
            .clickable {
              isPlaying = !isPlaying
              onTick()
            }
            .testTag("radar_play_pause_button"),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (isPlaying) "Pause radar animation" else "Play radar animation",
          tint = colors.onAccent,
          modifier = Modifier.size(18.dp),
        )
      }

      Slider(
        value = safeFrame.toFloat(),
        onValueChange = { valFloat ->
          isPlaying = false
          val next = valFloat.roundToInt().coerceIn(0, maxFrames - 1)
          if (next != frameIndex) {
            frameIndex = next
            if (hapticsEnabled) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onTick()
          }
        },
        valueRange = 0f..(maxFrames - 1).coerceAtLeast(1).toFloat(),
        modifier = Modifier.weight(1f).testTag("radar_timeline_slider"),
        colors =
          SliderDefaults.colors(
            thumbColor = colors.accent,
            activeTrackColor = colors.accent,
            inactiveTrackColor = colors.surfaceBorder,
          ),
      )

      Text(
        text = grid.timeLabels.getOrElse(safeFrame) { "Now" },
        style = MaterialTheme.typography.labelMedium,
        color = colors.textPrimary,
      )
    }

    // Legend Bar
    RadarLegendBar(layer = layer, useMph = useMph)
  }
}

@Composable
private fun RadarLegendBar(layer: RadarLayer, useMph: Boolean) {
  val colors = SkyPopTheme.colors
  val (leftLabel, rightLabel, gradientColors) =
    when (layer) {
      RadarLayer.PRECIPITATION ->
        Triple(
          "0 mm/h",
          "10+ mm/h",
          listOf(Color(0xFF1FA2FF), Color(0xFF10B981), Color(0xFFFACC15), Color(0xFFFF2E43)),
        )
      RadarLayer.CLOUD_COVER ->
        Triple(
          "0% Clear",
          "100% Overcast",
          listOf(Color(0xFF1E293B), Color(0xFF64748B), Color(0xFFCBD5E1), Color(0xFFFFFFFF)),
        )
      RadarLayer.WIND ->
        Triple(
          if (useMph) "0 mph" else "0 km/h",
          if (useMph) "40+ mph" else "65+ km/h",
          listOf(Color(0xFF38BDF8), Color(0xFF34D399), Color(0xFFFBBF24), Color(0xFFFF2E43)),
        )
    }

  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(text = leftLabel, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
    Box(
      modifier =
        Modifier.weight(1f)
          .height(6.dp)
          .clip(RoundedCornerShape(999.dp))
          .background(Brush.horizontalGradient(gradientColors))
    )
    Text(text = rightLabel, style = MaterialTheme.typography.labelSmall, color = colors.textMuted)
  }
}

private fun DrawScope.drawPrecipitationField(
  grid: RadarGridData,
  frame: Int,
  sweepPhase: Float,
  mapToScreen: (Float, Float) -> Offset,
  zoom: Float,
) {
  val subDivs = 16
  for (iy in 0 until subDivs) {
    val ny = (iy + 0.5f) / subDivs.toFloat()
    for (ix in 0 until subDivs) {
      val nx = (ix + 0.5f) / subDivs.toFloat()
      val sample = sampleGridAt(grid, frame, nx, ny)
      if (sample.precipMm > 0.03) {
        val intensity = (sample.precipMm / 8.0).toFloat().coerceIn(0f, 1f)
        val cellColor =
          when {
            intensity < 0.25f -> Color(0xFF1FA2FF).copy(alpha = 0.26f + intensity * 0.8f)
            intensity < 0.55f -> Color(0xFF10B981).copy(alpha = 0.45f + intensity * 0.4f)
            intensity < 0.82f -> Color(0xFFFACC15).copy(alpha = 0.65f)
            else -> Color(0xFFFF2E43).copy(alpha = 0.78f)
          }
        val pt = mapToScreen(nx, ny)
        val rad = (size.minDimension / subDivs.toFloat()) * 1.15f * zoom
        drawCircle(
          brush = Brush.radialGradient(listOf(cellColor, Color.Transparent), center = pt, radius = rad),
          center = pt,
          radius = rad,
        )
      }
    }
  }

  // Animated radar sweep ring
  val center = mapToScreen(0.5f, 0.5f)
  val maxR = size.minDimension * 0.55f * zoom
  drawCircle(
    color = Color(0xFF1FA2FF).copy(alpha = (1f - sweepPhase) * 0.35f),
    radius = maxR * sweepPhase,
    center = center,
    style = Stroke(width = 2.dp.toPx()),
  )
}

private fun DrawScope.drawCloudCoverField(
  grid: RadarGridData,
  frame: Int,
  driftPhase: Float,
  mapToScreen: (Float, Float) -> Offset,
  zoom: Float,
) {
  val subDivs = 12
  for (iy in 0 until subDivs) {
    val ny = (iy + 0.5f) / subDivs.toFloat()
    for (ix in 0 until subDivs) {
      val nx = (ix + 0.5f) / subDivs.toFloat()
      val sample = sampleGridAt(grid, frame, nx, ny)
      val cover = (sample.cloudPct / 100.0).toFloat().coerceIn(0f, 1f)
      if (cover > 0.08f) {
        val driftShift = sin(driftPhase * 2f * PI + ix + iy).toFloat() * 0.012f
        val pt = mapToScreen(nx + driftShift, ny)
        val rad = (size.minDimension / subDivs.toFloat()) * (1.25f + cover * 0.55f) * zoom
        val cloudAlpha = (cover * 0.62f).coerceIn(0.06f, 0.68f)
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(Color(0xFFF1F5F9).copy(alpha = cloudAlpha), Color.Transparent),
              center = pt,
              radius = rad,
            ),
          center = pt,
          radius = rad,
        )
      }
    }
  }
}

private fun DrawScope.drawWindFlowField(
  grid: RadarGridData,
  frame: Int,
  flowPhase: Float,
  mapToScreen: (Float, Float) -> Offset,
  zoom: Float,
) {
  val rows = 6
  val cols = 7
  for (r in 0 until rows) {
    for (c in 0 until cols) {
      val baseNx = (c + 0.5f) / cols.toFloat()
      val baseNy = (r + 0.5f) / rows.toFloat()
      val sample = sampleGridAt(grid, frame, baseNx, baseNy)

      // Meteorological wind direction = FROM angle, so air flows toward (dir + 180)
      val toRad = ((sample.windDirDeg + 180.0) * PI / 180.0)
      val dx = sin(toRad).toFloat()
      val dy = -cos(toRad).toFloat()

      val speedNorm = (sample.windKmh / 55.0).toFloat().coerceIn(0.12f, 1f)
      val animOffset = ((flowPhase + (r * 0.17f + c * 0.23f)) % 1f) - 0.5f
      val travel = 0.08f * (0.5f + speedNorm)

      val nx = baseNx + dx * animOffset * travel
      val ny = baseNy + dy * animOffset * travel

      val tailLen = 14.dp.toPx() * (0.6f + speedNorm * 1.1f) * zoom.coerceAtMost(1.8f)
      val head = mapToScreen(nx, ny)
      val tail = Offset(head.x - dx * tailLen, head.y - dy * tailLen)

      val alphaFade = (1f - kotlin.math.abs(animOffset * 2f)).coerceIn(0.2f, 0.95f)
      val windColor =
        when {
          speedNorm < 0.3f -> Color(0xFF38BDF8)
          speedNorm < 0.6f -> Color(0xFF34D399)
          speedNorm < 0.85f -> Color(0xFFFBBF24)
          else -> Color(0xFFFF2E43)
        }.copy(alpha = alphaFade)

      drawLine(
        color = windColor,
        start = tail,
        end = head,
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round,
      )
      drawCircle(color = Color.White.copy(alpha = alphaFade), radius = 2.2.dp.toPx(), center = head)
    }
  }
}

private fun sampleGridAt(
  grid: RadarGridData,
  frameIndex: Int,
  nx: Float,
  ny: Float,
): SampledRadarCell {
  val rows = grid.rows.coerceAtLeast(2)
  val cols = grid.cols.coerceAtLeast(2)

  val gx = nx.coerceIn(0f, 1f) * (cols - 1)
  val gy = ny.coerceIn(0f, 1f) * (rows - 1)

  val c0 = gx.toInt().coerceIn(0, cols - 2)
  val r0 = gy.toInt().coerceIn(0, rows - 2)
  val c1 = c0 + 1
  val r1 = r0 + 1
  val tx = (gx - c0).toDouble()
  val ty = (gy - r0).toDouble()

  fun pointAt(r: Int, c: Int) = grid.points.getOrNull(r * cols + c)

  val p00 = pointAt(r0, c0)
  val p10 = pointAt(r0, c1)
  val p01 = pointAt(r1, c0)
  val p11 = pointAt(r1, c1)

  fun bilerp(v00: Double, v10: Double, v01: Double, v11: Double): Double {
    val top = v00 * (1.0 - tx) + v10 * tx
    val bot = v01 * (1.0 - tx) + v11 * tx
    return top * (1.0 - ty) + bot * ty
  }

  val precip =
    bilerp(
      p00?.hourlyPrecipMm?.getOrNull(frameIndex) ?: 0.0,
      p10?.hourlyPrecipMm?.getOrNull(frameIndex) ?: 0.0,
      p01?.hourlyPrecipMm?.getOrNull(frameIndex) ?: 0.0,
      p11?.hourlyPrecipMm?.getOrNull(frameIndex) ?: 0.0,
    )

  val cloud =
    bilerp(
      (p00?.hourlyCloudPct?.getOrNull(frameIndex) ?: 0).toDouble(),
      (p10?.hourlyCloudPct?.getOrNull(frameIndex) ?: 0).toDouble(),
      (p01?.hourlyCloudPct?.getOrNull(frameIndex) ?: 0).toDouble(),
      (p11?.hourlyCloudPct?.getOrNull(frameIndex) ?: 0).toDouble(),
    )

  val wind =
    bilerp(
      p00?.hourlyWindKmh?.getOrNull(frameIndex) ?: 0.0,
      p10?.hourlyWindKmh?.getOrNull(frameIndex) ?: 0.0,
      p01?.hourlyWindKmh?.getOrNull(frameIndex) ?: 0.0,
      p11?.hourlyWindKmh?.getOrNull(frameIndex) ?: 0.0,
    )

  // Interpolate wind direction via unit vector components to avoid 359° -> 0° wrap artifacts
  fun sinComp(deg: Int) = sin(deg * PI / 180.0)
  fun cosComp(deg: Int) = cos(deg * PI / 180.0)

  val d00 = p00?.hourlyWindDirDeg?.getOrNull(frameIndex) ?: 0
  val d10 = p10?.hourlyWindDirDeg?.getOrNull(frameIndex) ?: 0
  val d01 = p01?.hourlyWindDirDeg?.getOrNull(frameIndex) ?: 0
  val d11 = p11?.hourlyWindDirDeg?.getOrNull(frameIndex) ?: 0

  val avgSin = bilerp(sinComp(d00), sinComp(d10), sinComp(d01), sinComp(d11))
  val avgCos = bilerp(cosComp(d00), cosComp(d10), cosComp(d01), cosComp(d11))
  val dirDeg = (((atan2(avgSin, avgCos) * 180.0 / PI) + 360.0) % 360.0).roundToInt()

  val lat = grid.centerLat + (0.5 - ny) * grid.spanLatDeg
  val lon = grid.centerLon + (nx - 0.5) * grid.spanLonDeg

  return SampledRadarCell(
    lat = lat,
    lon = lon,
    precipMm = precip,
    cloudPct = cloud,
    windKmh = wind,
    windDirDeg = dirDeg,
  )
}
