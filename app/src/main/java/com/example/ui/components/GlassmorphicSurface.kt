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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SkyPopTheme
import com.example.ui.theme.WeatherSkin

/**
 * Shared graphics-layer holder allowing foreground glassmorphism panels to sample and dynamically
 * blur the live animated 3D weather diorama directly behind their screen bounds.
 */
@Stable
class DynamicBackdropState(
  val graphicsLayer: GraphicsLayer,
) {
  var hostRootOrigin by mutableStateOf(Offset.Zero)
    internal set
}

internal object GlassmorphicSpec {
  fun resolveTintAlpha(
    isDark: Boolean,
    hasLiveBackdropBlur: Boolean,
    forElevatedCard: Boolean = false,
  ): Float {
    return when {
      hasLiveBackdropBlur && isDark -> if (forElevatedCard) 0.62f else 0.56f
      hasLiveBackdropBlur && !isDark -> if (forElevatedCard) 0.70f else 0.66f
      isDark -> if (forElevatedCard) 0.76f else 0.74f
      else -> if (forElevatedCard) 0.82f else 0.80f
    }
  }

  fun backdropTranslation(panelRootOrigin: Offset, hostRootOrigin: Offset): Offset =
    Offset(
      x = -(panelRootOrigin.x - hostRootOrigin.x),
      y = -(panelRootOrigin.y - hostRootOrigin.y),
    )
}

@Composable
fun rememberDynamicBackdropState(): DynamicBackdropState {
  val layer = rememberGraphicsLayer()
  return remember(layer) { DynamicBackdropState(layer) }
}

/**
 * Records the decorated background content (sky gradients, horizon glows, 3D diorama orbs, and
 * weather particles) into [state] while still drawing normally on screen. When [enabled] is false
 * (e.g. offscreen page or modal occlusion), recording is skipped to save GPU memory & bandwidth.
 */
fun Modifier.captureGlassBackdrop(
  state: DynamicBackdropState?,
  enabled: Boolean = true,
): Modifier =
  if (state == null || !enabled) {
    this
  } else {
    this
      .onGloballyPositioned { coords ->
        state.hostRootOrigin = coords.positionInRoot()
      }
      .drawWithContent {
        state.graphicsLayer.record {
          this@drawWithContent.drawContent()
        }
        drawLayer(state.graphicsLayer)
      }
  }

/**
 * Tactile frosted-glass container pairing real-time background diorama blur (API 31+ GPU BlurEffect,
 * with multi-layer atmospheric refraction fallback on API 24-30), adaptive readability scrim,
 * key-light-aware specular glass edge highlight, and physical bottom bevel lip.
 */
