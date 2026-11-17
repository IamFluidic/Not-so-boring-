package com.example.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.data.model.ThemeAppearanceMode
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition

@Immutable
data class AtmosphereLighting(
  val timeOfDay: TimeOfDayPhase,
  val condition: WeatherCondition,
  val backdropTop: Color,
  val backdropMid: Color,
  val backdropBottom: Color,
  val ambientGlowColor: Color,
  val ambientGlowCenterX: Float,
  val ambientGlowCenterY: Float,
  val ambientGlowRadiusFactor: Float,
  val horizonGlowColor: Color,
  val keyLightX: Float,
  val keyLightY: Float,
  val ambientIntensity: Float,
  val specularStrength: Float,
  val shadowOpacity: Float,
  val hazeDensity: Float,
  val sunCoreColor: Color,
  val sunMidColor: Color,
  val sunEdgeColor: Color,
  val cloudHighlightColor: Color,
  val cloudBodyColor: Color,
  val cloudShadowColor: Color,
  val rimLightColor: Color,
  val rimLightIntensity: Float,
  val floorShadowColor: Color,
  val starVisibility: Float,
  val heroNumeralTop: Color,
  val heroNumeralMid: Color,
  val heroNumeralBottom: Color,
  val heroRimHighlight: Color,
  val heroCastShadow: Color,
)

@Immutable
data class ResolvedAtmosphere(
  val colors: SkyPopColors,
  val lighting: AtmosphereLighting,
)

object AtmosphereEngine {

  fun resolve(
    skin: WeatherSkin,
    timeOfDay: TimeOfDayPhase,
    condition: WeatherCondition,
    cloudCoverPct: Int = 40,
    isWaxingMoon: Boolean = true,
    appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.AUTO,
  ): ResolvedAtmosphere {
    val effectiveTimeOfDay =
      when (appearanceMode) {
        ThemeAppearanceMode.AUTO -> timeOfDay
        ThemeAppearanceMode.DAY ->
          if (timeOfDay == TimeOfDayPhase.NIGHT || timeOfDay == TimeOfDayPhase.DUSK) {
            TimeOfDayPhase.DAYLIGHT
          } else {
            timeOfDay
          }
        ThemeAppearanceMode.NIGHT -> TimeOfDayPhase.NIGHT
      }
    val isHeavyStorm =
      condition == WeatherCondition.THUNDERSTORM || condition == WeatherCondition.HEAVY_RAIN
    val isNightOrDusk =
      effectiveTimeOfDay == TimeOfDayPhase.NIGHT || effectiveTimeOfDay == TimeOfDayPhase.DUSK
    val useDarkMode =
      when (appearanceMode) {
        ThemeAppearanceMode.DAY -> false
        ThemeAppearanceMode.NIGHT -> true
        ThemeAppearanceMode.AUTO -> isNightOrDusk || isHeavyStorm
      }

    val baseStudio = resolveStudioAtmosphere(
      timeOfDay = effectiveTimeOfDay,
      condition = condition,
      cloudCoverPct = cloudCoverPct,
      isWaxingMoon = isWaxingMoon,
      forceDarkOverride =
        when (appearanceMode) {
          ThemeAppearanceMode.DAY -> false
          ThemeAppearanceMode.NIGHT -> true
          ThemeAppearanceMode.AUTO -> null
        },
    )

    if (skin == WeatherSkin.SUNLIT_CLAY) {
      return baseStudio
    }

    // For custom skins, preserve the skin's signature palette (day or night) while modulating
    // background depth, sky glow, and key-light physics by time of day & weather condition.
    val skinBase = skin.toPalette(isNightAtmosphere = useDarkMode)
    val studioBackdrop = baseStudio.lighting
    val blendWeight =
      when (skin) {
        WeatherSkin.MATCHA_MIST -> if (useDarkMode) 0.36f else 0.30f
        WeatherSkin.MIDNIGHT_ARCADE -> if (useDarkMode) 0.25f else 0.30f
        WeatherSkin.COBALT_STUDIO -> if (useDarkMode) 0.28f else 0.30f
        WeatherSkin.SUNLIT_CLAY -> 1f
      }

    val blendedTop = lerp(skinBase.background, studioBackdrop.backdropTop, blendWeight)
    val blendedMid = lerp(skinBase.background, studioBackdrop.backdropMid, blendWeight * 0.85f)
    val blendedBottom = lerp(skinBase.backgroundDeep, studioBackdrop.backdropBottom, blendWeight)

    val adaptedColors =
      skinBase.copy(
        background = blendedMid,
        backgroundDeep = blendedBottom,
        surface = lerp(skinBase.surface, blendedTop, 0.22f),
        surfaceElevated = lerp(skinBase.surfaceElevated, blendedMid, 0.22f),
      )

    val adaptedLighting =
      studioBackdrop.copy(
        backdropTop = blendedTop,
        backdropMid = blendedMid,
        backdropBottom = blendedBottom,
        ambientGlowColor =
          lerp(studioBackdrop.ambientGlowColor, skinBase.accent, 0.32f)
            .copy(alpha = studioBackdrop.ambientGlowColor.alpha),
        cloudHighlightColor =
          lerp(studioBackdrop.cloudHighlightColor, skinBase.sculptCloud, 0.35f),
        cloudBodyColor = lerp(studioBackdrop.cloudBodyColor, skinBase.sculptCloud, 0.40f),
        cloudShadowColor = lerp(studioBackdrop.cloudShadowColor, skinBase.sculptCloudShadow, 0.40f),
        rimLightColor = lerp(studioBackdrop.rimLightColor, skinBase.accent, 0.32f),
        heroNumeralTop =
          if (adaptedColors.isDark) lerp(Color(0xFF474442), skinBase.accent, 0.10f)
          else lerp(studioBackdrop.heroNumeralTop, skinBase.textPrimary, 0.22f),
        heroNumeralMid =
          if (adaptedColors.isDark) lerp(Color(0xFF3A3836), skinBase.accent, 0.08f)
          else lerp(studioBackdrop.heroNumeralMid, skinBase.textPrimary, 0.22f),
        heroNumeralBottom =
          if (adaptedColors.isDark) Color(0xFF2C2A29)
          else lerp(studioBackdrop.heroNumeralBottom, skinBase.textPrimary, 0.25f),
        heroRimHighlight =
          if (adaptedColors.isDark) lerp(Color(0xFF66625E), skinBase.accent, 0.22f)
          else lerp(studioBackdrop.heroRimHighlight, skinBase.accent, 0.25f),
        heroCastShadow =
          if (adaptedColors.isDark) Color(0xFF121111) else studioBackdrop.heroCastShadow,
      )

    return ResolvedAtmosphere(colors = adaptedColors, lighting = adaptedLighting)
  }

