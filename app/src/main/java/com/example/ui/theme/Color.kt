package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class WeatherSkin(
  val id: String,
  val displayName: String,
  val tagline: String,
  val isDark: Boolean,
) {
  SUNLIT_CLAY("sunlit_clay", "Studio Sculpt", "Crisp white canvas, charcoal & crimson sun", false),
  MIDNIGHT_ARCADE("midnight_arcade", "Midnight Arcade", "Deep obsidian & electric cyan", true),
  MATCHA_MIST("matcha_mist", "Matcha Mist", "Soft botanical sage & yuzu", false),
  COBALT_STUDIO("cobalt_studio", "Cobalt Studio", "Blueprint navy & coral flare", true);

  companion object {
    fun fromId(id: String?): WeatherSkin = entries.firstOrNull { it.id == id } ?: SUNLIT_CLAY
  }
}

@Immutable
data class SkyPopColors(
  val skin: WeatherSkin,
  val background: Color,
  val backgroundDeep: Color,
  val surface: Color,
  val surfaceElevated: Color,
  val surfaceHighlight: Color,
  val surfaceBorder: Color,
  val surfaceShadow: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val textMuted: Color,
  val accent: Color,
  val onAccent: Color,
  val secondaryAccent: Color,
  val sunGold: Color,
  val rainBlue: Color,
  val mintGood: Color,
  val amberWarn: Color,
  val coralAlert: Color,
  val sculptCloud: Color,
  val sculptCloudShadow: Color,
  val sculptSun: Color,
  val isDark: Boolean,
)

val SunlitClayColors =
  SkyPopColors(
    skin = WeatherSkin.SUNLIT_CLAY,
    background = Color(0xFFFAFAFC),
    backgroundDeep = Color(0xFFE6E8EE),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF3F4F8),
    surfaceHighlight = Color(0xFFFFFFFF),
    surfaceBorder = Color(0xFFE1E3EA),
    surfaceShadow = Color(0xFFD0D4DF),
    textPrimary = Color(0xFF1A1B1F),
    textSecondary = Color(0xFF4E525E),
    textMuted = Color(0xFF8A909E),
    accent = Color(0xFFFF2E43),
    onAccent = Color(0xFFFFFFFF),
    secondaryAccent = Color(0xFF1FA2FF),
    sunGold = Color(0xFFFFB01F),
    rainBlue = Color(0xFF1FA2FF),
    mintGood = Color(0xFF12A150),
    amberWarn = Color(0xFFE58500),
    coralAlert = Color(0xFFFF2E43),
    sculptCloud = Color(0xFF23252A),
    sculptCloudShadow = Color(0xFF111216),
    sculptSun = Color(0xFFFF243D),
    isDark = false,
  )

val MidnightArcadeColors =
  SkyPopColors(
    skin = WeatherSkin.MIDNIGHT_ARCADE,
    background = Color(0xFF0C1017),
    backgroundDeep = Color(0xFF06090E),
    surface = Color(0xFF161C26),
    surfaceElevated = Color(0xFF1E2633),
    surfaceHighlight = Color(0xFF2E3A4D),
    surfaceBorder = Color(0xFF273142),
    surfaceShadow = Color(0xFF05070B),
    textPrimary = Color(0xFFF4F7FB),
    textSecondary = Color(0xFFAEBACB),
    textMuted = Color(0xFF707E93),
    accent = Color(0xFF22D3EE),
    onAccent = Color(0xFF06161B),
    secondaryAccent = Color(0xFFFF9F1C),
    sunGold = Color(0xFFFFC145),
    rainBlue = Color(0xFF38BDF8),
    mintGood = Color(0xFF34D399),
    amberWarn = Color(0xFFFBBF24),
    coralAlert = Color(0xFFFB7185),
    sculptCloud = Color(0xFF3B4659),
    sculptCloudShadow = Color(0xFF1E2532),
    sculptSun = Color(0xFFFF9F1C),
    isDark = true,
  )

