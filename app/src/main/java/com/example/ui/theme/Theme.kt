package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeAppearanceMode
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition

private val DefaultAtmosphere =
  AtmosphereEngine.resolve(
    skin = WeatherSkin.SUNLIT_CLAY,
    timeOfDay = TimeOfDayPhase.DAYLIGHT,
    condition = WeatherCondition.PARTLY_CLOUDY,
  )

val LocalSkyPopColors = staticCompositionLocalOf { DefaultAtmosphere.colors }
val LocalSkyPopAtmosphere = staticCompositionLocalOf { DefaultAtmosphere.lighting }

val SkyPopShapes =
  Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
  )

object SkyPopTheme {
  val colors: SkyPopColors
    @Composable
    @ReadOnlyComposable
    get() = LocalSkyPopColors.current

  val atmosphere: AtmosphereLighting
    @Composable
    @ReadOnlyComposable
    get() = LocalSkyPopAtmosphere.current
}

@Composable
fun SkyPopTheme(
  skin: WeatherSkin = WeatherSkin.SUNLIT_CLAY,
  appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.AUTO,
  isNightAtmosphere: Boolean = false,
  timeOfDayPhase: TimeOfDayPhase? = null,
  condition: WeatherCondition = WeatherCondition.PARTLY_CLOUDY,
  cloudCoverPct: Int = 40,
  isWaxingMoon: Boolean = true,
  content: @Composable () -> Unit,
) {
  val effectiveTimeOfDay =
    timeOfDayPhase ?: if (isNightAtmosphere) TimeOfDayPhase.NIGHT else TimeOfDayPhase.DAYLIGHT
  val resolved =
    AtmosphereEngine.resolve(
      skin = skin,
      timeOfDay = effectiveTimeOfDay,
      condition = condition,
      cloudCoverPct = cloudCoverPct,
      isWaxingMoon = isWaxingMoon,
      appearanceMode = appearanceMode,
    )

  val colorSpec = tween<Color>(durationMillis = 650, easing = FastOutSlowInEasing)
  val animBg by animateColorAsState(resolved.colors.background, colorSpec, label = "pal_bg")
  val animBgDeep by animateColorAsState(resolved.colors.backgroundDeep, colorSpec, label = "pal_bg_deep")
  val animSurface by animateColorAsState(resolved.colors.surface, colorSpec, label = "pal_surf")
  val animSurfaceElev by animateColorAsState(resolved.colors.surfaceElevated, colorSpec, label = "pal_surf_el")
  val animTextPrimary by animateColorAsState(resolved.colors.textPrimary, colorSpec, label = "pal_tp")
  val animTextSecondary by animateColorAsState(resolved.colors.textSecondary, colorSpec, label = "pal_ts")
  val animTextMuted by animateColorAsState(resolved.colors.textMuted, colorSpec, label = "pal_tm")
  val animAccent by animateColorAsState(resolved.colors.accent, colorSpec, label = "pal_acc")

  val animatedPalette =
    resolved.colors.copy(
      background = animBg,
      backgroundDeep = animBgDeep,
      surface = animSurface,
      surfaceElevated = animSurfaceElev,
      textPrimary = animTextPrimary,
      textSecondary = animTextSecondary,
      textMuted = animTextMuted,
      accent = animAccent,
    )
  val animatedLighting = rememberAnimatedAtmosphere(resolved.lighting)

  val m3ColorScheme =
    if (animatedPalette.isDark) {
      darkColorScheme(
        primary = animatedPalette.accent,
        onPrimary = animatedPalette.onAccent,
        secondary = animatedPalette.secondaryAccent,
        background = animatedPalette.background,
        onBackground = animatedPalette.textPrimary,
        surface = animatedPalette.surface,
        onSurface = animatedPalette.textPrimary,
        surfaceVariant = animatedPalette.surfaceElevated,
        onSurfaceVariant = animatedPalette.textSecondary,
        outline = animatedPalette.surfaceBorder,
        error = animatedPalette.coralAlert,
      )
    } else {
      lightColorScheme(
        primary = animatedPalette.accent,
        onPrimary = animatedPalette.onAccent,
        secondary = animatedPalette.secondaryAccent,
        background = animatedPalette.background,
        onBackground = animatedPalette.textPrimary,
        surface = animatedPalette.surface,
        onSurface = animatedPalette.textPrimary,
        surfaceVariant = animatedPalette.surfaceElevated,
        onSurfaceVariant = animatedPalette.textSecondary,
        outline = animatedPalette.surfaceBorder,
        error = animatedPalette.coralAlert,
      )
    }

  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      val window = (view.context as? Activity)?.window
      if (window != null) {
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !animatedPalette.isDark
        WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !animatedPalette.isDark
      }
    }
  }

  CompositionLocalProvider(
    LocalSkyPopColors provides animatedPalette,
    LocalSkyPopAtmosphere provides animatedLighting,
  ) {
    MaterialTheme(
      colorScheme = m3ColorScheme,
      typography = SkyPopTypography,
      shapes = SkyPopShapes,
      content = content,
    )
  }
}
