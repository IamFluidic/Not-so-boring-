package com.example.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.model.CityWeather
import com.example.data.model.SavedCity
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.UnitFormatter
import com.example.data.model.WeatherCondition
import com.example.data.model.WeatherPreferences
import com.example.data.repository.WittyCopyGenerator
import com.example.ui.components.BevelProfile
import com.example.ui.components.BeveledNumeralRenderer
import com.example.ui.theme.AtmosphereEngine
import com.example.ui.theme.AtmosphereLighting
import com.example.ui.theme.SkyPopColors
import com.example.ui.theme.WeatherSkin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class WidgetSizeStyle {
  COMPACT,
  MEDIUM,
  EXPANDED,
}

data class WidgetForecastHourItem(
  val label: String,
  val tempDisplay: String,
  val condition: WeatherCondition,
  val isDay: Boolean,
  val precipProb: Int,
)

data class WidgetSnapshot(
  val cityName: String,
  val regionOrCountry: String,
  val localTimeLabel: String,
  val currentTempDisplay: Int,
  val feelsLikeDisplay: Int,
  val highTempDisplay: Int,
  val lowTempDisplay: Int,
  val unitSymbol: String,
  val condition: WeatherCondition,
  val isDay: Boolean,
  val timeOfDayPhase: TimeOfDayPhase,
  val cloudCoverPct: Int,
  val humidityPct: Int,
  val windDisplay: String,
  val uvDisplay: String,
  val wittyHeadline: String,
  val hourlyItems: List<WidgetForecastHourItem>,
) {
  companion object {
    fun fromCityWeather(
      weather: CityWeather,
      prefs: WeatherPreferences,
    ): WidgetSnapshot {
      val useF = prefs.useFahrenheit
      val useMph = prefs.useMph
      val currentPoint = weather.hourly.firstOrNull()
      val condition = currentPoint?.condition ?: weather.condition
      val isDay = currentPoint?.isDay ?: weather.isDay
      val tempC = currentPoint?.tempC ?: weather.currentTempC
      val feelsC = currentPoint?.feelsLikeC ?: weather.feelsLikeC
      val windKmh = currentPoint?.windSpeedKmh ?: weather.windSpeedKmh
      val humidity = currentPoint?.humidity ?: weather.humidity
      val uv = currentPoint?.uvIndex ?: weather.uvIndex
      val precipProb = currentPoint?.precipProb ?: weather.precipProbNow
      val cloudCover = currentPoint?.cloudCoverPct ?: weather.cloudCoverPct
      val briefing =
        WittyCopyGenerator.generate(
          condition = condition,
          tempC = tempC,
          feelsLikeC = feelsC,
          windSpeedKmh = windKmh,
          precipProb = precipProb,
          uvIndex = uv,
          isDay = isDay,
        )

      val hourlySlice =
        weather.hourly.take(5).mapIndexed { index, pt ->
          WidgetForecastHourItem(
            label = if (index == 0) "NOW" else pt.hourLabel.uppercase(),
            tempDisplay = "${UnitFormatter.formatTemp(pt.tempC, useF)}°",
            condition = pt.condition,
            isDay = pt.isDay,
            precipProb = pt.precipProb,
          )
        }

      return WidgetSnapshot(
        cityName = weather.city.name,
        regionOrCountry = weather.city.country.ifBlank { weather.city.region },
        localTimeLabel = weather.localTimeDisplay,
        currentTempDisplay = UnitFormatter.formatTemp(tempC, useF),
        feelsLikeDisplay = UnitFormatter.formatTemp(feelsC, useF),
        highTempDisplay = UnitFormatter.formatTemp(weather.todayHighC, useF),
        lowTempDisplay = UnitFormatter.formatTemp(weather.todayLowC, useF),
        unitSymbol = UnitFormatter.tempUnitSymbol(useF),
        condition = condition,
        isDay = isDay,
        timeOfDayPhase = weather.timeOfDayPhase,
        cloudCoverPct = cloudCover,
        humidityPct = humidity,
        windDisplay =
          "${UnitFormatter.formatWind(windKmh, useMph)} ${UnitFormatter.windUnitLabel(useMph)}",
        uvDisplay = uv.roundToInt().toString(),
        wittyHeadline = briefing.headline,
        hourlyItems = hourlySlice,
      )
    }

    fun fallback(city: SavedCity, prefs: WeatherPreferences): WidgetSnapshot {
      val useF = prefs.useFahrenheit
      return WidgetSnapshot(
        cityName = city.name,
        regionOrCountry = city.country.ifBlank { city.region },
        localTimeLabel = "Tap to sync",
        currentTempDisplay = UnitFormatter.formatTemp(21.0, useF),
        feelsLikeDisplay = UnitFormatter.formatTemp(21.0, useF),
        highTempDisplay = UnitFormatter.formatTemp(24.0, useF),
        lowTempDisplay = UnitFormatter.formatTemp(15.0, useF),
        unitSymbol = UnitFormatter.tempUnitSymbol(useF),
        condition = WeatherCondition.PARTLY_CLOUDY,
        isDay = true,
        timeOfDayPhase = TimeOfDayPhase.DAYLIGHT,
        cloudCoverPct = 32,
        humidityPct = 54,
        windDisplay = if (prefs.useMph) "8 mph" else "13 km/h",
        uvDisplay = "5",
        wittyHeadline = "Crisp skies on deck — tap to refresh live telemetry.",
        hourlyItems =
          listOf(
            WidgetForecastHourItem(
              "NOW",
              "${UnitFormatter.formatTemp(21.0, useF)}°",
              WeatherCondition.PARTLY_CLOUDY,
              true,
              10,
            ),
            WidgetForecastHourItem(
              "1PM",
              "${UnitFormatter.formatTemp(22.0, useF)}°",
              WeatherCondition.CLEAR,
              true,
              5,
            ),
            WidgetForecastHourItem(
              "2PM",
              "${UnitFormatter.formatTemp(24.0, useF)}°",
              WeatherCondition.CLEAR,
              true,
              5,
            ),
            WidgetForecastHourItem(
              "3PM",
              "${UnitFormatter.formatTemp(23.0, useF)}°",
              WeatherCondition.PARTLY_CLOUDY,
              true,
              15,
            ),
            WidgetForecastHourItem(
              "4PM",
              "${UnitFormatter.formatTemp(20.0, useF)}°",
              WeatherCondition.PARTLY_CLOUDY,
              true,
              20,
            ),
          ),
      )
    }
  }
}

