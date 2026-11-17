package com.example.data.model

import com.example.data.repository.MoonPhaseCalculator
import com.example.data.repository.MoonPhaseInfo
import com.example.ui.theme.WeatherSkin

data class SavedCity(
  val id: String,
  val name: String,
  val region: String,
  val country: String,
  val latitude: Double,
  val longitude: Double,
  val timezone: String = "auto",
  val isCurrentLocation: Boolean = false,
)

enum class WeatherCondition(val label: String) {
  CLEAR("Clear Sky"),
  PARTLY_CLOUDY("Mostly Cloudy"),
  OVERCAST("Overcast"),
  FOG("Misty Fog"),
  DRIZZLE("Light Drizzle"),
  RAIN("Rain Showers"),
  HEAVY_RAIN("Downpour"),
  SNOW("Snowfall"),
  THUNDERSTORM("Thunderstorm");

  companion object {
    fun fromWmoCode(code: Int): WeatherCondition =
      when (code) {
        0, 1 -> CLEAR
        2 -> PARTLY_CLOUDY
        3 -> OVERCAST
        45, 48 -> FOG
        51, 53, 55, 56, 57 -> DRIZZLE
        61, 63, 66, 80, 81 -> RAIN
        65, 67, 82 -> HEAVY_RAIN
        71, 73, 75, 77, 85, 86 -> SNOW
        95, 96, 99 -> THUNDERSTORM
        else -> PARTLY_CLOUDY
      }
  }
}

enum class TimeOfDayPhase {
  DAWN,
  MORNING,
  DAYLIGHT,
  GOLDEN_HOUR,
  DUSK,
  NIGHT,
}

enum class FeelsLikeFactor(val badgeLabel: String) {
  WIND_CHILL("WIND CHILL"),
  HUMIDITY("HUMID HEAT"),
  BALANCED("TRUE TO TEMP"),
}

data class FeelsLikeResult(
  val feelsLikeC: Double,
  val deltaC: Double,
  val factor: FeelsLikeFactor,
  val summary: String,
)

data class HourlyPoint(
  val isoTime: String,
  val hourLabel: String,
  val fullTimeLabel: String,
  val tempC: Double,
  val feelsLikeC: Double,
  val feelsLikeResult: FeelsLikeResult,
  val weatherCode: Int,
  val condition: WeatherCondition,
  val isDay: Boolean,
  val precipProb: Int,
  val windSpeedKmh: Double,
  val windDirectionDeg: Int,
  val uvIndex: Double,
  val humidity: Int,
  val pressureHpa: Double,
  val visibilityKm: Double,
  val cloudCoverPct: Int,
  val timeOfDayPhase: TimeOfDayPhase = TimeOfDayPhase.DAYLIGHT,
)

data class DailyForecast(
  val dateIso: String,
  val dayLabel: String,
  val shortDate: String,
  val weatherCode: Int,
  val condition: WeatherCondition,
  val tempMaxC: Double,
  val tempMinC: Double,
  val precipProbMax: Int,
  val precipSumMm: Double,
  val uvIndexMax: Double,
  val windSpeedMaxKmh: Double,
  val sunrise: String,
  val sunset: String,
)

data class AirQualitySummary(
  val usAqi: Int,
  val pm25: Double,
  val pm10: Double,
  val categoryLabel: String,
)

data class WittyBriefing(
  val moodTag: String,
  val headline: String,
  val subtext: String,
)

data class CityWeather(
  val city: SavedCity,
  val localTimeDisplay: String,
  val currentTempC: Double,
  val feelsLikeC: Double,
  val feelsLikeResult: FeelsLikeResult,
  val condition: WeatherCondition,
  val isDay: Boolean,
  val humidity: Int,
  val cloudCoverPct: Int,
  val windSpeedKmh: Double,
  val windGustsKmh: Double,
  val windDirectionDeg: Int,
  val pressureHpa: Double,
  val uvIndex: Double,
  val visibilityKm: Double,
  val dewPointC: Double,
  val precipProbNow: Int,
  val todayHighC: Double,
  val todayLowC: Double,
  val sunriseDisplay: String,
  val sunsetDisplay: String,
  val dayProgress: Float,
  val hourly: List<HourlyPoint>,
  val daily: List<DailyForecast>,
  val airQuality: AirQualitySummary?,
  val moonPhase: MoonPhaseInfo = MoonPhaseCalculator.calculateNow(),
  val timeOfDayPhase: TimeOfDayPhase = TimeOfDayPhase.DAYLIGHT,
  val utcOffsetSeconds: Int = 0,
  val fetchedAtMillis: Long,
)

enum class RadarLayer(val title: String) {
  PRECIPITATION("Precipitation"),
  CLOUD_COVER("Cloud Cover"),
  WIND("Wind Flow"),
}

data class RadarGridPoint(
  val row: Int,
  val col: Int,
  val latitude: Double,
  val longitude: Double,
  val hourlyPrecipMm: List<Double>,
  val hourlyCloudPct: List<Int>,
  val hourlyWindKmh: List<Double>,
  val hourlyWindDirDeg: List<Int>,
)

data class RadarGridData(
  val cityId: String,
  val cityName: String,
  val centerLat: Double,
  val centerLon: Double,
  val rows: Int,
  val cols: Int,
  val spanLatDeg: Double,
  val spanLonDeg: Double,
  val timeLabels: List<String>,
  val points: List<RadarGridPoint>,
)

sealed interface RadarLoadState {
  data object Loading : RadarLoadState

  data class Ready(val data: RadarGridData) : RadarLoadState

  data class Error(val message: String) : RadarLoadState
}

sealed interface CityLoadState {
  data object Loading : CityLoadState

  data class Success(val data: CityWeather) : CityLoadState

  data class Error(val message: String, val cached: CityWeather? = null) : CityLoadState
}

enum class ThemeAppearanceMode(val id: String, val label: String) {
  AUTO("auto", "Auto (Sun/Moon)"),
  DAY("day", "Day Mode"),
  NIGHT("night", "Night Mode");

  companion object {
    fun fromId(id: String?): ThemeAppearanceMode =
      entries.firstOrNull { it.id == id } ?: AUTO
  }
}

data class WeatherPreferences(
  val useFahrenheit: Boolean = false,
  val useMph: Boolean = false,
  val skin: WeatherSkin = WeatherSkin.SUNLIT_CLAY,
  val appearanceMode: ThemeAppearanceMode = ThemeAppearanceMode.AUTO,
  val hapticsEnabled: Boolean = true,
  val soundEffectsEnabled: Boolean = true,
)

object UnitFormatter {
  fun formatTemp(tempC: Double, useFahrenheit: Boolean): Int =
    if (useFahrenheit) kotlin.math.round(tempC * 9.0 / 5.0 + 32.0).toInt()
    else kotlin.math.round(tempC).toInt()

  fun tempUnitSymbol(useFahrenheit: Boolean): String = if (useFahrenheit) "°F" else "°C"

  fun formatWind(kmh: Double, useMph: Boolean): Int =
    if (useMph) kotlin.math.round(kmh * 0.621371).toInt()
    else kotlin.math.round(kmh).toInt()

  fun windUnitLabel(useMph: Boolean): String = if (useMph) "mph" else "km/h"

  fun cardinalDirection(degrees: Int): String {
    val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
    val index = (((degrees % 360) + 360) % 360 + 22) / 45 % 8
    return dirs[index]
  }
}
