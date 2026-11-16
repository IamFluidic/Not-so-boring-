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
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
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
import com.example.ui.theme.SkyPopTheme
import com.example.ui.theme.SpaceGroteskFontFamily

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
) {
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  val context = LocalContext.current
  val density = LocalDensity.current

  val antonTypeface =
    remember(context) {
      runCatching { ResourcesCompat.getFont(context, R.font.anton) }.getOrNull()
        ?: Typeface.DEFAULT_BOLD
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
        targetState = tempInt,
        transitionSpec = {
          (fadeIn(animationSpec = tween(220, easing = FastOutSlowInEasing)) +
            scaleIn(
              initialScale = 0.95f,
              animationSpec = tween(220, easing = FastOutSlowInEasing),
            ))
            .togetherWith(
              fadeOut(animationSpec = tween(170, easing = FastOutSlowInEasing)) +
                scaleOut(
                  targetScale = 1.03f,
                  animationSpec = tween(170, easing = FastOutSlowInEasing),
                )
            )
            .using(SizeTransform(clip = false))
        },
        label = "sculpt_temp",
      ) { value ->
        val text = value.toString()
        val geometry =
          remember(text, maxWidthPx.toInt(), maxHeightPx.toInt(), antonTypeface) {
            BeveledNumeralRenderer.buildGeometry(
              text = text,
              typeface = antonTypeface,
              maxBoxWidthPx = maxWidthPx,
              maxBoxHeightPx = maxHeightPx,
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
          val pixelBuffer =
            remember(geometry) { IntArray(geometry.fieldWidth * geometry.fieldHeight) }

          remember(
            geometry,
            atmosphere.heroNumeralTop,
            atmosphere.heroNumeralMid,
            atmosphere.heroNumeralBottom,
            atmosphere.heroRimHighlight,
            atmosphere.heroCastShadow,
            atmosphere.keyLightX,
            atmosphere.keyLightY,
          ) {
            BeveledNumeralRenderer.shadeIntoBitmap(
              geometry = geometry,
              bitmap = shadedBitmap,
              pixelBuffer = pixelBuffer,
              topColor = atmosphere.heroNumeralTop,
              midColor = atmosphere.heroNumeralMid,
              bottomColor = atmosphere.heroNumeralBottom,
              rimHighlight = atmosphere.heroRimHighlight,
              deepShadow = atmosphere.heroCastShadow,
              keyLightX = atmosphere.keyLightX,
              keyLightY = atmosphere.keyLightY,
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

          Canvas(
            modifier =
              Modifier.size(width = widthDp, height = heightDp)
                .semantics { contentDescription = "$value degrees" }
                .testTag("hero_temperature_text")
          ) {
            val shadowShiftX = -atmosphere.keyLightX * 3.2.dp.toPx()
            val shadowShiftY = -atmosphere.keyLightY * 4.2.dp.toPx()
            val dropColor =
              if (colors.isDark) {
                atmosphere.heroCastShadow.copy(alpha = 0.55f)
              } else {
                atmosphere.floorShadowColor.copy(alpha = 0.34f)
              }

            drawIntoCanvas { canvas ->
              val native: AndroidCanvas = canvas.nativeCanvas

              // Soft directional drop shadow grounding the 3D monolith
              shadowPaint.color = dropColor.toArgb()
              native.save()
              native.translate(shadowShiftX, shadowShiftY)
              native.drawPath(geometry.renderPath, shadowPaint)
              native.restore()

              // Razor-sharp vector clip containing the 45-degree faceted 3D bevel shading
              native.save()
              native.clipPath(geometry.renderPath)
              native.drawBitmap(shadedBitmap, srcRect, dstRect, bitmapPaint)
              native.restore()
            }
          }
        } else {
          Text(
            text = text,
            style =
              TextStyle(
                fontFamily = AntonFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 180.sp,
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

    Text(
      text = if (showFeelsLike) "Feels Like · ${condition.label}" else condition.label,
      style =
        TextStyle(
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.ExtraBold,
          fontSize = 27.sp,
          letterSpacing = (-0.5).sp,
          platformStyle = PlatformTextStyle(includeFontPadding = false),
        ),
      color = colors.textPrimary,
      maxLines = 1,
      modifier = Modifier.testTag("hero_condition_label"),
    )
  }
}