val MatchaMistColors =
  SkyPopColors(
    skin = WeatherSkin.MATCHA_MIST,
    background = Color(0xFFEBF2EA),
    backgroundDeep = Color(0xFFDCE7DA),
    surface = Color(0xFFF9FCF8),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceHighlight = Color(0xFFFFFFFF),
    surfaceBorder = Color(0xFFC8DAC5),
    surfaceShadow = Color(0xFFBDCEBA),
    textPrimary = Color(0xFF13261C),
    textSecondary = Color(0xFF435D4F),
    textMuted = Color(0xFF6F887A),
    accent = Color(0xFF15803D),
    onAccent = Color(0xFFFFFFFF),
    secondaryAccent = Color(0xFFEAB308),
    sunGold = Color(0xFFF59E0B),
    rainBlue = Color(0xFF0284C7),
    mintGood = Color(0xFF16A34A),
    amberWarn = Color(0xFFD97706),
    coralAlert = Color(0xFFDC2626),
    sculptCloud = Color(0xFF283D32),
    sculptCloudShadow = Color(0xFF15241C),
    sculptSun = Color(0xFFF59E0B),
    isDark = false,
  )

val CobaltStudioColors =
  SkyPopColors(
    skin = WeatherSkin.COBALT_STUDIO,
    background = Color(0xFF0D1B3E),
    backgroundDeep = Color(0xFF08122B),
    surface = Color(0xFF162752),
    surfaceElevated = Color(0xFF1D3266),
    surfaceHighlight = Color(0xFF314D8C),
    surfaceBorder = Color(0xFF28417A),
    surfaceShadow = Color(0xFF060E22),
    textPrimary = Color(0xFFF1F6FF),
    textSecondary = Color(0xFFB5C7EA),
    textMuted = Color(0xFF7B94C4),
    accent = Color(0xFFFF6B4A),
    onAccent = Color(0xFFFFFFFF),
    secondaryAccent = Color(0xFF60A5FA),
    sunGold = Color(0xFFFFCB47),
    rainBlue = Color(0xFF60A5FA),
    mintGood = Color(0xFF4ADE80),
    amberWarn = Color(0xFFFACC15),
    coralAlert = Color(0xFFFB7185),
    sculptCloud = Color(0xFF395591),
    sculptCloudShadow = Color(0xFF1E3261),
    sculptSun = Color(0xFFFF6B4A),
    isDark = true,
  )

val StudioNightColors =
  SkyPopColors(
    skin = WeatherSkin.SUNLIT_CLAY,
    background = Color(0xFF1D1E21),
    backgroundDeep = Color(0xFF131417),
    surface = Color(0xFF26282C),
    surfaceElevated = Color(0xFF2E3136),
    surfaceHighlight = Color(0xFF3F434B),
    surfaceBorder = Color(0xFF383B42),
    surfaceShadow = Color(0xFF0E0F12),
    textPrimary = Color(0xFFF2F4F8),
    textSecondary = Color(0xFFB5BAC5),
    textMuted = Color(0xFF838996),
    accent = Color(0xFFE6ECF5),
    onAccent = Color(0xFF141518),
    secondaryAccent = Color(0xFF38BDF8),
    sunGold = Color(0xFFFFC145),
    rainBlue = Color(0xFF38BDF8),
    mintGood = Color(0xFF34D399),
    amberWarn = Color(0xFFFBBF24),
    coralAlert = Color(0xFFFF4D5E),
    sculptCloud = Color(0xFF2B2D32),
    sculptCloudShadow = Color(0xFF141518),
    sculptSun = Color(0xFFFF243D),
    isDark = true,
  )

fun WeatherSkin.toPalette(isNightAtmosphere: Boolean = false): SkyPopColors =
  when (this) {
    WeatherSkin.SUNLIT_CLAY -> if (isNightAtmosphere) StudioNightColors else SunlitClayColors
    WeatherSkin.MIDNIGHT_ARCADE -> MidnightArcadeColors
    WeatherSkin.MATCHA_MIST -> MatchaMistColors
    WeatherSkin.COBALT_STUDIO -> CobaltStudioColors
  }
