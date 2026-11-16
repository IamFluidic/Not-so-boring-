package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val AntonFontFamily =
  FontFamily(
    Font(R.font.anton, FontWeight.Normal),
    Font(R.font.anton, FontWeight.Bold),
    Font(R.font.anton, FontWeight.ExtraBold),
    Font(R.font.anton, FontWeight.Black),
  )

@OptIn(ExperimentalTextApi::class)
val OswaldFontFamily =
  FontFamily(
    Font(
      resId = R.font.oswald,
      weight = FontWeight.Medium,
      variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
      resId = R.font.oswald,
      weight = FontWeight.SemiBold,
      variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
      resId = R.font.oswald,
      weight = FontWeight.Bold,
      variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
  )

@OptIn(ExperimentalTextApi::class)
val SpaceGroteskFontFamily =
  FontFamily(
    Font(
      resId = R.font.space_grotesk,
      weight = FontWeight.Normal,
      variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
      resId = R.font.space_grotesk,
      weight = FontWeight.Medium,
      variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
      resId = R.font.space_grotesk,
      weight = FontWeight.SemiBold,
      variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
      resId = R.font.space_grotesk,
      weight = FontWeight.Bold,
      variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
      resId = R.font.space_grotesk,
      weight = FontWeight.ExtraBold,
      variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
  )

@OptIn(ExperimentalTextApi::class)
val PlusJakartaFontFamily =
  FontFamily(
    Font(
      resId = R.font.plus_jakarta_sans,
      weight = FontWeight.Normal,
      variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
      resId = R.font.plus_jakarta_sans,
      weight = FontWeight.Medium,
      variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
      resId = R.font.plus_jakarta_sans,
      weight = FontWeight.SemiBold,
      variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
      resId = R.font.plus_jakarta_sans,
      weight = FontWeight.Bold,
      variationSettings = FontVariation.Settings(FontVariation.weight(800)),
    ),
    Font(
      resId = R.font.plus_jakarta_sans,
      weight = FontWeight.ExtraBold,
      variationSettings = FontVariation.Settings(FontVariation.weight(800)),
    ),
  )

@OptIn(ExperimentalTextApi::class)
val JetBrainsMonoFontFamily =
  FontFamily(
    Font(
      resId = R.font.jetbrains_mono,
      weight = FontWeight.Normal,
      variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
      resId = R.font.jetbrains_mono,
      weight = FontWeight.Medium,
      variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
      resId = R.font.jetbrains_mono,
      weight = FontWeight.SemiBold,
      variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
    Font(
      resId = R.font.jetbrains_mono,
      weight = FontWeight.Bold,
      variationSettings = FontVariation.Settings(FontVariation.weight(800)),
    ),
  )

val SkyPopTypography =
  Typography(
    displayLarge =
      TextStyle(
        fontFamily = AntonFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 148.sp,
        lineHeight = 136.sp,
        letterSpacing = (-2).sp,
      ),
    displayMedium =
      TextStyle(
        fontFamily = OswaldFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 44.sp,
        lineHeight = 46.sp,
        letterSpacing = (-1).sp,
      ),
    headlineMedium =
      TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp,
      ),
    titleLarge =
      TextStyle(
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
      ),
    titleMedium =
      TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
      ),
    bodyLarge =
      TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 23.sp,
      ),
    bodyMedium =
      TextStyle(
        fontFamily = PlusJakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
      ),
    labelLarge =
      TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.6.sp,
      ),
    labelMedium =
      TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.9.sp,
      ),
    labelSmall =
      TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 0.8.sp,
      ),
  )
