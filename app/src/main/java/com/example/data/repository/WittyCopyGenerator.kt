package com.example.data.repository

import com.example.data.model.WeatherCondition
import com.example.data.model.WittyBriefing
import kotlin.math.abs

object WittyCopyGenerator {

  fun generate(
    condition: WeatherCondition,
    tempC: Double,
    feelsLikeC: Double,
    windSpeedKmh: Double,
    precipProb: Int,
    uvIndex: Double,
    isDay: Boolean,
  ): WittyBriefing {
    val feelsDelta = feelsLikeC - tempC

    val moodTag =
      when {
        condition == WeatherCondition.THUNDERSTORM -> "ELECTRIC DRAMA"
        condition == WeatherCondition.HEAVY_RAIN || condition == WeatherCondition.RAIN ->
          "UMBRELLA ERA"
        condition == WeatherCondition.DRIZZLE -> "COZY MIST"
        condition == WeatherCondition.SNOW -> "SNOW GLOBE"
        condition == WeatherCondition.FOG -> "MYSTERY MODE"
        windSpeedKmh >= 34.0 -> "BREEZE WARNING"
        !isDay && condition == WeatherCondition.CLEAR -> "STARGAZER NIGHT"
        tempC >= 30.0 -> "TOASTY VIBES"
        tempC <= 4.0 -> "PUFFER JACKET"
        condition == WeatherCondition.CLEAR && uvIndex >= 6.0 -> "SPF MANDATORY"
        condition == WeatherCondition.CLEAR -> "MAIN CHARACTER"
        else -> "CHILL OUTLOOK"
      }

    val headline =
      when (condition) {
        WeatherCondition.THUNDERSTORM ->
          "The sky is doing its best rock concert impression."
        WeatherCondition.HEAVY_RAIN ->
          "Full rain mode. Stay dry and cancel anything optional."
        WeatherCondition.RAIN ->
          "Pack an umbrella unless you enjoy dramatic movie hair."
        WeatherCondition.DRIZZLE ->
          "Light mist out there—just enough to flex a trench coat."
        WeatherCondition.SNOW ->
          "Fresh confetti from the sky. Boots strongly advised."
        WeatherCondition.FOG ->
          "Zero horizon, maximum cinematic suspense."
        WeatherCondition.OVERCAST ->
          "Softbox lighting all day. No squint required."
        WeatherCondition.PARTLY_CLOUDY ->
          when {
            tempC >= 26.0 -> "Warm breeze with clouds playing peekaboo."
            tempC <= 8.0 -> "Crisp clouds, jacket weather, solid coffee excuse."
            else -> "Balanced skies—not too bright, not too gloomy."
          }
        WeatherCondition.CLEAR ->
          if (!isDay) {
            when {
              tempC <= 7.0 -> "Clear starry sky with a brisk bite in the air."
              else -> "Crystal clear night. Great visibility, zero drama."
            }
          } else {
            when {
              tempC >= 31.0 -> "Blazing sunshine. Shade is your new best friend."
              tempC >= 21.0 -> "Sunscreen weather. Your future self says thanks."
              tempC >= 12.0 -> "Golden, crisp, and suspiciously photogenic outside."
              else -> "Bright blue sky pretending it isn't chilly out there."
            }
          }
      }

    val subtextParts = mutableListOf<String>()
    if (abs(feelsDelta) >= 2.5) {
      subtextParts +=
        if (feelsDelta < 0) "Wind chill makes it feel sharper than the thermometer admits."
        else "Humidity is adding a little extra warmth on top."
    }
    if (windSpeedKmh >= 28.0) {
      subtextParts += "Hold onto your hat—gusts are lively."
    } else if (precipProb >= 55 && condition != WeatherCondition.RAIN && condition != WeatherCondition.HEAVY_RAIN) {
      subtextParts += "$precipProb% rain odds nearby, so keep a shell handy."
    } else if (isDay && uvIndex >= 6.0) {
      subtextParts += "UV index hits ${uvIndex.toInt()}—sunglasses earn their keep."
    }

    if (subtextParts.isEmpty()) {
      subtextParts +=
        when {
          !isDay -> "Scrub the timeline below to preview tomorrow's shift."
          tempC in 16.0..24.0 -> "Peak walk-to-get-a-treat conditions."
          else -> "Drag the hourly dial below to time your plans."
        }
    }

    return WittyBriefing(
      moodTag = moodTag,
      headline = headline,
      subtext = subtextParts.joinToString(" "),
    )
  }
}