  private fun resolveStudioAtmosphere(
    timeOfDay: TimeOfDayPhase,
    condition: WeatherCondition,
    cloudCoverPct: Int,
    isWaxingMoon: Boolean,
    forceDarkOverride: Boolean? = null,
  ): ResolvedAtmosphere {
    val isNightOrDusk = timeOfDay == TimeOfDayPhase.NIGHT || timeOfDay == TimeOfDayPhase.DUSK
    val isHeavyStorm =
      condition == WeatherCondition.THUNDERSTORM || condition == WeatherCondition.HEAVY_RAIN
    val useDarkPalette = forceDarkOverride ?: (isNightOrDusk || isHeavyStorm)

    // Key light direction vector driven by Sun/Moon azimuth & elevation
    val (rawLightX, rawLightY, glowX, glowY) =
      when (timeOfDay) {
        TimeOfDayPhase.DAWN -> Quad(-0.78f, -0.34f, 0.22f, 0.26f)
        TimeOfDayPhase.MORNING -> Quad(-0.56f, -0.68f, 0.34f, 0.20f)
        TimeOfDayPhase.DAYLIGHT -> Quad(-0.20f, -0.88f, 0.50f, 0.22f)
        TimeOfDayPhase.GOLDEN_HOUR -> Quad(0.76f, -0.36f, 0.76f, 0.25f)
        TimeOfDayPhase.DUSK -> Quad(0.62f, -0.45f, 0.68f, 0.32f)
        TimeOfDayPhase.NIGHT -> {
          val moonSide = if (isWaxingMoon) 0.58f else -0.58f
          Quad(moonSide, -0.48f, 0.50f + moonSide * 0.18f, 0.23f)
        }
      }

    // Condition diffusion & haze physics
    val cloudFactor = (cloudCoverPct / 100f).coerceIn(0f, 1f)
    val ambientIntensity =
      when (condition) {
        WeatherCondition.CLEAR -> if (isNightOrDusk) 0.32f else 0.42f
        WeatherCondition.PARTLY_CLOUDY -> 0.50f + cloudFactor * 0.08f
        WeatherCondition.OVERCAST -> 0.76f
        WeatherCondition.FOG -> 0.86f
        WeatherCondition.DRIZZLE -> 0.68f
        WeatherCondition.RAIN -> 0.64f
        WeatherCondition.HEAVY_RAIN -> 0.58f
        WeatherCondition.SNOW -> 0.72f
        WeatherCondition.THUNDERSTORM -> 0.46f
      }
    val specularStrength =
      when (condition) {
        WeatherCondition.CLEAR -> 0.96f
        WeatherCondition.PARTLY_CLOUDY -> 0.85f
        WeatherCondition.OVERCAST -> 0.42f
        WeatherCondition.FOG -> 0.32f
        WeatherCondition.DRIZZLE, WeatherCondition.RAIN -> 0.84f
        WeatherCondition.HEAVY_RAIN, WeatherCondition.THUNDERSTORM -> 0.92f
        WeatherCondition.SNOW -> 0.74f
      }
    val hazeDensity =
      when (condition) {
        WeatherCondition.FOG -> 0.72f
        WeatherCondition.OVERCAST -> 0.34f
        WeatherCondition.DRIZZLE -> 0.28f
        WeatherCondition.RAIN -> 0.32f
        WeatherCondition.HEAVY_RAIN, WeatherCondition.THUNDERSTORM -> 0.42f
        WeatherCondition.SNOW -> 0.36f
        WeatherCondition.PARTLY_CLOUDY -> 0.10f
        WeatherCondition.CLEAR -> 0.04f
      }

    val starVisibility =
      if (!isNightOrDusk) {
        0f
      } else {
        val base = if (timeOfDay == TimeOfDayPhase.DUSK) 0.45f else 1.0f
        when (condition) {
          WeatherCondition.CLEAR -> base
          WeatherCondition.PARTLY_CLOUDY -> base * 0.55f
          WeatherCondition.FOG, WeatherCondition.OVERCAST -> base * 0.18f
          else -> 0.08f
        }
      }

    // Backdrop gradient & horizon glow per (TimeOfDayPhase, WeatherCondition)
    val (bgTop, bgMid, bgBottom, ambientGlow, horizonGlow) =
      resolveStudioBackdrop(timeOfDay, condition)

    // Sun color temperature shifts across Dawn / Daylight / Golden Hour / Dusk
    val (sunCore, sunMid, sunEdge) =
      when (timeOfDay) {
        TimeOfDayPhase.DAWN -> Triple(Color(0xFFFFD178), Color(0xFFFF6847), Color(0xFFE02835))
        TimeOfDayPhase.MORNING -> Triple(Color(0xFFFF8F7A), Color(0xFFFF3646), Color(0xFFD9142B))
        TimeOfDayPhase.DAYLIGHT -> Triple(Color(0xFFFF6374), Color(0xFFFF243D), Color(0xFFD11229))
        TimeOfDayPhase.GOLDEN_HOUR -> Triple(Color(0xFFFFD86B), Color(0xFFFF642E), Color(0xFFC91D2A))
        TimeOfDayPhase.DUSK -> Triple(Color(0xFFFF7B73), Color(0xFFE62E4D), Color(0xFFA61438))
        TimeOfDayPhase.NIGHT -> Triple(Color(0xFFFF5A6C), Color(0xFFFF243D), Color(0xFFD9142B))
      }

    val rimColor =
      when (condition) {
        WeatherCondition.DRIZZLE, WeatherCondition.RAIN ->
          if (isNightOrDusk) Color(0xFF4CC3FF) else Color(0xFF1FA2FF)
        WeatherCondition.HEAVY_RAIN -> Color(0xFF54CCFF)
        WeatherCondition.THUNDERSTORM -> Color(0xFFFFC145)
        WeatherCondition.SNOW ->
          if (isNightOrDusk) Color(0xFFE6F1FF) else Color(0xFF7BB8FF)
        WeatherCondition.FOG, WeatherCondition.OVERCAST ->
          when (timeOfDay) {
            TimeOfDayPhase.DAWN -> Color(0xFFFF967A)
            TimeOfDayPhase.GOLDEN_HOUR -> Color(0xFFFFA559)
            TimeOfDayPhase.DUSK -> Color(0xFFB5A9E8)
            TimeOfDayPhase.NIGHT -> Color(0xFFD6E0F0)
            else -> Color(0xFF94A3B8)
          }
        WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY ->
          when (timeOfDay) {
            TimeOfDayPhase.DAWN -> Color(0xFFFF7B59)
            TimeOfDayPhase.MORNING -> Color(0xFFFF3B4E)
            TimeOfDayPhase.DAYLIGHT -> Color(0xFFFF243D)
            TimeOfDayPhase.GOLDEN_HOUR -> Color(0xFFFF822E)
            TimeOfDayPhase.DUSK -> Color(0xFFFF6E87)
            TimeOfDayPhase.NIGHT -> Color(0xFFEAEFF7)
          }
      }

    val rimIntensity =
      when (condition) {
        WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY -> if (useDarkPalette) 0.72f else 0.65f
        WeatherCondition.THUNDERSTORM -> 0.88f
        WeatherCondition.DRIZZLE, WeatherCondition.RAIN, WeatherCondition.HEAVY_RAIN -> 0.68f
        WeatherCondition.SNOW -> 0.58f
        WeatherCondition.OVERCAST, WeatherCondition.FOG -> 0.36f
      }

    // Cloud material tone adjusts subtly to ambient sky light
    val (cloudHi, cloudBody, cloudShadow) =
      when {
        timeOfDay == TimeOfDayPhase.NIGHT ->
          Triple(Color(0xFF393C44), Color(0xFF282A30), Color(0xFF131418))
        timeOfDay == TimeOfDayPhase.DUSK ->
          Triple(Color(0xFF3E3B52), Color(0xFF2B2A3A), Color(0xFF161521))
        isHeavyStorm ->
          Triple(Color(0xFF353B47), Color(0xFF222630), Color(0xFF101318))
        timeOfDay == TimeOfDayPhase.GOLDEN_HOUR || timeOfDay == TimeOfDayPhase.DAWN ->
          Triple(Color(0xFF3B3233), Color(0xFF272224), Color(0xFF141113))
        else ->
          Triple(Color(0xFF34373F), Color(0xFF23252A), Color(0xFF111216))
      }

    val floorShadow =
      when {
        useDarkPalette -> Color.Black.copy(alpha = 0.52f)
        condition == WeatherCondition.FOG || condition == WeatherCondition.OVERCAST ->
          Color(0xFF9EA8B8).copy(alpha = 0.28f)
        else -> Color(0xFFAEB5C2).copy(alpha = 0.42f)
      }

    val heroRim =
      if (useDarkPalette) lerp(Color(0xFF635E5B), rimColor, 0.16f)
      else lerp(Color(0xFF565A64), rimColor, 0.24f)
    val (heroTop, heroMid, heroBottom) =
      if (useDarkPalette) {
        Triple(
          lerp(Color(0xFF454240), rimColor, 0.04f),
          Color(0xFF393634),
          Color(0xFF2D2B29),
        )
      } else {
        Triple(
          lerp(Color(0xFF35373D), rimColor, 0.06f),
          Color(0xFF27292E),
          Color(0xFF1A1B1F),
        )
      }

    val shadowOpacity =
      when (condition) {
        WeatherCondition.FOG, WeatherCondition.OVERCAST -> 0.22f
        WeatherCondition.CLEAR, WeatherCondition.PARTLY_CLOUDY -> 0.48f
        else -> 0.36f
      }

    val basePalette = if (useDarkPalette) StudioNightColors else SunlitClayColors
    val adjustedPalette =
      basePalette.copy(
        background = bgMid,
        backgroundDeep = bgBottom,
        surface =
          if (useDarkPalette) lerp(Color(0xFF25272D), bgTop, 0.35f)
          else lerp(Color(0xFFFFFFFF), bgTop, 0.25f),
        surfaceElevated =
          if (useDarkPalette) lerp(Color(0xFF2E3138), bgMid, 0.35f)
          else lerp(Color(0xFFF3F4F8), bgMid, 0.40f),
        surfaceBorder =
          if (useDarkPalette) lerp(Color(0xFF383C45), bgTop, 0.30f)
          else lerp(Color(0xFFE1E3EA), bgBottom, 0.45f),
        surfaceShadow =
          if (useDarkPalette) Color(0xFF0C0D10)
          else lerp(Color(0xFFD0D4DF), bgBottom, 0.55f),
        textPrimary = if (useDarkPalette) Color(0xFFF2F4F8) else Color(0xFF17191E),
        textSecondary = if (useDarkPalette) Color(0xFFB7BDCA) else Color(0xFF474C59),
        textMuted = if (useDarkPalette) Color(0xFF848B99) else Color(0xFF6B7280),
        accent =
          when {
            condition == WeatherCondition.THUNDERSTORM -> Color(0xFFFFC145)
            condition == WeatherCondition.RAIN || condition == WeatherCondition.HEAVY_RAIN ||
              condition == WeatherCondition.DRIZZLE -> Color(0xFF1FA2FF)
            useDarkPalette -> Color(0xFFE6ECF5)
            else -> sunMid
          },
        onAccent = if (useDarkPalette && condition != WeatherCondition.RAIN) Color(0xFF141518) else Color(0xFFFFFFFF),
        sculptCloud = cloudBody,
        sculptCloudShadow = cloudShadow,
        sculptSun = sunMid,
        isDark = useDarkPalette,
      )

    val lighting =
      AtmosphereLighting(
        timeOfDay = timeOfDay,
        condition = condition,
        backdropTop = bgTop,
        backdropMid = bgMid,
        backdropBottom = bgBottom,
        ambientGlowColor = ambientGlow,
        ambientGlowCenterX = glowX,
        ambientGlowCenterY = glowY,
        ambientGlowRadiusFactor = if (condition == WeatherCondition.CLEAR) 0.78f else 0.92f,
        horizonGlowColor = horizonGlow,
        keyLightX = rawLightX,
        keyLightY = rawLightY,
        ambientIntensity = ambientIntensity,
        specularStrength = specularStrength,
        shadowOpacity = shadowOpacity,
        hazeDensity = hazeDensity,
        sunCoreColor = sunCore,
        sunMidColor = sunMid,
        sunEdgeColor = sunEdge,
        cloudHighlightColor = cloudHi,
        cloudBodyColor = cloudBody,
        cloudShadowColor = cloudShadow,
        rimLightColor = rimColor,
        rimLightIntensity = rimIntensity,
        floorShadowColor = floorShadow,
        starVisibility = starVisibility,
        heroNumeralTop = heroTop,
        heroNumeralMid = heroMid,
        heroNumeralBottom = heroBottom,
        heroRimHighlight = heroRim,
        heroCastShadow =
          if (useDarkPalette) Color(0xFF131212)
          else Color(0xFF0E0F12),
      )

    return ResolvedAtmosphere(colors = adjustedPalette, lighting = lighting)
  }

