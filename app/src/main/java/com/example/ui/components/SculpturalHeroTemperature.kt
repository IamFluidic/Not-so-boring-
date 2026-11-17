package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Rect as AndroidRect
import android.graphics.RectF as AndroidRectF
import android.graphics.Typeface
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateOffsetAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.FeelsLikeResult
import com.example.data.model.UnitFormatter
import com.example.data.model.WeatherCondition
import com.example.ui.theme.AntonFontFamily
import com.example.ui.theme.AtmosphereLighting
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OswaldFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.SkyPopTheme
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.WeatherSkin
import kotlin.math.roundToInt

/**
 * Pure math mapping accelerometer and drag tilt into 3D perspective rotation, parallax extrusion,
 * and dynamic key-light shifts for the sculptural hero temperature numeral.
 */
object HeroTemperatureTiltMath {
  data class TiltTransform(
    val rotationZDeg: Float,
    val rotationYDeg: Float,
    val rotationXDeg: Float,
    val translationX: Float,
    val translationY: Float,
    val extrusionDirX: Float,
    val extrusionDirY: Float,
    val lightKeyX: Float,
    val lightKeyY: Float,
  )

  fun compute(
    sensorTiltX: Float,
    sensorTiltY: Float,
    dragTiltX: Float = 0f,
    dragTiltY: Float = 0f,
    baseKeyLightX: Float = -0.35f,
    baseKeyLightY: Float = -0.75f,
  ): TiltTransform {
    val normDragX = (dragTiltX / 48f).coerceIn(-1f, 1f)
    val normDragY = (dragTiltY / 36f).coerceIn(-1f, 1f)
    val combinedX = (sensorTiltX + (normDragX * 0.85f)).coerceIn(-1.25f, 1.25f)
    val combinedY = (sensorTiltY + (normDragY * 0.85f)).coerceIn(-1.25f, 1.25f)

    // Tilting or dragging right (combinedX > 0) rolls the numeral slightly clockwise and turns its 3D face right
    val rotationZDeg = (combinedX * 7.5f).coerceIn(-10f, 10f)
    val rotationYDeg = (combinedX * 15f).coerceIn(-18f, 18f)
    val rotationXDeg = (-combinedY * 9.5f).coerceIn(-12f, 12f)

    // Physical sway matching the sun/moon drag displacement + subtle device tilt sway
    val translationX = (sensorTiltX * 10f) + (dragTiltX * 0.82f)
    val translationY = (sensorTiltY * 6f) + (dragTiltY * 0.82f)

    // Extrusion side-walls reveal opposite to the viewer's perspective tilt + opposite the key light
    val extrusionDirX = (-baseKeyLightX * 0.65f - combinedX * 0.88f).coerceIn(-1.45f, 1.45f)
    val extrusionDirY = (-baseKeyLightY * 0.65f + (1f - combinedY * 0.55f) * 0.45f).coerceIn(0.25f, 1.48f)

    // Quantize light shifts (~8 steps) so bevel speculars react to significant tilt/drag without per-frame bitmap churn
    val shiftedLightX = (baseKeyLightX - combinedX * 0.48f).coerceIn(-0.95f, 0.95f)
    val shiftedLightY = (baseKeyLightY - combinedY * 0.36f).coerceIn(-0.95f, 0.95f)
    val quantizedLightX = (shiftedLightX * 7f).roundToInt() / 7f
    val quantizedLightY = (shiftedLightY * 7f).roundToInt() / 7f

    return TiltTransform(
      rotationZDeg = rotationZDeg,
      rotationYDeg = rotationYDeg,
      rotationXDeg = rotationXDeg,
      translationX = translationX,
      translationY = translationY,
      extrusionDirX = extrusionDirX,
      extrusionDirY = extrusionDirY,
      lightKeyX = quantizedLightX,
      lightKeyY = quantizedLightY,
    )
  }
}