object SkyPopWidgetRenderer {

  fun resolveSizeStyle(widthDp: Int, heightDp: Int): WidgetSizeStyle =
    when {
      heightDp >= 185 && widthDp >= 220 -> WidgetSizeStyle.EXPANDED
      widthDp >= 215 -> WidgetSizeStyle.MEDIUM
      else -> WidgetSizeStyle.COMPACT
    }

  fun renderWidgetBitmap(
    context: Context,
    snapshot: WidgetSnapshot,
    preferences: WeatherPreferences,
    widthPx: Int,
    heightPx: Int,
    sizeStyle: WidgetSizeStyle,
  ): Bitmap {
    val safeW = widthPx.coerceIn(220, 1440)
    val safeH = heightPx.coerceIn(180, 1440)
    val bitmap = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val resolved =
      AtmosphereEngine.resolve(
        skin = preferences.skin,
        timeOfDay = snapshot.timeOfDayPhase,
        condition = snapshot.condition,
        cloudCoverPct = snapshot.cloudCoverPct,
        appearanceMode = preferences.appearanceMode,
      )
    val colors = resolved.colors
    val lighting = resolved.lighting

    val antonTypeface =
      runCatching { ResourcesCompat.getFont(context, R.font.anton) }.getOrNull()
        ?: Typeface.create("sans-serif-condensed", Typeface.BOLD)
    val groteskTypeface =
      runCatching { ResourcesCompat.getFont(context, R.font.space_grotesk) }.getOrNull()
        ?: Typeface.create("sans-serif-medium", Typeface.BOLD)
    val jakartaTypeface =
      runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull()
        ?: Typeface.create("sans-serif", Typeface.NORMAL)
    val monoTypeface =
      runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull()
        ?: Typeface.MONOSPACE

    val w = safeW.toFloat()
    val h = safeH.toFloat()
    val cornerRadius = (minOf(w, h) * 0.13f).coerceIn(28f, 54f)

    // Clip to tactile rounded card silhouette
    val cardRect = RectF(0f, 0f, w, h)
    val clipPath =
      Path().apply { addRoundRect(cardRect, cornerRadius, cornerRadius, Path.Direction.CW) }
    canvas.save()
    canvas.clipPath(clipPath)

    // 1. Atmospheric sky gradient background
    drawAtmosphericBackdrop(canvas, w, h, colors, lighting, snapshot)

    // 2. Layout content by widget size
    when (sizeStyle) {
      WidgetSizeStyle.COMPACT ->
        drawCompactLayout(
          canvas = canvas,
          w = w,
          h = h,
          snapshot = snapshot,
          skin = preferences.skin,
          colors = colors,
          lighting = lighting,
          antonTypeface = antonTypeface,
          groteskTypeface = groteskTypeface,
          jakartaTypeface = jakartaTypeface,
          monoTypeface = monoTypeface,
        )

      WidgetSizeStyle.MEDIUM ->
        drawMediumLayout(
          canvas = canvas,
          w = w,
          h = h,
          snapshot = snapshot,
          skin = preferences.skin,
          colors = colors,
          lighting = lighting,
          antonTypeface = antonTypeface,
          groteskTypeface = groteskTypeface,
          jakartaTypeface = jakartaTypeface,
          monoTypeface = monoTypeface,
        )

      WidgetSizeStyle.EXPANDED ->
        drawExpandedLayout(
          canvas = canvas,
          w = w,
          h = h,
          snapshot = snapshot,
          skin = preferences.skin,
          colors = colors,
          lighting = lighting,
          antonTypeface = antonTypeface,
          groteskTypeface = groteskTypeface,
          jakartaTypeface = jakartaTypeface,
          monoTypeface = monoTypeface,
        )
    }

    // 3. Outer specular glassmorphic rim border
    val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (minOf(w, h) * 0.011f).coerceIn(2f, 4.5f)
        shader =
          LinearGradient(
            0f,
            0f,
            w * 0.8f,
            h,
            intArrayOf(
              colors.surfaceHighlight.copy(alpha = if (colors.isDark) 0.42f else 0.72f).toArgb(),
              colors.surfaceBorder.copy(alpha = 0.25f).toArgb(),
              colors.surfaceShadow.copy(alpha = 0.45f).toArgb(),
            ),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
          )
      }
    val inset = borderPaint.strokeWidth * 0.5f
    canvas.drawRoundRect(
      RectF(inset, inset, w - inset, h - inset),
      cornerRadius - inset,
      cornerRadius - inset,
      borderPaint,
    )

