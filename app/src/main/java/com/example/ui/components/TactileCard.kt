package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SkyPopTheme
import com.example.ui.theme.WeatherSkin

/**
 * Tactile glassmorphic-bevel container combining frosted atmospheric refraction (with optional
 * GPU backdrop blur), top specular glass edge highlight, readable scrim, and springy physical
 * press compression inspired by "Not Boring Weather".
 */
@Composable
fun TactileCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 26.dp,
  containerColor: Color? = null,
  lipColor: Color? = null,
  borderColor: Color? = null,
  hapticsEnabled: Boolean = true,
  useGlassmorphism: Boolean = true,
  backdropState: DynamicBackdropState? = null,
  backdropTickProvider: (() -> Long)? = null,
  blurRadius: Dp = 20.dp,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = SkyPopTheme.colors
  val atmosphere = SkyPopTheme.atmosphere
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  var panelRootOrigin by remember { mutableStateOf(Offset.Zero) }

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && onClick != null) 0.965f else 1f,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "card_scale",
    )

  val lipHeight by
    animateDpAsState(
      targetValue = if (isPressed && onClick != null) 1.dp else 4.dp,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "lip_height",
    )

  val fill = containerColor ?: colors.surface
  val bottomLip = lipColor ?: colors.surfaceShadow.copy(alpha = if (useGlassmorphism) 0.78f else 1f)
  val specularTop =
    when (colors.skin) {
      WeatherSkin.MIDNIGHT_ARCADE -> colors.accent.copy(alpha = 0.58f)
      WeatherSkin.COBALT_STUDIO -> colors.secondaryAccent.copy(alpha = 0.70f)
      WeatherSkin.MATCHA_MIST -> Color(0xFFF6FBE8).copy(alpha = if (colors.isDark) 0.32f else 0.86f)
      WeatherSkin.SUNLIT_CLAY -> Color.White.copy(alpha = if (colors.isDark) 0.28f else 0.90f)
    }
  val stroke = borderColor ?: colors.surfaceBorder
  val shape = RoundedCornerShape(cornerRadius)

  val borderBrush =
    if (useGlassmorphism) {
      Brush.linearGradient(
        colors = listOf(specularTop, stroke.copy(alpha = 0.55f)),
        start = Offset(if (atmosphere.keyLightX < 0f) 0f else 420f, 0f),
        end = Offset(if (atmosphere.keyLightX < 0f) 420f else 0f, 300f),
      )
    } else {
      Brush.linearGradient(colors = listOf(stroke, stroke))
    }

  val tintAlpha =
    if (!useGlassmorphism) {
      1f
    } else {
      GlassmorphicSpec.resolveTintAlpha(
        isDark = colors.isDark,
        hasLiveBackdropBlur = backdropState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        forElevatedCard = true,
      )
    }

  val clickableModifier =
    if (onClick != null) {
      Modifier.clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = {
          if (hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          }
          onClick()
        },
      )
    } else {
      Modifier
    }

  Box(
    propagateMinConstraints = true,
    modifier =
      modifier
        .onGloballyPositioned { coords -> panelRootOrigin = coords.positionInRoot() }
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .drawBehind {
          val radiusPx = cornerRadius.toPx()
          val lipPx = lipHeight.toPx()
          drawRoundRect(
            color = bottomLip,
            topLeft = Offset(0f, lipPx),
            size = size,
            cornerRadius = CornerRadius(radiusPx, radiusPx),
          )
        },
  ) {
    if (useGlassmorphism) {
      Box(modifier = Modifier.matchParentSize().clip(shape)) {
        if (backdropState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          Spacer(
            modifier =
              Modifier.matchParentSize()
                .blur(radius = blurRadius, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                .drawBehind {
                  @Suppress("UNUSED_VARIABLE")
                  val tick = backdropTickProvider?.invoke() ?: 0L
                  val layerSize = backdropState.graphicsLayer.size
                  if (layerSize.width > 0 && layerSize.height > 0) {
                    val offset = GlassmorphicSpec.backdropTranslation(panelRootOrigin, backdropState.hostRootOrigin)
                    translate(left = offset.x, top = offset.y) {
                      drawLayer(backdropState.graphicsLayer)
                    }
                  }
                }
          )
        }
        Spacer(
          modifier =
            Modifier.matchParentSize()
              .background(
                brush =
                  Brush.verticalGradient(
                    colors =
                      listOf(
                        fill.copy(alpha = (tintAlpha + 0.08f).coerceAtMost(0.95f)),
                        fill.copy(alpha = tintAlpha),
                      )
                  )
              )
              .drawBehind {
                val glintX = size.width * (0.5f + atmosphere.keyLightX * 0.35f)
                drawCircle(
                  brush =
                    Brush.radialGradient(
                      colors =
                        listOf(
                          atmosphere.horizonGlowColor.copy(alpha = if (colors.isDark) 0.14f else 0.18f),
                          Color.Transparent,
                        ),
                      center = Offset(glintX, 0f),
                      radius = size.maxDimension * 0.85f,
                    ),
                  center = Offset(glintX, 0f),
                  radius = size.maxDimension * 0.85f,
                )
                drawLine(
                  color = specularTop.copy(alpha = 0.62f),
                  start = Offset(0f, 1f),
                  end = Offset(size.width, 1f),
                  strokeWidth = 1.5.dp.toPx(),
                )
              }
        )
      }
    }

    Box(
      propagateMinConstraints = true,
      modifier =
        Modifier
          .clip(shape)
          .then(
            if (useGlassmorphism) Modifier
            else
              Modifier.background(
                brush = Brush.verticalGradient(colors = listOf(fill, fill.copy(alpha = 0.96f)))
              )
          )
          .border(width = 1.2.dp, brush = borderBrush, shape = shape)
          .then(clickableModifier),
      content = content,
    )
  }
}

@Composable
fun TactilePillButton(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color? = null,
  lipColor: Color? = null,
  hapticsEnabled: Boolean = true,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed) 0.93f else 1f,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "pill_scale",
    )

  val fill = containerColor ?: colors.surfaceElevated.copy(alpha = if (colors.isDark) 0.82f else 0.88f)
  val shadow = lipColor ?: colors.surfaceShadow.copy(alpha = 0.82f)
  val shape = RoundedCornerShape(999.dp)
  val topRim = Color.White.copy(alpha = if (colors.isDark) 0.25f else 0.78f)

  Box(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .drawBehind {
          val r = size.height / 2f
          drawRoundRect(
            color = shadow,
            topLeft = Offset(0f, if (isPressed) 1.dp.toPx() else 3.dp.toPx()),
            size = size,
            cornerRadius = CornerRadius(r, r),
          )
        }
        .clip(shape)
        .background(
          brush =
            Brush.verticalGradient(
              colors = listOf(fill, fill.copy(alpha = (fill.alpha * 0.92f).coerceIn(0f, 1f)))
            )
        )
        .border(
          width = 1.dp,
          brush = Brush.verticalGradient(listOf(topRim, colors.surfaceBorder)),
          shape = shape,
        )
        .clickable(
          interactionSource = interactionSource,
          indication = null,
          onClick = {
            if (hapticsEnabled) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onClick()
          },
        )
        .padding(horizontal = 14.dp, vertical = 10.dp),
    content = content,
  )
}