  private fun resolveStudioBackdrop(
    timeOfDay: TimeOfDayPhase,
    condition: WeatherCondition,
  ): BackdropSet {
    return when {
      // Stormy / Downpour takes atmospheric priority with moody charcoal-slate skies
      condition == WeatherCondition.THUNDERSTORM ->
        when (timeOfDay) {
          TimeOfDayPhase.NIGHT, TimeOfDayPhase.DUSK ->
            BackdropSet(
              top = Color(0xFF131620),
              mid = Color(0xFF171B26),
              bottom = Color(0xFF0B0D13),
              ambientGlow = Color(0xFFFFC145).copy(alpha = 0.16f),
              horizonGlow = Color(0xFF38BDF8).copy(alpha = 0.14f),
            )
          else ->
            BackdropSet(
              top = Color(0xFF282E3A),
              mid = Color(0xFF1F242E),
              bottom = Color(0xFF141820),
              ambientGlow = Color(0xFFFFC145).copy(alpha = 0.18f),
              horizonGlow = Color(0xFF60A5FA).copy(alpha = 0.15f),
            )
        }

      condition == WeatherCondition.HEAVY_RAIN ->
        BackdropSet(
          top = if (timeOfDay == TimeOfDayPhase.NIGHT || timeOfDay == TimeOfDayPhase.DUSK) Color(0xFF141923) else Color(0xFF2B3442),
          mid = if (timeOfDay == TimeOfDayPhase.NIGHT || timeOfDay == TimeOfDayPhase.DUSK) Color(0xFF12161F) else Color(0xFF222936),
          bottom = if (timeOfDay == TimeOfDayPhase.NIGHT || timeOfDay == TimeOfDayPhase.DUSK) Color(0xFF0B0E14) else Color(0xFF171C25),
          ambientGlow = Color(0xFF38BDF8).copy(alpha = 0.18f),
          horizonGlow = Color(0xFF64748B).copy(alpha = 0.16f),
        )

      // Snowfall: crisp alpine ice-ivory in day, deep midnight alpine blue at night
      condition == WeatherCondition.SNOW ->
        when (timeOfDay) {
          TimeOfDayPhase.NIGHT ->
            BackdropSet(
              top = Color(0xFF181E2B),
              mid = Color(0xFF1C2230),
              bottom = Color(0xFF11151F),
              ambientGlow = Color(0xFFD8E8FF).copy(alpha = 0.16f),
              horizonGlow = Color(0xFF93C5FD).copy(alpha = 0.10f),
            )
          TimeOfDayPhase.DUSK ->
            BackdropSet(
              top = Color(0xFF262B3D),
              mid = Color(0xFF202536),
              bottom = Color(0xFF151926),
              ambientGlow = Color(0xFFC7D8F8).copy(alpha = 0.18f),
              horizonGlow = Color(0xFFE0A3BA).copy(alpha = 0.14f),
            )
          else ->
            BackdropSet(
              top = Color(0xFFEDF3FA),
              mid = Color(0xFFE5EEF8),
              bottom = Color(0xFFD6E2F0),
              ambientGlow = Color(0xFFFFFFFF).copy(alpha = 0.55f),
              horizonGlow = Color(0xFFBAE6FD).copy(alpha = 0.25f),
            )
        }

      // Rain / Drizzle: cool misty slate-silver in day, wet deep navy at night
      condition == WeatherCondition.RAIN || condition == WeatherCondition.DRIZZLE ->
        when (timeOfDay) {
          TimeOfDayPhase.NIGHT ->
            BackdropSet(
              top = Color(0xFF161A22),
              mid = Color(0xFF191D26),
              bottom = Color(0xFF10131A),
              ambientGlow = Color(0xFF38BDF8).copy(alpha = 0.14f),
              horizonGlow = Color(0xFF1E3A5F).copy(alpha = 0.20f),
            )
          TimeOfDayPhase.DUSK ->
            BackdropSet(
              top = Color(0xFF232838),
              mid = Color(0xFF1E2331),
              bottom = Color(0xFF141824),
              ambientGlow = Color(0xFF60A5FA).copy(alpha = 0.18f),
              horizonGlow = Color(0xFF9F6B88).copy(alpha = 0.14f),
            )
          else ->
            BackdropSet(
              top = Color(0xFFD5DFEC),
              mid = Color(0xFFCAD6E5),
              bottom = Color(0xFFB8C7D9),
              ambientGlow = Color(0xFFEBF5FF).copy(alpha = 0.42f),
              horizonGlow = Color(0xFF7DD3FC).copy(alpha = 0.22f),
            )
        }

      // Overcast / Fog: mineral mist gradient tinted softly by sun elevation
      condition == WeatherCondition.OVERCAST || condition == WeatherCondition.FOG ->
        when (timeOfDay) {
          TimeOfDayPhase.NIGHT ->
            BackdropSet(
              top = Color(0xFF202329),
              mid = Color(0xFF1C1E23),
              bottom = Color(0xFF131418),
              ambientGlow = Color(0xFFD2DAE8).copy(alpha = 0.12f),
              horizonGlow = Color(0xFF323741).copy(alpha = 0.22f),
            )
          TimeOfDayPhase.DUSK ->
            BackdropSet(
              top = Color(0xFF2D2E3B),
              mid = Color(0xFF252632),
              bottom = Color(0xFF191A24),
              ambientGlow = Color(0xFFC5BEDB).copy(alpha = 0.16f),
              horizonGlow = Color(0xFFD98494).copy(alpha = 0.14f),
            )
          TimeOfDayPhase.DAWN, TimeOfDayPhase.GOLDEN_HOUR ->
            BackdropSet(
              top = Color(0xFFEAE2DF),
              mid = Color(0xFFE2D9D6),
              bottom = Color(0xFFD2C8C7),
              ambientGlow = Color(0xFFFFC8AE).copy(alpha = 0.30f),
              horizonGlow = Color(0xFFF4A28C).copy(alpha = 0.18f),
            )
          else ->
            BackdropSet(
              top = Color(0xFFE8ECF2),
              mid = Color(0xFFDFE4EC),
              bottom = Color(0xFFCFD6E2),
              ambientGlow = Color(0xFFFFFFFF).copy(alpha = 0.46f),
              horizonGlow = Color(0xFFB8C4D6).copy(alpha = 0.22f),
            )
        }

      // Clear / Partly Cloudy: full astronomical time-of-day sculptural studio lighting
      else -> {
        val isPartlyCloudy = condition == WeatherCondition.PARTLY_CLOUDY
        when (timeOfDay) {
          TimeOfDayPhase.DAWN ->
            BackdropSet(
              top = if (isPartlyCloudy) Color(0xFFEEE4E0) else Color(0xFFF6EBE5),
              mid = if (isPartlyCloudy) Color(0xFFF5ECE6) else Color(0xFFFCF4EE),
              bottom = if (isPartlyCloudy) Color(0xFFE4D8D4) else Color(0xFFEDE0DA),
              ambientGlow = Color(0xFFFF8C6B).copy(alpha = if (isPartlyCloudy) 0.22f else 0.30f),
              horizonGlow = Color(0xFFFFB496).copy(alpha = 0.26f),
            )
          TimeOfDayPhase.MORNING ->
            BackdropSet(
              top = if (isPartlyCloudy) Color(0xFFE9F0FA) else Color(0xFFF1F6FD),
              mid = if (isPartlyCloudy) Color(0xFFF3F6FC) else Color(0xFFFAFBFD),
              bottom = if (isPartlyCloudy) Color(0xFFDFE6F2) else Color(0xFFE8EEF8),
              ambientGlow = Color(0xFFFF7A59).copy(alpha = if (isPartlyCloudy) 0.16f else 0.22f),
              horizonGlow = Color(0xFFD8E8FC).copy(alpha = 0.32f),
            )
          TimeOfDayPhase.DAYLIGHT ->
            BackdropSet(
              top = if (isPartlyCloudy) Color(0xFFEDF2FA) else Color(0xFFF7FAFF),
              mid = if (isPartlyCloudy) Color(0xFFF4F6FB) else Color(0xFFFAFBFD),
              bottom = if (isPartlyCloudy) Color(0xFFE2E8F2) else Color(0xFFECF1F9),
              ambientGlow = Color(0xFFFF6B4A).copy(alpha = if (isPartlyCloudy) 0.13f else 0.18f),
              horizonGlow = Color(0xFFE2ECFA).copy(alpha = 0.28f),
            )
          TimeOfDayPhase.GOLDEN_HOUR ->
            BackdropSet(
              top = if (isPartlyCloudy) Color(0xFFF3E6DC) else Color(0xFFFAEDE2),
              mid = if (isPartlyCloudy) Color(0xFFF8EFE8) else Color(0xFFFCF4EC),
              bottom = if (isPartlyCloudy) Color(0xFFE6D5C9) else Color(0xFFEEDDD0),
              ambientGlow = Color(0xFFFF7A3B).copy(alpha = if (isPartlyCloudy) 0.24f else 0.32f),
              horizonGlow = Color(0xFFFFB36B).copy(alpha = 0.28f),
            )
          TimeOfDayPhase.DUSK ->
            BackdropSet(
              top = Color(0xFF2B283E),
              mid = Color(0xFF232132),
              bottom = Color(0xFF161522),
              ambientGlow = Color(0xFFFF5C77).copy(alpha = 0.22f),
              horizonGlow = Color(0xFF7B61FF).copy(alpha = 0.16f),
            )
          TimeOfDayPhase.NIGHT ->
            BackdropSet(
              top = Color(0xFF1D1E21),
              mid = Color(0xFF191A1E),
              bottom = Color(0xFF121316),
              ambientGlow = Color(0xFFDDE6F5).copy(alpha = 0.16f),
              horizonGlow = Color(0xFF2E3440).copy(alpha = 0.20f),
            )
        }
      }
    }
  }