    canvas.restore()
    return bitmap
  }

  private fun drawAtmosphericBackdrop(
    canvas: Canvas,
    w: Float,
    h: Float,
    colors: SkyPopColors,
    lighting: AtmosphereLighting,
    snapshot: WidgetSnapshot,
  ) {
    val bgPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            0f,
            0f,
            0f,
            h,
            intArrayOf(
              lighting.backdropTop.toArgb(),
              lighting.backdropMid.toArgb(),
              lighting.backdropBottom.toArgb(),
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawRect(0f, 0f, w, h, bgPaint)

    // Celestial radial glow
    val glowX = w * 0.78f
    val glowY = h * 0.28f
    val glowRadius = maxOf(w, h) * 0.68f
    val glowColor =
      if (snapshot.isDay && !colors.isDark) {
        lighting.sunCoreColor.copy(alpha = 0.36f)
      } else {
        lighting.ambientGlowColor.copy(alpha = 0.30f)
      }
    val glowPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          RadialGradient(
            glowX,
            glowY,
            glowRadius,
            intArrayOf(
              glowColor.toArgb(),
              lighting.ambientGlowColor.copy(alpha = 0.10f).toArgb(),
              AndroidColor.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawRect(0f, 0f, w, h, glowPaint)

    // Starlight speckles at night
    if (lighting.starVisibility > 0.12f || colors.isDark) {
      val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
      val starCoords =
        arrayOf(
          0.14f to 0.18f,
          0.28f to 0.11f,
          0.46f to 0.22f,
          0.62f to 0.12f,
          0.86f to 0.16f,
          0.91f to 0.36f,
          0.19f to 0.42f,
        )
      for ((idx, pair) in starCoords.withIndex()) {
        val alpha = (0.25f + (idx % 3) * 0.18f) * lighting.starVisibility.coerceAtLeast(0.45f)
        starPaint.color = Color.White.copy(alpha = alpha.coerceIn(0f, 0.75f)).toArgb()
        val r = if (idx % 2 == 0) 2.2f else 1.5f
        canvas.drawCircle(w * pair.first, h * pair.second, r, starPaint)
      }
    }
  }

  private fun drawCompactLayout(
    canvas: Canvas,
    w: Float,
    h: Float,
    snapshot: WidgetSnapshot,
    skin: WeatherSkin,
    colors: SkyPopColors,
    lighting: AtmosphereLighting,
    antonTypeface: Typeface,
    groteskTypeface: Typeface,
    jakartaTypeface: Typeface,
    monoTypeface: Typeface,
  ) {
    val pad = (minOf(w, h) * 0.085f).coerceIn(16f, 28f)

    // Top-right mini sculptural celestial diorama
    val orbRadius = (minOf(w, h) * 0.17f).coerceIn(24f, 52f)
    val orbCenterX = w - pad - orbRadius * 0.95f
    val orbCenterY = pad + orbRadius * 0.95f
    drawSculpturalWeatherDiorama(
      canvas = canvas,
      cx = orbCenterX,
      cy = orbCenterY,
      radius = orbRadius,
      condition = snapshot.condition,
      isDay = snapshot.isDay,
      cloudCoverPct = snapshot.cloudCoverPct,
      colors = colors,
      lighting = lighting,
    )

    // City pill & condition on top-left
    val cityPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = groteskTypeface
        textSize = (h * 0.095f).coerceIn(20f, 34f)
        color = colors.textPrimary.toArgb()
        isFakeBoldText = true
      }
    val maxCityWidth = (orbCenterX - orbRadius - pad * 1.3f).coerceAtLeast(w * 0.42f)
    val cityTitle = ellipsizeText(snapshot.cityName, cityPaint, maxCityWidth)
    val cityBaseline = pad + cityPaint.textSize * 0.88f
    canvas.drawText(cityTitle, pad, cityBaseline, cityPaint)

    val condPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = monoTypeface
        textSize = (h * 0.056f).coerceIn(13f, 21f)
        color = colors.secondaryAccent.toArgb()
        letterSpacing = 0.06f
      }
    val condBaseline = cityBaseline + condPaint.textSize * 1.35f
    canvas.drawText(snapshot.condition.label.uppercase(), pad, condBaseline, condPaint)

    // 3D Beveled Hero Temperature Numeral in center-left
    val footerReserve = (h * 0.16f).coerceIn(28f, 48f)
    val numeralTop = condBaseline + h * 0.03f
    val numeralBottom = h - pad - footerReserve
    val numeralHeight = (numeralBottom - numeralTop).coerceAtLeast(h * 0.34f)
    val numeralWidth = (w - pad * 2f) * 0.78f

    draw3DBeveledTemperature(
      canvas = canvas,
      tempValue = snapshot.currentTempDisplay,
      left = pad,
      top = numeralTop,
      boxWidth = numeralWidth,
      boxHeight = numeralHeight,
      skin = skin,
      colors = colors,
      lighting = lighting,
      antonTypeface = antonTypeface,
    )

    // Bottom tactile pill with High / Low & Feels Like
    val pillPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.surface.copy(alpha = if (colors.isDark) 0.72f else 0.80f).toArgb()
      }
    val pillTop = h - pad - footerReserve * 0.88f
    val pillRect = RectF(pad, pillTop, w - pad, h - pad * 0.75f)
    canvas.drawRoundRect(pillRect, pillRect.height() * 0.5f, pillRect.height() * 0.5f, pillPaint)

    val metaPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = jakartaTypeface
        textSize = (pillRect.height() * 0.48f).coerceIn(13f, 22f)
        color = colors.textPrimary.toArgb()
        isFakeBoldText = true
      }
    val metaText =
      "H:${snapshot.highTempDisplay}°  L:${snapshot.lowTempDisplay}°   •   FEELS ${snapshot.feelsLikeDisplay}°"
    val metaY = pillRect.centerY() - (metaPaint.descent() + metaPaint.ascent()) * 0.5f
    canvas.drawText(
      ellipsizeText(metaText, metaPaint, pillRect.width() - 28f),
      pillRect.left + 16f,
      metaY,
      metaPaint,
    )
  }

  private fun drawMediumLayout(
    canvas: Canvas,
    w: Float,
    h: Float,
    snapshot: WidgetSnapshot,
    skin: WeatherSkin,
    colors: SkyPopColors,
    lighting: AtmosphereLighting,
    antonTypeface: Typeface,
    groteskTypeface: Typeface,
    jakartaTypeface: Typeface,
    monoTypeface: Typeface,
  ) {
    val pad = (minOf(w, h) * 0.08f).coerceIn(18f, 30f)

    // Left column: City badge, 3D Hero Temp, H/L + Witty line
    val leftColWidth = w * 0.56f

    val badgePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = monoTypeface
        textSize = (h * 0.068f).coerceIn(13f, 20f)
        color = colors.accent.toArgb()
        letterSpacing = 0.08f
        isFakeBoldText = true
      }
    val badgeY = pad + badgePaint.textSize * 0.85f
    canvas.drawText("SKYPOP • ${snapshot.condition.label.uppercase()}", pad, badgeY, badgePaint)

    val cityPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = groteskTypeface
        textSize = (h * 0.135f).coerceIn(24f, 42f)
        color = colors.textPrimary.toArgb()
        isFakeBoldText = true
      }
    val cityY = badgeY + cityPaint.textSize * 1.08f
    canvas.drawText(
      ellipsizeText(snapshot.cityName, cityPaint, leftColWidth - pad * 0.5f),
      pad,
      cityY,
      cityPaint,
    )

    // 3D Beveled Hero Temperature
    val tempTop = cityY + h * 0.02f
    val tempHeight = (h * 0.44f).coerceIn(64f, 150f)
    draw3DBeveledTemperature(
      canvas = canvas,
      tempValue = snapshot.currentTempDisplay,
      left = pad,
      top = tempTop,
      boxWidth = leftColWidth * 0.88f,
      boxHeight = tempHeight,
      skin = skin,
      colors = colors,
      lighting = lighting,
      antonTypeface = antonTypeface,
    )

    // Right column: Sculptural Diorama + Bento metric pills
    val orbRadius = (minOf(w * 0.16f, h * 0.24f)).coerceIn(32f, 68f)
    val orbCx = w - pad - orbRadius * 1.15f
    val orbCy = pad + orbRadius * 1.08f
    drawSculpturalWeatherDiorama(
      canvas = canvas,
      cx = orbCx,
      cy = orbCy,
      radius = orbRadius,
      condition = snapshot.condition,
      isDay = snapshot.isDay,
      cloudCoverPct = snapshot.cloudCoverPct,
      colors = colors,
      lighting = lighting,
    )

    // Metric pills on right-bottom
    val pillAreaTop = orbCy + orbRadius * 0.95f
    val pillWidth = (w - leftColWidth - pad * 1.1f).coerceAtLeast(w * 0.34f)
    val pillLeft = w - pad - pillWidth
    val pillHeight = ((h - pad - pillAreaTop - 10f) * 0.46f).coerceIn(26f, 44f)

    drawMetricChip(
      canvas = canvas,
      rect = RectF(pillLeft, pillAreaTop, pillLeft + pillWidth, pillAreaTop + pillHeight),
      label = "FEELS ${snapshot.feelsLikeDisplay}°  •  H:${snapshot.highTempDisplay}° L:${snapshot.lowTempDisplay}°",
      colors = colors,
      typeface = jakartaTypeface,
    )

    val pill2Top = pillAreaTop + pillHeight + 8f
    drawMetricChip(
      canvas = canvas,
      rect = RectF(pillLeft, pill2Top, pillLeft + pillWidth, pill2Top + pillHeight),
      label = "WIND ${snapshot.windDisplay}  •  HUM ${snapshot.humidityPct}%",
      colors = colors,
      typeface = jakartaTypeface,
    )

    // Bottom witty copy strip on left
    val copyPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = jakartaTypeface
        textSize = (h * 0.068f).coerceIn(13f, 21f)
        color = colors.textSecondary.toArgb()
      }
    val copyY = h - pad * 0.85f
    canvas.drawText(
      ellipsizeText(snapshot.wittyHeadline, copyPaint, leftColWidth - pad * 0.4f),
      pad,
      copyY,
      copyPaint,
    )
  }

  private fun drawExpandedLayout(
    canvas: Canvas,
    w: Float,
    h: Float,
    snapshot: WidgetSnapshot,
    skin: WeatherSkin,
    colors: SkyPopColors,
    lighting: AtmosphereLighting,
    antonTypeface: Typeface,
    groteskTypeface: Typeface,
    jakartaTypeface: Typeface,
    monoTypeface: Typeface,
  ) {
    val pad = (minOf(w, h) * 0.065f).coerceIn(18f, 32f)

    // Top section (54% height): City + Witty Headline + 3D Hero Temp + Diorama Orb
    val topSectionBottom = h * 0.54f
    val leftWidth = w * 0.58f

    val tagPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = monoTypeface
        textSize = (h * 0.042f).coerceIn(13f, 20f)
        color = colors.accent.toArgb()
        letterSpacing = 0.08f
        isFakeBoldText = true
      }
    val tagY = pad + tagPaint.textSize * 0.9f
    canvas.drawText(
      "SKYPOP STUDIO  •  ${snapshot.condition.label.uppercase()}",
      pad,
      tagY,
      tagPaint,
    )

    val cityPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = groteskTypeface
        textSize = (h * 0.088f).coerceIn(26f, 46f)
        color = colors.textPrimary.toArgb()
        isFakeBoldText = true
      }
    val cityY = tagY + cityPaint.textSize * 1.06f
    canvas.drawText(
      ellipsizeText(snapshot.cityName, cityPaint, leftWidth - pad * 0.5f),
      pad,
      cityY,
      cityPaint,
    )

    // 3D Beveled Hero Temperature
    val heroTop = cityY + h * 0.012f
    val heroHeight = (topSectionBottom - heroTop - h * 0.02f).coerceIn(68f, 165f)
    draw3DBeveledTemperature(
      canvas = canvas,
      tempValue = snapshot.currentTempDisplay,
      left = pad,
      top = heroTop,
      boxWidth = leftWidth * 0.85f,
      boxHeight = heroHeight,
      skin = skin,
      colors = colors,
      lighting = lighting,
      antonTypeface = antonTypeface,
    )

    // Top-right Diorama + High/Low/Feels badge
    val orbRadius = (minOf(w, h) * 0.145f).coerceIn(36f, 74f)
    val orbCx = w - pad - orbRadius * 1.15f
    val orbCy = pad + orbRadius * 1.05f
    drawSculpturalWeatherDiorama(
      canvas = canvas,
      cx = orbCx,
      cy = orbCy,
      radius = orbRadius,
      condition = snapshot.condition,
      isDay = snapshot.isDay,
      cloudCoverPct = snapshot.cloudCoverPct,
      colors = colors,
      lighting = lighting,
    )

    val summaryChipW = (w - leftWidth - pad * 1.1f).coerceAtLeast(w * 0.34f)
    val summaryChipLeft = w - pad - summaryChipW
    val summaryChipTop = orbCy + orbRadius * 0.92f
    val summaryChipH = (h * 0.082f).coerceIn(26f, 42f)
    drawMetricChip(
      canvas = canvas,
      rect =
        RectF(
          summaryChipLeft,
          summaryChipTop,
          summaryChipLeft + summaryChipW,
          summaryChipTop + summaryChipH,
        ),
      label = "H:${snapshot.highTempDisplay}°  L:${snapshot.lowTempDisplay}°  •  FEELS ${snapshot.feelsLikeDisplay}°",
      colors = colors,
      typeface = jakartaTypeface,
    )

    // Middle Witty Briefing & Telemetry Strip
    val stripTop = topSectionBottom + h * 0.015f
    val stripHeight = (h * 0.11f).coerceIn(32f, 52f)
    val stripRect = RectF(pad, stripTop, w - pad, stripTop + stripHeight)
    drawMetricChip(
      canvas = canvas,
      rect = stripRect,
      label =
        "${snapshot.wittyHeadline}   •   WIND ${snapshot.windDisplay}   •   HUM ${snapshot.humidityPct}%   •   UV ${snapshot.uvDisplay}",
      colors = colors,
      typeface = jakartaTypeface,
    )

    // Bottom Bento Hourly Forecast Deck
    val hourlyTop = stripRect.bottom + h * 0.025f
    val hourlyBottom = h - pad
    val hourlyRect = RectF(pad, hourlyTop, w - pad, hourlyBottom)
    val deckPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.surface.copy(alpha = if (colors.isDark) 0.76f else 0.84f).toArgb()
      }
    val deckRadius = (hourlyRect.height() * 0.24f).coerceIn(18f, 32f)
    canvas.drawRoundRect(hourlyRect, deckRadius, deckRadius, deckPaint)

    val items = snapshot.hourlyItems.take(5)
    if (items.isNotEmpty()) {
      val slotWidth = hourlyRect.width() / items.size
      val labelPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          typeface = monoTypeface
          textSize = (hourlyRect.height() * 0.16f).coerceIn(11f, 18f)
          color = colors.textMuted.toArgb()
          textAlign = Paint.Align.CENTER
          isFakeBoldText = true
        }
      val tempPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          typeface = groteskTypeface
          textSize = (hourlyRect.height() * 0.22f).coerceIn(14f, 24f)
          color = colors.textPrimary.toArgb()
          textAlign = Paint.Align.CENTER
          isFakeBoldText = true
        }

      items.forEachIndexed { idx, item ->
        val cx = hourlyRect.left + slotWidth * (idx + 0.5f)
        val labelY = hourlyRect.top + hourlyRect.height() * 0.24f
        canvas.drawText(item.label, cx, labelY, labelPaint)

        val miniIconR = (hourlyRect.height() * 0.15f).coerceIn(9f, 18f)
        val miniIconCy = hourlyRect.centerY() + hourlyRect.height() * 0.01f
        drawMiniConditionGlyph(
          canvas = canvas,
          cx = cx,
          cy = miniIconCy,
          radius = miniIconR,
          condition = item.condition,
          isDay = item.isDay,
          colors = colors,
          lighting = lighting,
        )

        val tempY = hourlyRect.bottom - hourlyRect.height() * 0.12f
        canvas.drawText(item.tempDisplay, cx, tempY, tempPaint)
      }
    }
  }

  private fun drawMetricChip(
    canvas: Canvas,
    rect: RectF,
    label: String,
    colors: SkyPopColors,
    typeface: Typeface,
  ) {
    val bgPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colors.surface.copy(alpha = if (colors.isDark) 0.74f else 0.82f).toArgb()
      }
    val radius = rect.height() * 0.5f
    canvas.drawRoundRect(rect, radius, radius, bgPaint)

    val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
        color = colors.surfaceHighlight.copy(alpha = if (colors.isDark) 0.25f else 0.55f).toArgb()
      }
    canvas.drawRoundRect(rect, radius, radius, borderPaint)

    val textPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = (rect.height() * 0.44f).coerceIn(12f, 20f)
        color = colors.textPrimary.toArgb()
        isFakeBoldText = true
      }
    val textY = rect.centerY() - (textPaint.descent() + textPaint.ascent()) * 0.5f
    val fitted = ellipsizeText(label, textPaint, rect.width() - 28f)
    canvas.drawText(fitted, rect.left + 14f, textY, textPaint)
  }

  private fun draw3DBeveledTemperature(
    canvas: Canvas,
    tempValue: Int,
    left: Float,
    top: Float,
    boxWidth: Float,
    boxHeight: Float,
    skin: WeatherSkin,
    colors: SkyPopColors,
    lighting: AtmosphereLighting,
    antonTypeface: Typeface,
  ) {
    val numeralText = tempValue.toString()
    val profile =
      when (skin) {
        WeatherSkin.SUNLIT_CLAY -> BevelProfile.CHISELED_PRISM
        WeatherSkin.MATCHA_MIST -> BevelProfile.SOFT_CERAMIC_DOME
        WeatherSkin.MIDNIGHT_ARCADE -> BevelProfile.STEPPED_NEON
        WeatherSkin.COBALT_STUDIO -> BevelProfile.CHISELED_PRISM
      }

    val geom =
      BeveledNumeralRenderer.buildGeometry(
        text = numeralText,
        typeface = antonTypeface,
        maxBoxWidthPx = boxWidth * 0.76f,
        maxBoxHeightPx = boxHeight * 0.92f,
        profile = profile,
      )

    if (geom != null) {
      val workBitmap =
        Bitmap.createBitmap(geom.fieldWidth, geom.fieldHeight, Bitmap.Config.ARGB_8888)
      val pixelScratch = IntArray(geom.fieldWidth * geom.fieldHeight)
      BeveledNumeralRenderer.shadeIntoBitmap(
        geometry = geom,
        bitmap = workBitmap,
        pixelBuffer = pixelScratch,
        skin = skin,
        isDark = colors.isDark,
        topColor = lighting.heroNumeralTop,
        midColor = lighting.heroNumeralMid,
        bottomColor = lighting.heroNumeralBottom,
        rimHighlight = lighting.heroRimHighlight,
        deepShadow = lighting.heroCastShadow,
        accentColor = colors.accent,
        secondaryAccent = colors.secondaryAccent,
        keyLightX = lighting.keyLightX,
        keyLightY = lighting.keyLightY,
      )

      val drawLeft = left
      val drawTop = top + (boxHeight - geom.renderHeight) * 0.5f - geom.marginPx

      // Extruded 3D drop shadow stack
      val shadowPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.FILL
          color = lighting.heroCastShadow.copy(alpha = if (colors.isDark) 0.42f else 0.24f).toArgb()
        }
      canvas.save()
      canvas.translate(drawLeft + geom.marginPx + 6f, drawTop + geom.marginPx + 9f)
      canvas.drawPath(geom.renderPath, shadowPaint)
      canvas.restore()

      val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
      canvas.drawBitmap(workBitmap, drawLeft, drawTop, bmpPaint)

      // Sculptural degree torus ring next to the beveled numeral
      val degRadius = (geom.renderHeight * 0.14f).coerceIn(10f, 24f)
      val degCx = drawLeft + geom.marginPx + geom.renderWidth + degRadius * 1.45f
      val degCy = drawTop + geom.marginPx + degRadius * 1.35f
      val degStroke = (degRadius * 0.42f).coerceIn(4f, 10f)

      val degShadowPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = degStroke
          color = lighting.heroCastShadow.copy(alpha = 0.32f).toArgb()
        }
      canvas.drawCircle(degCx + 3f, degCy + 5f, degRadius, degShadowPaint)

      val degRingPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = degStroke
          shader =
            LinearGradient(
              degCx - degRadius,
              degCy - degRadius,
              degCx + degRadius,
              degCy + degRadius,
              intArrayOf(
                lighting.heroRimHighlight.toArgb(),
                colors.accent.toArgb(),
                lighting.heroNumeralBottom.toArgb(),
              ),
              floatArrayOf(0f, 0.5f, 1f),
              Shader.TileMode.CLAMP,
            )
        }
      canvas.drawCircle(degCx, degCy, degRadius, degRingPaint)
    } else {
      // Fallback crisp vector text if geometry couldn't be built
      val fallbackPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          typeface = antonTypeface
          textSize = boxHeight * 0.82f
          color = colors.textPrimary.toArgb()
        }
      canvas.drawText("$numeralText°", left, top + boxHeight * 0.82f, fallbackPaint)
    }
  }

  private fun drawSculpturalWeatherDiorama(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    radius: Float,
    condition: WeatherCondition,
    isDay: Boolean,
    cloudCoverPct: Int,
    colors: SkyPopColors,
    lighting: AtmosphereLighting,
  ) {
    // 1. Halo aura behind celestial orb
    val haloPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          RadialGradient(
            cx,
            cy,
            radius * 1.45f,
            intArrayOf(
              (if (isDay) lighting.sunCoreColor else colors.secondaryAccent)
                .copy(alpha = 0.38f)
                .toArgb(),
              AndroidColor.TRANSPARENT,
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawCircle(cx, cy, radius * 1.45f, haloPaint)

    // 2. Sun rays during daytime
    if (isDay && condition != WeatherCondition.OVERCAST && condition != WeatherCondition.HEAVY_RAIN) {
      val rayPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          style = Paint.Style.STROKE
          strokeWidth = (radius * 0.09f).coerceAtLeast(2.5f)
          strokeCap = Paint.Cap.ROUND
          color = lighting.sunMidColor.copy(alpha = 0.65f).toArgb()
        }
      for (i in 0 until 8) {
        val angle = i * (Math.PI / 4.0)
        val rIn = radius * 0.88f
        val rOut = radius * 1.15f
        canvas.drawLine(
          cx + cos(angle).toFloat() * rIn,
          cy + sin(angle).toFloat() * rIn,
          cx + cos(angle).toFloat() * rOut,
          cy + sin(angle).toFloat() * rOut,
          rayPaint,
        )
      }
    }

    // 3. Primary 3D Sun or Moon sphere
    val orbR = radius * 0.72f
    val orbPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          RadialGradient(
            cx - orbR * 0.28f,
            cy - orbR * 0.28f,
            orbR * 1.35f,
            if (isDay) {
              intArrayOf(
                Color.White.toArgb(),
                lighting.sunCoreColor.toArgb(),
                lighting.sunEdgeColor.toArgb(),
              )
            } else {
              intArrayOf(
                Color(0xFFF8FAFC).toArgb(),
                Color(0xFFCBD5E1).toArgb(),
                Color(0xFF64748B).toArgb(),
              )
            },
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP,
          )
      }
    canvas.drawCircle(cx, cy, orbR, orbPaint)

    // 4. Tactile puffy cloud layer if cloudy, rainy, snowy, or partly cloudy
    val showClouds = condition != WeatherCondition.CLEAR || cloudCoverPct >= 25
    if (showClouds) {
      val cloudCenterY = cy + orbR * 0.42f
      val cloudWidth = radius * 1.55f
      val cloudHeight = radius * 0.56f
      drawPuffyCloud(
        canvas = canvas,
        cx = cx + radius * 0.08f,
        cy = cloudCenterY,
        width = cloudWidth,
        height = cloudHeight,
        lighting = lighting,
        isStormy =
          condition == WeatherCondition.THUNDERSTORM || condition == WeatherCondition.HEAVY_RAIN,
      )
    }

    // 5. Rain / Snow / Lightning accents
    when (condition) {
      WeatherCondition.DRIZZLE,
      WeatherCondition.RAIN,
      WeatherCondition.HEAVY_RAIN -> {
        val dropPaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (radius * 0.075f).coerceAtLeast(2.2f)
            strokeCap = Paint.Cap.ROUND
            color = colors.rainBlue.toArgb()
          }
        for (i in -1..1) {
          val dx = cx + i * radius * 0.34f
          val dy = cy + radius * 0.72f
          canvas.drawLine(dx, dy, dx - radius * 0.10f, dy + radius * 0.28f, dropPaint)
        }
      }

      WeatherCondition.THUNDERSTORM -> {
        val boltPath =
          Path().apply {
            moveTo(cx + radius * 0.05f, cy + radius * 0.52f)
            lineTo(cx - radius * 0.14f, cy + radius * 0.85f)
            lineTo(cx + radius * 0.04f, cy + radius * 0.85f)
            lineTo(cx - radius * 0.08f, cy + radius * 1.18f)
            lineTo(cx + radius * 0.22f, cy + radius * 0.76f)
            lineTo(cx + radius * 0.03f, cy + radius * 0.76f)
            close()
          }
        val boltPaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color(0xFFFACC15).toArgb()
          }
        canvas.drawPath(boltPath, boltPaint)
      }

      WeatherCondition.SNOW -> {
        val snowPaint =
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.White.toArgb()
          }
        for (i in -1..1) {
          canvas.drawCircle(
            cx + i * radius * 0.34f,
            cy + radius * 0.84f,
            (radius * 0.08f).coerceAtLeast(2.5f),
            snowPaint,
          )
        }
      }

      else -> Unit
    }
  }

  private fun drawPuffyCloud(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    width: Float,
    height: Float,
    lighting: AtmosphereLighting,
    isStormy: Boolean,
  ) {
    val topColor =
      if (isStormy) lerp(lighting.cloudHighlightColor, Color(0xFF475569), 0.45f)
      else lighting.cloudHighlightColor
    val bottomColor =
      if (isStormy) lerp(lighting.cloudShadowColor, Color(0xFF1E293B), 0.55f)
      else lighting.cloudShadowColor

    val cloudPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader =
          LinearGradient(
            cx,
            cy - height * 0.8f,
            cx,
            cy + height * 0.6f,
            intArrayOf(topColor.toArgb(), lighting.cloudBodyColor.toArgb(), bottomColor.toArgb()),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
          )
      }

    val pillRect =
      RectF(
        cx - width * 0.48f,
        cy - height * 0.25f,
        cx + width * 0.48f,
        cy + height * 0.48f,
      )
    canvas.drawRoundRect(pillRect, height * 0.4f, height * 0.4f, cloudPaint)
    canvas.drawCircle(cx - width * 0.18f, cy - height * 0.12f, height * 0.46f, cloudPaint)
    canvas.drawCircle(cx + width * 0.12f, cy - height * 0.22f, height * 0.54f, cloudPaint)
    canvas.drawCircle(cx + width * 0.32f, cy - height * 0.04f, height * 0.36f, cloudPaint)
  }

  private fun drawMiniConditionGlyph(
    canvas: Canvas,
    cx: Float,
    cy: Float,
    radius: Float,
    condition: WeatherCondition,
    isDay: Boolean,
    colors: SkyPopColors,
    lighting: AtmosphereLighting,
  ) {
    val orbPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color =
          if (isDay) lighting.sunCoreColor.toArgb()
          else colors.secondaryAccent.toArgb()
      }
    canvas.drawCircle(cx, cy, radius * 0.72f, orbPaint)

    if (condition != WeatherCondition.CLEAR) {
      val cloudPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = lighting.cloudHighlightColor.toArgb()
        }
      val rect =
        RectF(
          cx - radius * 0.85f,
          cy,
          cx + radius * 0.85f,
          cy + radius * 0.68f,
        )
      canvas.drawRoundRect(rect, radius * 0.35f, radius * 0.35f, cloudPaint)
      canvas.drawCircle(cx - radius * 0.2f, cy, radius * 0.48f, cloudPaint)
      canvas.drawCircle(cx + radius * 0.25f, cy - radius * 0.08f, radius * 0.52f, cloudPaint)
    }
  }

  private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
    if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
    val ellipsis = "…"
    var end = text.length
    while (end > 1 && paint.measureText(text, 0, end) + paint.measureText(ellipsis) > maxWidth) {
      end--
    }
    return text.substring(0, end).trimEnd() + ellipsis
  }
}