@Composable
fun SculpturalHeroTemperature(
  tempC: Double,
  feelsLikeResult: FeelsLikeResult,
  condition: WeatherCondition,
  isDay: Boolean,
  useFahrenheit: Boolean,
  showFeelsLike: Boolean,
  hapticsEnabled: Boolean,
  onToggleFeelsLike: () -> Unit,
  modifier: Modifier = Modifier,
  atmosphere: AtmosphereLighting = SkyPopTheme.atmosphere,
  sensorTiltX: Float = 0f,
  sensorTiltY: Float = 0f,
  dragTiltOffset: Offset = Offset.Zero,
  onDragDelta: ((Offset) -> Unit)? = null,
  onDragReset: (() -> Unit)? = null,
) {
  val colors = SkyPopTheme.colors
  val skin = colors.skin
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  val context = LocalContext.current
  val density = LocalDensity.current

  var localDragTilt by remember { mutableStateOf(Offset.Zero) }
  val targetDragOffset = if (onDragDelta != null) dragTiltOffset else localDragTilt
  val smoothDragTilt by
    animateOffsetAsState(
      targetValue = targetDragOffset,
      animationSpec =
        spring(
          dampingRatio = Spring.DampingRatioMediumBouncy,
          stiffness = Spring.StiffnessLow,
        ),
      label = "hero_drag_tilt",
    )

  val smoothTiltX by
    animateFloatAsState(
      targetValue = sensorTiltX,
      animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
      label = "hero_tilt_x",
    )
  val smoothTiltY by
    animateFloatAsState(
      targetValue = sensorTiltY,
      animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
      label = "hero_tilt_y",
    )

  val tiltTransform =
    HeroTemperatureTiltMath.compute(
      sensorTiltX = smoothTiltX,
      sensorTiltY = smoothTiltY,
      dragTiltX = smoothDragTilt.x,
      dragTiltY = smoothDragTilt.y,
      baseKeyLightX = atmosphere.keyLightX,
      baseKeyLightY = atmosphere.keyLightY,
    )

  // Quantize animated theme colors slightly for the CPU bevel shader key so 650ms theme cross-fades
  // don't re-run pixel shading on every single animation frame.
  val shaderKeyTop = (atmosphere.heroNumeralTop.toArgb() ushr 4) and 0x0FFF0FFF
  val shaderKeyRim = (atmosphere.heroRimHighlight.toArgb() ushr 4) and 0x0FFF0FFF

  val skinTypeface =
    remember(context, skin) {
      val fontRes =
        when (skin) {
          WeatherSkin.SUNLIT_CLAY -> R.font.anton
          WeatherSkin.MIDNIGHT_ARCADE -> R.font.jetbrains_mono
          WeatherSkin.MATCHA_MIST -> R.font.plus_jakarta_sans
          WeatherSkin.COBALT_STUDIO -> R.font.oswald
        }
      val base = runCatching { ResourcesCompat.getFont(context, fontRes) }.getOrNull()
      when {
        base == null -> Typeface.DEFAULT_BOLD
        skin == WeatherSkin.SUNLIT_CLAY -> base
        else -> Typeface.create(base, Typeface.BOLD)
      }
    }

  val bevelProfile =
    when (skin) {
      WeatherSkin.SUNLIT_CLAY -> BevelProfile.CHISELED_PRISM
      WeatherSkin.MIDNIGHT_ARCADE -> BevelProfile.STEPPED_NEON
      WeatherSkin.MATCHA_MIST -> BevelProfile.SOFT_CERAMIC_DOME
      WeatherSkin.COBALT_STUDIO -> BevelProfile.CHISELED_PRISM
    }

  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (isPressed) 0.96f else 1f,
    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
    label = "hero_temp_press",
  )

  val displayTempC = if (showFeelsLike) feelsLikeResult.feelsLikeC else tempC
  val tempInt = UnitFormatter.formatTemp(displayTempC, useFahrenheit)

  Column(
    modifier = modifier.fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxWidth()
          .weight(1f, fill = false)
          .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
            rotationZ = tiltTransform.rotationZDeg
            rotationY = tiltTransform.rotationYDeg
            rotationX = tiltTransform.rotationXDeg
            translationX = tiltTransform.translationX * density.density
            translationY = tiltTransform.translationY * density.density
            cameraDistance = 16f * density.density
          }
          .pointerInput(onDragDelta, onDragReset) {
            detectDragGestures(
              onDragEnd = {
                if (onDragReset != null) onDragReset() else localDragTilt = Offset.Zero
              },
              onDragCancel = {
                if (onDragReset != null) onDragReset() else localDragTilt = Offset.Zero
              },
              onDrag = { _, dragAmount ->
                if (onDragDelta != null) {
                  onDragDelta(dragAmount)
                } else {
                  localDragTilt =
                    Offset(
                      x = (localDragTilt.x + dragAmount.x * 0.45f).coerceIn(-48f, 48f),
                      y = (localDragTilt.y + dragAmount.y * 0.45f).coerceIn(-36f, 36f),
                    )
                }
              },
            )
          }
          .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = {
              HapticDetents.engageScrubber(view, haptic, hapticsEnabled)
              onToggleFeelsLike()
            },
          ),
      contentAlignment = Alignment.Center,
    ) {
      val maxWidthPx =
        if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat()
        else with(density) { 320.dp.toPx() }
      val maxHeightPx =
        if (constraints.hasBoundedHeight) constraints.maxHeight.toFloat()
        else with(density) { 290.dp.toPx() }

      AnimatedContent(
        targetState = Pair(tempInt, skin),
        transitionSpec = {
          (fadeIn(animationSpec = tween(240, easing = FastOutSlowInEasing)) +
            scaleIn(
              initialScale = 0.94f,
              animationSpec = tween(240, easing = FastOutSlowInEasing),
            ))
            .togetherWith(
              fadeOut(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                scaleOut(
                  targetScale = 1.03f,
                  animationSpec = tween(180, easing = FastOutSlowInEasing),
                )
            )
            .using(SizeTransform(clip = false))
        },
        label = "sculpt_temp",
      ) { (value, activeSkin) ->
        val text = value.toString()
        val geometry =
          remember(text, maxWidthPx.toInt(), maxHeightPx.toInt(), skinTypeface, bevelProfile) {
            BeveledNumeralRenderer.buildGeometry(
              text = text,
              typeface = skinTypeface,
              maxBoxWidthPx = maxWidthPx,
              maxBoxHeightPx = maxHeightPx,
              profile = bevelProfile,
            )
          }

        if (geometry != null) {
          val shadedBitmap =
            remember(geometry) {
              Bitmap.createBitmap(
                geometry.fieldWidth,
                geometry.fieldHeight,
                Bitmap.Config.ARGB_8888,
              )
            }
          DisposableEffect(shadedBitmap) {
            onDispose {
              if (!shadedBitmap.isRecycled) {
                shadedBitmap.recycle()
              }
            }
          }
          val pixelBuffer =
            remember(geometry) { IntArray(geometry.fieldWidth * geometry.fieldHeight) }

          remember(
            geometry,
            activeSkin,
            colors.isDark,
            shaderKeyTop,
            shaderKeyRim,
            tiltTransform.lightKeyX,
            tiltTransform.lightKeyY,
          ) {
            BeveledNumeralRenderer.shadeIntoBitmap(
              geometry = geometry,
              bitmap = shadedBitmap,
              pixelBuffer = pixelBuffer,
              skin = activeSkin,
              isDark = colors.isDark,
              topColor = atmosphere.heroNumeralTop,
              midColor = atmosphere.heroNumeralMid,
              bottomColor = atmosphere.heroNumeralBottom,
              rimHighlight = atmosphere.heroRimHighlight,
              deepShadow = atmosphere.heroCastShadow,
              accentColor = colors.accent,
              secondaryAccent = colors.secondaryAccent,
              keyLightX = tiltTransform.lightKeyX,
              keyLightY = tiltTransform.lightKeyY,
            )
            true
          }

          val widthDp = with(density) { geometry.renderWidth.toDp() }
          val heightDp = with(density) { geometry.renderHeight.toDp() }
          val srcRect =
            remember(geometry) {
              AndroidRect(
                geometry.marginPx,
                geometry.marginPx,
                geometry.fieldWidth - geometry.marginPx,
                geometry.fieldHeight - geometry.marginPx,
              )
            }
          val dstRect =
            remember(geometry) {
              AndroidRectF(0f, 0f, geometry.renderWidth, geometry.renderHeight)
            }
          val bitmapPaint =
            remember {
              AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG or AndroidPaint.FILTER_BITMAP_FLAG)
            }
          val shadowPaint =
            remember {
              AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                style = AndroidPaint.Style.FILL
              }
            }
          val outlinePaint =
            remember {
              AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                style = AndroidPaint.Style.STROKE
                strokeJoin = AndroidPaint.Join.ROUND
              }
            }

          Canvas(
            modifier =
              Modifier.size(width = widthDp, height = heightDp)
                .semantics { contentDescription = "$value degrees" }
                .testTag("hero_temperature_text")
          ) {
            val w = size.width
            val h = size.height
            val extDirX = tiltTransform.extrusionDirX
            val extDirY = tiltTransform.extrusionDirY
            val maxExtrudePx = 11.dp.toPx()

            drawIntoCanvas { canvas ->
              val native: AndroidCanvas = canvas.nativeCanvas

              when (activeSkin) {
                WeatherSkin.SUNLIT_CLAY -> {
                  // 1. Soft ambient ground cast shadow
                  val castColor =
                    if (colors.isDark) atmosphere.heroCastShadow.copy(alpha = 0.62f)
                    else atmosphere.floorShadowColor.copy(alpha = 0.38f)
                  shadowPaint.color = castColor.toArgb()
                  native.save()
                  native.translate(extDirX * maxExtrudePx * 1.38f, extDirY * maxExtrudePx * 1.48f)
                  native.drawPath(geometry.renderPath, shadowPaint)
                  native.restore()

                  // 2. Contact shadow just behind the 3D block base
                  shadowPaint.color = atmosphere.heroCastShadow.copy(alpha = if (colors.isDark) 0.78f else 0.50f).toArgb()
                  native.save()
                  native.translate(extDirX * maxExtrudePx * 1.08f, extDirY * maxExtrudePx * 1.12f)
                  native.drawPath(geometry.renderPath, shadowPaint)
                  native.restore()

                  // 3. Multi-layered physical 3D block extrusion (back-to-front)
                  val steps = 7
                  val backExtrudeColor = lerp(atmosphere.heroNumeralBottom, atmosphere.heroCastShadow, 0.72f)
                  val frontExtrudeColor = lerp(atmosphere.heroNumeralMid, atmosphere.heroCastShadow, 0.38f)
                  for (step in steps downTo 1) {
                    val t = step.toFloat() / steps.toFloat()
                    val sliceColor = lerp(frontExtrudeColor, backExtrudeColor, t).copy(alpha = 1f)
                    shadowPaint.color = sliceColor.toArgb()
                    native.save()
                    native.translate(extDirX * maxExtrudePx * t, extDirY * maxExtrudePx * t)
                    native.drawPath(geometry.renderPath, shadowPaint)
                    native.restore()
                  }
                }

                WeatherSkin.MIDNIGHT_ARCADE -> {
                  // Deep cyber-chassis 3D extrusion + outer neon cyan halo bloom
                  val steps = 6
                  for (step in steps downTo 1) {
                    val t = step.toFloat() / steps.toFloat()
                    val sliceColor = lerp(Color(0xFF0A1426), colors.secondaryAccent.copy(alpha = 0.75f), 1f - t)
                    shadowPaint.color = sliceColor.toArgb()
                    native.save()
                    native.translate(extDirX * maxExtrudePx * 0.9f * t, extDirY * maxExtrudePx * 0.9f * t)
                    native.drawPath(geometry.renderPath, shadowPaint)
                    native.restore()
                  }

                  outlinePaint.color = colors.accent.copy(alpha = 0.40f).toArgb()
                  outlinePaint.strokeWidth = 8.dp.toPx()
                  native.drawPath(geometry.renderPath, outlinePaint)
                  outlinePaint.color = colors.accent.copy(alpha = 0.82f).toArgb()
                  outlinePaint.strokeWidth = 2.6.dp.toPx()
                  native.drawPath(geometry.renderPath, outlinePaint)
                }

                WeatherSkin.MATCHA_MIST -> {
                  // Soft warm botanical clay drop shadow + glazed porcelain 3D base stack
                  shadowPaint.color = colors.surfaceShadow.copy(alpha = 0.52f).toArgb()
                  native.save()
                  native.translate(extDirX * maxExtrudePx * 1.35f, extDirY * maxExtrudePx * 1.40f)
                  native.drawPath(geometry.renderPath, shadowPaint)
                  native.restore()

                  val steps = 6
                  val ceramicBaseDark = Color(0xFF0E2418)
                  val ceramicBaseMid = Color(0xFF1F4631)
                  for (step in steps downTo 1) {
                    val t = step.toFloat() / steps.toFloat()
                    shadowPaint.color = lerp(ceramicBaseMid, ceramicBaseDark, t).toArgb()
                    native.save()
                    native.translate(extDirX * maxExtrudePx * 0.85f * t, extDirY * maxExtrudePx * 0.85f * t)
                    native.drawPath(geometry.renderPath, shadowPaint)
                    native.restore()
                  }
                }

                WeatherSkin.COBALT_STUDIO -> {
                  // Stepped isometric coral extrusion block + blueprint crosshair registration marks
                  val stepX = (5.5.dp.toPx() + extDirX * 4.dp.toPx())
                  val stepY = (5.5.dp.toPx() + extDirY * 4.dp.toPx())
                  val steps = 6
                  for (step in steps downTo 1) {
                    val t = step.toFloat() / steps.toFloat()
                    shadowPaint.color = lerp(colors.accent, Color(0xFF091945), (t - 0.5f).coerceAtLeast(0f)).copy(alpha = 0.94f).toArgb()
                    native.save()
                    native.translate(stepX * t, stepY * t)
                    native.drawPath(geometry.renderPath, shadowPaint)
                    native.restore()
                  }

                  outlinePaint.color = colors.secondaryAccent.copy(alpha = 0.82f).toArgb()
                  outlinePaint.strokeWidth = 1.8.dp.toPx()
                  native.save()
                  native.translate(stepX, stepY)
                  native.drawPath(geometry.renderPath, outlinePaint)
                  native.restore()
                }
              }

              // Razor-sharp vector clip containing the skin-specific 3D surface shading
              if (!shadedBitmap.isRecycled) {
                native.save()
                native.clipPath(geometry.renderPath)
                native.drawBitmap(shadedBitmap, srcRect, dstRect, bitmapPaint)
                native.restore()
              }

              // Crisp top-edge rim specular highlight that catches the light as the numeral tilts
              val rimColor =
                when (activeSkin) {
                  WeatherSkin.SUNLIT_CLAY -> atmosphere.heroRimHighlight.copy(alpha = if (colors.isDark) 0.55f else 0.72f)
                  WeatherSkin.MIDNIGHT_ARCADE -> Color.White.copy(alpha = 0.65f)
                  WeatherSkin.MATCHA_MIST -> Color(0xFFF8FDEC).copy(alpha = 0.62f)
                  WeatherSkin.COBALT_STUDIO -> Color.White.copy(alpha = 0.70f)
                }
              outlinePaint.color = rimColor.toArgb()
              outlinePaint.strokeWidth = 1.4.dp.toPx()
              native.drawPath(geometry.renderPath, outlinePaint)
            }

            // Blueprint corner registration crosshairs for Cobalt Studio
            if (activeSkin == WeatherSkin.COBALT_STUDIO) {
              val tick = 8.dp.toPx()
              val tickColor = colors.secondaryAccent.copy(alpha = 0.65f)
              val corners =
                listOf(
                  Offset(0f, 0f),
                  Offset(w, 0f),
                  Offset(0f, h),
                  Offset(w, h),
                )
              corners.forEach { pt ->
                drawLine(
                  color = tickColor,
                  start = Offset(pt.x - tick * 0.5f, pt.y),
                  end = Offset(pt.x + tick * 0.5f, pt.y),
                  strokeWidth = 1.4.dp.toPx(),
                  cap = StrokeCap.Square,
                )
                drawLine(
                  color = tickColor,
                  start = Offset(pt.x, pt.y - tick * 0.5f),
                  end = Offset(pt.x, pt.y + tick * 0.5f),
                  strokeWidth = 1.4.dp.toPx(),
                  cap = StrokeCap.Square,
                )
              }
            }
          }
        } else {
          val fallbackFamily =
            when (activeSkin) {
              WeatherSkin.SUNLIT_CLAY -> AntonFontFamily
              WeatherSkin.MIDNIGHT_ARCADE -> JetBrainsMonoFontFamily
              WeatherSkin.MATCHA_MIST -> PlusJakartaFontFamily
              WeatherSkin.COBALT_STUDIO -> OswaldFontFamily
            }
          Text(
            text = text,
            style =
              TextStyle(
                fontFamily = fallbackFamily,
                fontWeight = FontWeight.Black,
                fontSize = 164.sp,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
              ),
            color = atmosphere.heroNumeralMid,
            maxLines = 1,
            modifier = Modifier.testTag("hero_temperature_text"),
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    val conditionFamily =
      when (skin) {
        WeatherSkin.SUNLIT_CLAY -> SpaceGroteskFontFamily
        WeatherSkin.MIDNIGHT_ARCADE -> JetBrainsMonoFontFamily
        WeatherSkin.MATCHA_MIST -> PlusJakartaFontFamily
        WeatherSkin.COBALT_STUDIO -> OswaldFontFamily
      }
    val conditionText =
      when (skin) {
        WeatherSkin.COBALT_STUDIO ->
          (if (showFeelsLike) "FEELS LIKE · ${condition.label}" else condition.label).uppercase()
        else -> if (showFeelsLike) "Feels Like · ${condition.label}" else condition.label
      }

    Text(
      text = conditionText,
      style =
        TextStyle(
          fontFamily = conditionFamily,
          fontWeight = FontWeight.ExtraBold,
          fontSize = if (skin == WeatherSkin.MIDNIGHT_ARCADE) 22.sp else 26.sp,
          letterSpacing = if (skin == WeatherSkin.COBALT_STUDIO) 1.8.sp else (-0.4).sp,
          platformStyle = PlatformTextStyle(includeFontPadding = false),
        ),
      color = colors.textPrimary,
      maxLines = 1,
      modifier = Modifier.testTag("hero_condition_label"),
    )
  }
}