@Composable
fun GlassmorphicPanel(
  modifier: Modifier = Modifier,
  backdropState: DynamicBackdropState? = null,
  backdropTickProvider: (() -> Long)? = null,
  cornerRadius: Dp = 24.dp,
  shape: Shape = RoundedCornerShape(cornerRadius),
  blurRadius: Dp = 22.dp,
  tintAlpha: Float? = null,
  showTactileLip: Boolean = true,
  restingLipHeight: Dp = 4.dp,
  borderColor: Color? = null,
  hapticsEnabled: Boolean = true,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = SkyPopTheme.colors
  val atmosphere = SkyPopTheme.atmosphere
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  var panelRootOrigin by remember { mutableStateOf(Offset.Zero) }

  val scale by
    animateFloatAsState(
      targetValue = if (isPressed && onClick != null) 0.968f else 1f,
      animationSpec =
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
      label = "glass_scale",
    )

  val lipHeight by
    animateDpAsState(
      targetValue =
        when {
          !showTactileLip -> 0.dp
          isPressed && onClick != null -> 1.dp
          else -> restingLipHeight
        },
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "glass_lip",
    )

  // Calibrated glass translucency: lets blurred diorama glow breathe through while keeping text >= 4.5:1
  val resolvedTintAlpha =
    tintAlpha
      ?: GlassmorphicSpec.resolveTintAlpha(
        isDark = colors.isDark,
        hasLiveBackdropBlur = backdropState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        forElevatedCard = false,
      )

  val baseSurface = colors.surface
  val bottomLipColor = colors.surfaceShadow.copy(alpha = if (colors.isDark) 0.85f else 0.72f)
  val specularTopColor =
    when (colors.skin) {
      WeatherSkin.MIDNIGHT_ARCADE -> colors.accent.copy(alpha = 0.62f)
      WeatherSkin.COBALT_STUDIO -> colors.secondaryAccent.copy(alpha = 0.72f)
      WeatherSkin.MATCHA_MIST -> Color(0xFFF6FBE8).copy(alpha = if (colors.isDark) 0.34f else 0.85f)
      WeatherSkin.SUNLIT_CLAY -> Color.White.copy(alpha = if (colors.isDark) 0.30f else 0.88f)
    }
  val shadowEdgeColor = (borderColor ?: colors.surfaceBorder).copy(alpha = 0.55f)

  val borderBrush =
    Brush.linearGradient(
      colors = listOf(specularTopColor, shadowEdgeColor),
      start = Offset(if (atmosphere.keyLightX < 0f) 0f else 450f, 0f),
      end = Offset(if (atmosphere.keyLightX < 0f) 450f else 0f, 320f),
    )

  val glassTintBrush =
    Brush.verticalGradient(
      colors =
        listOf(
          baseSurface.copy(alpha = (resolvedTintAlpha + 0.08f).coerceAtMost(0.94f)),
          baseSurface.copy(alpha = resolvedTintAlpha),
        )
    )

  val clickableModifier =
    if (onClick != null) {
      Modifier.clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = {
          HapticDetents.engageScrubber(view, haptic, hapticsEnabled)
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
        .onGloballyPositioned { coords ->
          panelRootOrigin = coords.positionInRoot()
        }
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .drawBehind {
          val lipPx = lipHeight.toPx()
          if (lipPx > 0.5f) {
            val radiusPx = cornerRadius.toPx()
            drawRoundRect(
              color = bottomLipColor,
              topLeft = Offset(0f, lipPx),
              size = size,
              cornerRadius = CornerRadius(radiusPx, radiusPx),
            )
          }
        }
  ) {
    Box(
      modifier =
        Modifier.matchParentSize()
          .clip(shape)
    ) {
      // Layer A: Live cropped & GPU-blurred background diorama capture (API 31+)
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

      // Layer B: Atmospheric light diffusion tint & readable frosted scrim
      Spacer(
        modifier =
          Modifier.matchParentSize()
            .background(glassTintBrush)
            .drawBehind {
              // Subtle sunlit/moonlit refraction glint matching scene key light angle
              val glintX = size.width * (0.5f + atmosphere.keyLightX * 0.35f)
              drawCircle(
                brush =
                  Brush.radialGradient(
                    colors =
                      listOf(
                        atmosphere.horizonGlowColor.copy(alpha = if (colors.isDark) 0.16f else 0.22f),
                        Color.Transparent,
                      ),
                    center = Offset(glintX, 0f),
                    radius = size.maxDimension * 0.85f,
                  ),
                center = Offset(glintX, 0f),
                radius = size.maxDimension * 0.85f,
              )
              // Inner crisp top glass bevel sheen (1.dp optical edge)
              drawLine(
                color = specularTopColor.copy(alpha = 0.65f),
                start = Offset(0f, 1f),
                end = Offset(size.width, 1f),
                strokeWidth = 1.6.dp.toPx(),
              )
            }
      )
    }

    // Layer C & D: Crisp border + sharp, unblurred foreground text & glyphs
    Box(
      propagateMinConstraints = true,
      modifier =
        Modifier
          .clip(shape)
          .border(width = 1.25.dp, brush = borderBrush, shape = shape)
          .then(clickableModifier),
      content = content,
    )
  }
}