  private data class Quad(val a: Float, val b: Float, val c: Float, val d: Float)

  private data class BackdropSet(
    val top: Color,
    val mid: Color,
    val bottom: Color,
    val ambientGlow: Color,
    val horizonGlow: Color,
  )
}

@Composable
fun rememberAnimatedAtmosphere(target: AtmosphereLighting): AtmosphereLighting {
  val colorSpec = tween<Color>(durationMillis = 650, easing = FastOutSlowInEasing)
  val floatSpec = tween<Float>(durationMillis = 650, easing = FastOutSlowInEasing)

  val backdropTop by animateColorAsState(target.backdropTop, colorSpec, label = "atmo_top")
  val backdropMid by animateColorAsState(target.backdropMid, colorSpec, label = "atmo_mid")
  val backdropBottom by animateColorAsState(target.backdropBottom, colorSpec, label = "atmo_bot")
  val ambientGlowColor by animateColorAsState(target.ambientGlowColor, colorSpec, label = "atmo_glow")
  val horizonGlowColor by animateColorAsState(target.horizonGlowColor, colorSpec, label = "atmo_horizon")

  val ambientGlowCenterX by animateFloatAsState(target.ambientGlowCenterX, floatSpec, label = "atmo_gx")
  val ambientGlowCenterY by animateFloatAsState(target.ambientGlowCenterY, floatSpec, label = "atmo_gy")
  val ambientGlowRadiusFactor by animateFloatAsState(target.ambientGlowRadiusFactor, floatSpec, label = "atmo_gr")
  val keyLightX by animateFloatAsState(target.keyLightX, floatSpec, label = "atmo_lx")
  val keyLightY by animateFloatAsState(target.keyLightY, floatSpec, label = "atmo_ly")
  val ambientIntensity by animateFloatAsState(target.ambientIntensity, floatSpec, label = "atmo_amb")
  val specularStrength by animateFloatAsState(target.specularStrength, floatSpec, label = "atmo_spec")
  val shadowOpacity by animateFloatAsState(target.shadowOpacity, floatSpec, label = "atmo_sh")
  val hazeDensity by animateFloatAsState(target.hazeDensity, floatSpec, label = "atmo_haze")
  val rimLightIntensity by animateFloatAsState(target.rimLightIntensity, floatSpec, label = "atmo_rim_i")
  val starVisibility by animateFloatAsState(target.starVisibility, floatSpec, label = "atmo_star")

  val sunCoreColor by animateColorAsState(target.sunCoreColor, colorSpec, label = "atmo_sc")
  val sunMidColor by animateColorAsState(target.sunMidColor, colorSpec, label = "atmo_sm")
  val sunEdgeColor by animateColorAsState(target.sunEdgeColor, colorSpec, label = "atmo_se")
  val cloudHighlightColor by animateColorAsState(target.cloudHighlightColor, colorSpec, label = "atmo_ch")
  val cloudBodyColor by animateColorAsState(target.cloudBodyColor, colorSpec, label = "atmo_cb")
  val cloudShadowColor by animateColorAsState(target.cloudShadowColor, colorSpec, label = "atmo_cs")
  val rimLightColor by animateColorAsState(target.rimLightColor, colorSpec, label = "atmo_rim")
  val floorShadowColor by animateColorAsState(target.floorShadowColor, colorSpec, label = "atmo_flr")
  val heroNumeralTop by animateColorAsState(target.heroNumeralTop, colorSpec, label = "atmo_ht")
  val heroNumeralMid by animateColorAsState(target.heroNumeralMid, colorSpec, label = "atmo_hm")
  val heroNumeralBottom by animateColorAsState(target.heroNumeralBottom, colorSpec, label = "atmo_hb")
  val heroRimHighlight by animateColorAsState(target.heroRimHighlight, colorSpec, label = "atmo_hr")
  val heroCastShadow by animateColorAsState(target.heroCastShadow, colorSpec, label = "atmo_hs")

  return AtmosphereLighting(
    timeOfDay = target.timeOfDay,
    condition = target.condition,
    backdropTop = backdropTop,
    backdropMid = backdropMid,
    backdropBottom = backdropBottom,
    ambientGlowColor = ambientGlowColor,
    ambientGlowCenterX = ambientGlowCenterX,
    ambientGlowCenterY = ambientGlowCenterY,
    ambientGlowRadiusFactor = ambientGlowRadiusFactor,
    horizonGlowColor = horizonGlowColor,
    keyLightX = keyLightX,
    keyLightY = keyLightY,
    ambientIntensity = ambientIntensity,
    specularStrength = specularStrength,
    shadowOpacity = shadowOpacity,
    hazeDensity = hazeDensity,
    sunCoreColor = sunCoreColor,
    sunMidColor = sunMidColor,
    sunEdgeColor = sunEdgeColor,
    cloudHighlightColor = cloudHighlightColor,
    cloudBodyColor = cloudBodyColor,
    cloudShadowColor = cloudShadowColor,
    rimLightColor = rimLightColor,
    rimLightIntensity = rimLightIntensity,
    floorShadowColor = floorShadowColor,
    starVisibility = starVisibility,
    heroNumeralTop = heroNumeralTop,
    heroNumeralMid = heroNumeralMid,
    heroNumeralBottom = heroNumeralBottom,
    heroRimHighlight = heroRimHighlight,
    heroCastShadow = heroCastShadow,
  )
}
