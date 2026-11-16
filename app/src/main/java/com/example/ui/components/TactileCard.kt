package com.example.ui.components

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SkyPopTheme

/**
 * Tactile claymorphic-bevel container with crisp top specular rim, physical bottom lip shadow,
 * and springy press compression inspired by "Not Boring Weather".
 */
@Composable
fun TactileCard(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 26.dp,
  containerColor: Color? = null,
  lipColor: Color? = null,
  borderColor: Color? = null,
  hapticsEnabled: Boolean = true,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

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
  val bottomLip = lipColor ?: colors.surfaceShadow
  val stroke = borderColor ?: colors.surfaceBorder
  val shape = RoundedCornerShape(cornerRadius)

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
    modifier =
      modifier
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
        }
        .clip(shape)
        .background(
          brush =
            Brush.verticalGradient(
              colors = listOf(fill, fill.copy(alpha = 0.96f))
            )
        )
        .border(width = 1.2.dp, color = stroke, shape = shape)
        .then(clickableModifier),
    content = content,
  )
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

  val fill = containerColor ?: colors.surfaceElevated
  val shadow = lipColor ?: colors.surfaceShadow
  val shape = RoundedCornerShape(999.dp)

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
        .background(fill)
        .border(1.dp, colors.surfaceBorder, shape)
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
