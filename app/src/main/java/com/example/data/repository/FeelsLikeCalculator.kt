package com.example.data.repository

import com.example.data.model.FeelsLikeFactor
import com.example.data.model.FeelsLikeResult
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Personalized meteorological "Feels Like" temperature calculator combining:
 * - Environment Canada / NOAA Wind Chill (T <= 10°C, wind > 4.8 km/h)
 * - NOAA Rothfusz Heat Index (T >= 26.7°C, RH >= 40%)
 * - Steadman Apparent Temperature with vapor pressure & wind attenuation in temperate zones
 */
object FeelsLikeCalculator {

  fun calculate(
    airTempC: Double,
    humidityPercent: Int,
    windSpeedKmh: Double,
  ): FeelsLikeResult {
    val rh = humidityPercent.coerceIn(0, 100).toDouble()
    val wind = windSpeedKmh.coerceAtLeast(0.0)

    val rawFeelsC =
      when {
        airTempC <= 10.0 && wind > 4.8 -> {
          val vPow = wind.pow(0.16)
          13.12 + 0.6215 * airTempC - 11.37 * vPow + 0.3965 * airTempC * vPow
        }
        airTempC >= 26.7 && rh >= 40.0 -> {
          val tempF = airTempC * 9.0 / 5.0 + 32.0
          val hiF = computeHeatIndexFahrenheit(tempF, rh)
          (hiF - 32.0) * 5.0 / 9.0
        }
        else -> {
          // Steadman Apparent Temperature (Australia BOM / WMO standard):
          // e = (RH / 100) * 6.105 * exp(17.27 * T / (237.7 + T))
          // AT = T + 0.33 * e - 0.70 * ws(m/s) - 4.00
          // Normalize offset at moderate baseline (RH=50%, wind=8 km/h) so moderate indoor-like air
          // stays realistic and responds naturally to high humidity vs brisk wind.
          val vaporPressureHpa = (rh / 100.0) * 6.105 * exp((17.27 * airTempC) / (237.7 + airTempC))
          val windMs = wind / 3.6
          val steadman = airTempC + 0.33 * vaporPressureHpa - 0.70 * windMs - 2.25
          // Keep moderate band smoothly bounded around airTempC
          steadman.coerceIn(airTempC - 6.0, airTempC + 6.0)
        }
      }

    val deltaC = rawFeelsC - airTempC
    val roundedDelta = deltaC.roundToInt()

    val factor =
      when {
        roundedDelta <= -2 -> FeelsLikeFactor.WIND_CHILL
        roundedDelta >= 2 -> FeelsLikeFactor.HUMIDITY
        else -> FeelsLikeFactor.BALANCED
      }

    val summary =
      when (factor) {
        FeelsLikeFactor.WIND_CHILL ->
          "Breeze makes it feel ${abs(roundedDelta)}° cooler than air temp"
        FeelsLikeFactor.HUMIDITY ->
          "Humidity adds +${abs(roundedDelta)}° of extra warmth"
        FeelsLikeFactor.BALANCED ->
          "Light wind & humidity keep air feeling true to temp"
      }

    return FeelsLikeResult(
      feelsLikeC = rawFeelsC,
      deltaC = deltaC,
      factor = factor,
      summary = summary,
    )
  }

  private fun computeHeatIndexFahrenheit(t: Double, r: Double): Double {
    // Steadman simple check first
    val simple = 0.5 * (t + 61.0 + ((t - 68.0) * 1.2) + (r * 0.094))
    if ((simple + t) / 2.0 < 80.0) return simple

    var hi =
      -42.379 +
        2.04901523 * t +
        10.14333127 * r -
        0.22475541 * t * r -
        0.00683783 * t * t -
        0.05481717 * r * r +
        0.00122874 * t * t * r +
        0.00085282 * t * r * r -
        0.00000199 * t * t * r * r

    if (r < 13.0 && t in 80.0..112.0) {
      val adj = ((13.0 - r) / 4.0) * kotlin.math.sqrt((17.0 - abs(t - 95.0)) / 17.0)
      hi -= adj
    } else if (r > 85.0 && t in 80.0..87.0) {
      val adj = ((r - 85.0) / 10.0) * ((87.0 - t) / 5.0)
      hi += adj
    }
    return hi
  }
}
