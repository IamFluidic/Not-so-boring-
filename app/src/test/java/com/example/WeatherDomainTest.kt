package com.example

import com.example.data.model.FeelsLikeFactor
import com.example.data.model.ThemeAppearanceMode
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.UnitFormatter
import com.example.data.model.WeatherCondition
import com.example.data.repository.FeelsLikeCalculator
import com.example.data.repository.MoonPhaseCalculator
import com.example.data.repository.WeatherRepository
import com.example.data.repository.WittyCopyGenerator
import com.example.ui.theme.AtmosphereEngine
import com.example.ui.theme.WeatherSkin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherDomainTest {
  @Test
  fun formatTemp_convertsCelsiusToFahrenheit() {
    assertEquals(0, UnitFormatter.formatTemp(0.0, useFahrenheit = false))
    assertEquals(32, UnitFormatter.formatTemp(0.0, useFahrenheit = true))
    assertEquals(77, UnitFormatter.formatTemp(25.0, useFahrenheit = true))
  }

  @Test
  fun cardinalDirection_mapsDegreesAccurately() {
    assertEquals("N", UnitFormatter.cardinalDirection(0))
    assertEquals("N", UnitFormatter.cardinalDirection(359))
    assertEquals("E", UnitFormatter.cardinalDirection(90))
    assertEquals("SW", UnitFormatter.cardinalDirection(225))
  }

  @Test
  fun wmoCode_mapsConditions() {
    assertEquals(WeatherCondition.CLEAR, WeatherCondition.fromWmoCode(0))
    assertEquals(WeatherCondition.RAIN, WeatherCondition.fromWmoCode(61))
    assertEquals(WeatherCondition.SNOW, WeatherCondition.fromWmoCode(73))
    assertEquals(WeatherCondition.THUNDERSTORM, WeatherCondition.fromWmoCode(95))
  }

  @Test
  fun wittyCopy_producesNonEmptyBriefing() {
    val briefing =
      WittyCopyGenerator.generate(
        condition = WeatherCondition.CLEAR,
        tempC = 24.0,
        feelsLikeC = 24.0,
        windSpeedKmh = 10.0,
        precipProb = 0,
        uvIndex = 7.0,
        isDay = true,
      )
    assertEquals("SPF MANDATORY", briefing.moodTag)
    assertTrue(briefing.headline.isNotBlank())
    assertTrue(briefing.subtext.isNotBlank())
  }

  @Test
  fun feelsLike_windChillLowersColdTemp() {
    val result =
      FeelsLikeCalculator.calculate(
        airTempC = 4.0,
        humidityPercent = 55,
        windSpeedKmh = 32.0,
      )
    assertEquals(FeelsLikeFactor.WIND_CHILL, result.factor)
    assertTrue("Expected wind chill below 4°C, got ${result.feelsLikeC}", result.feelsLikeC < 1.0)
  }

  @Test
  fun feelsLike_highHumidityRaisesHotTemp() {
    val result =
      FeelsLikeCalculator.calculate(
        airTempC = 32.0,
        humidityPercent = 82,
        windSpeedKmh = 5.0,
      )
    assertEquals(FeelsLikeFactor.HUMIDITY, result.factor)
    assertTrue("Expected heat index above 35°C, got ${result.feelsLikeC}", result.feelsLikeC > 35.0)
  }

  @Test
  fun feelsLike_moderateWeatherStaysBalanced() {
    val result =
      FeelsLikeCalculator.calculate(
        airTempC = 20.0,
        humidityPercent = 45,
        windSpeedKmh = 8.0,
      )
    assertEquals(FeelsLikeFactor.BALANCED, result.factor)
    assertTrue(kotlin.math.abs(result.feelsLikeC - 20.0) < 2.5)
  }

  @Test
  fun moonPhase_epochNewMoonIsZeroIllumination() {
    val info = MoonPhaseCalculator.calculateFromIso("2000-01-06T18:14", utcOffsetSeconds = 0)
    assertEquals("New Moon", info.phaseName)
    assertEquals(0, info.illuminationPct)
    assertTrue("Expected phase near 0.0, got ${info.phase}", info.phase < 0.01)
  }

  @Test
  fun moonPhase_synodicQuartersMatchAstronomicalCycle() {
    val epochNewMoonMs = 947182440000L
    val msPerDay = 86_400_000.0

    val firstQuarter = MoonPhaseCalculator.calculate(epochNewMoonMs + (7.3826 * msPerDay).toLong())
    assertEquals("First Quarter", firstQuarter.phaseName)
    assertTrue(firstQuarter.isWaxing)
    assertTrue("Expected ~50% illumination, got ${firstQuarter.illuminationPct}%", firstQuarter.illuminationPct in 48..52)

    val fullMoon = MoonPhaseCalculator.calculate(epochNewMoonMs + (14.7653 * msPerDay).toLong())
    assertEquals("Full Moon", fullMoon.phaseName)
    assertEquals(100, fullMoon.illuminationPct)

    val lastQuarter = MoonPhaseCalculator.calculate(epochNewMoonMs + (22.1479 * msPerDay).toLong())
    assertEquals("Last Quarter", lastQuarter.phaseName)
    assertFalse(lastQuarter.isWaxing)
    assertTrue("Expected ~50% illumination, got ${lastQuarter.illuminationPct}%", lastQuarter.illuminationPct in 48..52)
  }

  @Test
  fun timeOfDayPhase_tracksSunriseAndSunsetWindows() {
    val sunrise = 6 * 60 + 30 // 06:30
    val sunset = 18 * 60 + 0  // 18:00

    assertEquals(TimeOfDayPhase.DAWN, WeatherRepository.resolveTimeOfDayPhase(6 * 60 + 25, sunrise, sunset, isDay = false))
    assertEquals(TimeOfDayPhase.MORNING, WeatherRepository.resolveTimeOfDayPhase(8 * 60 + 30, sunrise, sunset, isDay = true))
    assertEquals(TimeOfDayPhase.DAYLIGHT, WeatherRepository.resolveTimeOfDayPhase(13 * 60, sunrise, sunset, isDay = true))
    assertEquals(TimeOfDayPhase.GOLDEN_HOUR, WeatherRepository.resolveTimeOfDayPhase(17 * 60 + 30, sunrise, sunset, isDay = true))
    assertEquals(TimeOfDayPhase.DUSK, WeatherRepository.resolveTimeOfDayPhase(18 * 60 + 35, sunrise, sunset, isDay = false))
    assertEquals(TimeOfDayPhase.NIGHT, WeatherRepository.resolveTimeOfDayPhase(22 * 60, sunrise, sunset, isDay = false))
  }

  @Test
  fun atmosphereEngine_shiftsBackdropAndLightDirectionByTimeAndCondition() {
    val dawnClear =
      AtmosphereEngine.resolve(
        skin = WeatherSkin.SUNLIT_CLAY,
        timeOfDay = TimeOfDayPhase.DAWN,
        condition = WeatherCondition.CLEAR,
      )
    val goldenClear =
      AtmosphereEngine.resolve(
        skin = WeatherSkin.SUNLIT_CLAY,
        timeOfDay = TimeOfDayPhase.GOLDEN_HOUR,
        condition = WeatherCondition.CLEAR,
      )
    val dayFog =
      AtmosphereEngine.resolve(
        skin = WeatherSkin.SUNLIT_CLAY,
        timeOfDay = TimeOfDayPhase.DAYLIGHT,
        condition = WeatherCondition.FOG,
      )
    val dayStorm =
      AtmosphereEngine.resolve(
        skin = WeatherSkin.SUNLIT_CLAY,
        timeOfDay = TimeOfDayPhase.DAYLIGHT,
        condition = WeatherCondition.THUNDERSTORM,
      )
    val nightClearWaxing =
      AtmosphereEngine.resolve(
        skin = WeatherSkin.SUNLIT_CLAY,
        timeOfDay = TimeOfDayPhase.NIGHT,
        condition = WeatherCondition.CLEAR,
        isWaxingMoon = true,
      )

    assertTrue("Dawn key light should come from east (negative X)", dawnClear.lighting.keyLightX < -0.5f)
    assertTrue("Golden hour key light should come from west (positive X)", goldenClear.lighting.keyLightX > 0.5f)
    assertNotEquals(dawnClear.lighting.backdropTop, goldenClear.lighting.backdropTop)
    assertFalse(dawnClear.colors.isDark)
    assertTrue("Thunderstorm should switch into dark storm polarity", dayStorm.colors.isDark)
    assertTrue("Night clear should use dark atmosphere", nightClearWaxing.colors.isDark)
    assertTrue("Night clear stars should be visible", nightClearWaxing.lighting.starVisibility > 0.9f)
    assertTrue("Fog should raise ambient diffusion and haze", dayFog.lighting.hazeDensity > 0.6f && dayFog.lighting.ambientIntensity > 0.75f)
  }

  @Test
  fun everyColorSkin_supportsBothDayModeAndNightMode() {
    for (skin in WeatherSkin.entries) {
      val dayResolved =
        AtmosphereEngine.resolve(
          skin = skin,
          timeOfDay = TimeOfDayPhase.DAYLIGHT,
          condition = WeatherCondition.CLEAR,
          appearanceMode = ThemeAppearanceMode.DAY,
        )
      val nightResolved =
        AtmosphereEngine.resolve(
          skin = skin,
          timeOfDay = TimeOfDayPhase.NIGHT,
          condition = WeatherCondition.CLEAR,
          appearanceMode = ThemeAppearanceMode.NIGHT,
        )

      assertFalse("Expected $skin in DAY mode to have isDark = false", dayResolved.colors.isDark)
      assertTrue("Expected $skin in NIGHT mode to have isDark = true", nightResolved.colors.isDark)
      assertNotEquals(
        "Expected $skin day and night backgrounds to differ",
        dayResolved.colors.background,
        nightResolved.colors.background,
      )
    }
  }

  @Test
  fun cityOrderHelper_reordersCitiesToTopBottomOrAnyOrder() {
    val cities =
      listOf(
        com.example.data.model.SavedCity(
          id = "ny",
          name = "New York",
          region = "NY",
          country = "US",
          latitude = 40.7,
          longitude = -74.0,
        ),
        com.example.data.model.SavedCity(
          id = "tk",
          name = "Tokyo",
          region = "Kanto",
          country = "JP",
          latitude = 35.6,
          longitude = 139.6,
        ),
        com.example.data.model.SavedCity(
          id = "ld",
          name = "London",
          region = "England",
          country = "UK",
          latitude = 51.5,
          longitude = -0.1,
        ),
      )

    // Move bottom city ("ld") to the very top (index 0)
    val movedToTop = com.example.ui.screens.CityOrderHelper.move(cities, fromIndex = 2, toIndex = 0)
    assertEquals(listOf("ld", "ny", "tk"), movedToTop.map { it.id })

    // Move top city ("ld") to the bottom (index 2)
    val movedToBottom = com.example.ui.screens.CityOrderHelper.move(movedToTop, fromIndex = 0, toIndex = 2)
    assertEquals(listOf("ny", "tk", "ld"), movedToBottom.map { it.id })
  }

  @Test
  fun widgetRenderer_resolvesSizeStylesAndBuildsFallbackSnapshot() {
    assertEquals(
      com.example.widget.WidgetSizeStyle.COMPACT,
      com.example.widget.SkyPopWidgetRenderer.resolveSizeStyle(widthDp = 150, heightDp = 150),
    )
    assertEquals(
      com.example.widget.WidgetSizeStyle.MEDIUM,
      com.example.widget.SkyPopWidgetRenderer.resolveSizeStyle(widthDp = 260, heightDp = 140),
    )
    assertEquals(
      com.example.widget.WidgetSizeStyle.EXPANDED,
      com.example.widget.SkyPopWidgetRenderer.resolveSizeStyle(widthDp = 280, heightDp = 220),
    )

    val city =
      com.example.data.model.SavedCity(
        id = "sf",
        name = "San Francisco",
        region = "CA",
        country = "US",
        latitude = 37.77,
        longitude = -122.41,
      )
    val prefsF = com.example.data.model.WeatherPreferences(useFahrenheit = true, useMph = true)
    val snapshot = com.example.widget.WidgetSnapshot.fallback(city, prefsF)
    assertEquals("San Francisco", snapshot.cityName)
    assertEquals(70, snapshot.currentTempDisplay)
    assertEquals(5, snapshot.hourlyItems.size)
  }
}
