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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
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
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OswaldFontFamily
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.SkyPopTheme
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.WeatherSkin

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
  val skin = colors.skin
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  val context = LocalContext.current
  val density = LocalDensity.current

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
            atmosphere.heroNumeralTop,
            atmosphere.heroNumeralMid,
            atmosphere.heroNumeralBottom,
            atmosphere.heroRimHighlight,
            atmosphere.heroCastShadow,
            colors.accent,
            colors.secondaryAccent,
            atmosphere.keyLightX,
            atmosphere.keyLightY,
          ) {
            BeveledNumeralRenderer.shadeIntoBitmap(
              geometry = geometry,
              bitmap = shadedBitmap,
              pixelBuffer = pixelBuffer,
              skin = activeSkin,
              topColor = atmosphere.heroNumeralTop,
              midColor = atmosphere.heroNumeralMid,
              bottomColor = atmosphere.heroNumeralBottom,
              rimHighlight = atmosphere.heroRimHighlight,
              deepShadow = atmosphere.heroCastShadow,
              accentColor = colors.accent,
              secondaryAccent = colors.secondaryAccent,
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
          val outlinePaint =
            remember {
              AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
                style = AndroidPaint.Style.STROKE
                strokeJoin = AndroidPaint.Join.MITER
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
            val shadowShiftX = -atmosphere.keyLightX * 3.2.dp.toPx()
            val shadowShiftY = -atmosphere.keyLightY * 4.2.dp.toPx()

            drawIntoCanvas { canvas ->
              val native: AndroidCanvas = canvas.nativeCanvas

              when (activeSkin) {
                WeatherSkin.SUNLIT_CLAY -> {
                  val dropColor =
                    if (colors.isDark) atmosphere.heroCastShadow.copy(alpha = 0.55f)
                    else atmosphere.floorShadowColor.copy(alpha = 0.34f)
                  shadowPaint.color = dropColor.toArgb()
                  native.save()
                  native.translate(shadowShiftX, shadowShiftY)
                  native.drawPath(geometry.renderPath, shadowPaint)
                  native.restore()
                }

                WeatherSkin.MIDNIGHT_ARCADE -> {
                  // Outer neon cyan halo bloom behind the cyber display
                  outlinePaint.color = colors.accent.copy(alpha = 0.36f).toArgb()
                  outlinePaint.strokeWidth = 7.dp.toPx()
                  native.drawPath(geometry.renderPath, outlinePaint)
                  outlinePaint.color = colors.accent.copy(alpha = 0.72f).toArgb()
                  outlinePaint.strokeWidth = 2.4.dp.toPx()
                  native.drawPath(geometry.renderPath, outlinePaint)
                }

                WeatherSkin.MATCHA_MIST -> {
                  // Soft warm botanical clay drop shadow
                  shadowPaint.color = colors.surfaceShadow.copy(alpha = 0.55f).toArgb()
                  native.save()
                  native.translate(shadowShiftX * 1.15f, shadowShiftY * 1.15f)
                  native.drawPath(geometry.renderPath, shadowPaint)
                  native.restore()
                }

                WeatherSkin.COBALT_STUDIO -> {
                  // Stepped isometric coral extrusion block + blueprint crosshair registration marks
                  val stepX = 5.5.dp.toPx()
                  val stepY = 5.5.dp.toPx()
                  shadowPaint.color = colors.accent.copy(alpha = 0.88f).toArgb()
                  native.save()
                  native.translate(stepX, stepY)
                  native.drawPath(geometry.renderPath, shadowPaint)
                  native.restore()

                  outlinePaint.color = colors.secondaryAccent.copy(alpha = 0.75f).toArgb()
                  outlinePaint.strokeWidth = 1.6.dp.toPx()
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
