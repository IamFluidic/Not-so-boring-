package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class OpenMeteoForecastResponse(
  val latitude: Double,
  val longitude: Double,
  val timezone: String? = null,
  @Json(name = "utc_offset_seconds") val utcOffsetSeconds: Int = 0,
  val current: CurrentDto? = null,
  val hourly: HourlyDto? = null,
  val daily: DailyDto? = null,
)

@JsonClass(generateAdapter = true)
data class CurrentDto(
  val time: String,
  @Json(name = "temperature_2m") val temperature2m: Double,
  @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int,
  @Json(name = "apparent_temperature") val apparentTemperature: Double,
  @Json(name = "cloud_cover") val cloudCover: Int = 0,
  @Json(name = "is_day") val isDay: Int,
  @Json(name = "weather_code") val weatherCode: Int,
  @Json(name = "surface_pressure") val surfacePressure: Double,
  @Json(name = "wind_speed_10m") val windSpeed10m: Double,
  @Json(name = "wind_direction_10m") val windDirection10m: Int,
  @Json(name = "wind_gusts_10m") val windGusts10m: Double = 0.0,
)

@JsonClass(generateAdapter = true)
data class HourlyDto(
  val time: List<String> = emptyList(),
  @Json(name = "temperature_2m") val temperature2m: List<Double?> = emptyList(),
  @Json(name = "apparent_temperature") val apparentTemperature: List<Double?> = emptyList(),
  @Json(name = "relative_humidity_2m") val relativeHumidity2m: List<Int?> = emptyList(),
  @Json(name = "dew_point_2m") val dewPoint2m: List<Double?> = emptyList(),
  @Json(name = "precipitation_probability") val precipitationProbability: List<Int?> = emptyList(),
  @Json(name = "cloud_cover") val cloudCover: List<Int?> = emptyList(),
  @Json(name = "weather_code") val weatherCode: List<Int?> = emptyList(),
  @Json(name = "surface_pressure") val surfacePressure: List<Double?> = emptyList(),
  val visibility: List<Double?> = emptyList(),
  @Json(name = "wind_speed_10m") val windSpeed10m: List<Double?> = emptyList(),
  @Json(name = "wind_direction_10m") val windDirection10m: List<Int?> = emptyList(),
  @Json(name = "uv_index") val uvIndex: List<Double?> = emptyList(),
  @Json(name = "is_day") val isDay: List<Int?> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class DailyDto(
  val time: List<String> = emptyList(),
  @Json(name = "weather_code") val weatherCode: List<Int?> = emptyList(),
  @Json(name = "temperature_2m_max") val temperature2mMax: List<Double?> = emptyList(),
  @Json(name = "temperature_2m_min") val temperature2mMin: List<Double?> = emptyList(),
  val sunrise: List<String?> = emptyList(),
  val sunset: List<String?> = emptyList(),
  @Json(name = "uv_index_max") val uvIndexMax: List<Double?> = emptyList(),
  @Json(name = "precipitation_sum") val precipitationSum: List<Double?> = emptyList(),
  @Json(name = "precipitation_probability_max")
  val precipitationProbabilityMax: List<Int?> = emptyList(),
  @Json(name = "wind_speed_10m_max") val windSpeed10mMax: List<Double?> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class RadarGridPointDto(
  val latitude: Double,
  val longitude: Double,
  val hourly: RadarHourlyDto? = null,
)

@JsonClass(generateAdapter = true)
data class RadarHourlyDto(
  val time: List<String> = emptyList(),
  val precipitation: List<Double?> = emptyList(),
  @Json(name = "cloud_cover") val cloudCover: List<Int?> = emptyList(),
  @Json(name = "wind_speed_10m") val windSpeed10m: List<Double?> = emptyList(),
  @Json(name = "wind_direction_10m") val windDirection10m: List<Int?> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class AirQualityResponse(
  val current: AirQualityCurrentDto? = null,
)

@JsonClass(generateAdapter = true)
data class AirQualityCurrentDto(
  @Json(name = "us_aqi") val usAqi: Int? = null,
  val pm10: Double? = null,
  @Json(name = "pm2_5") val pm25: Double? = null,
)

@JsonClass(generateAdapter = true)
data class GeocodingResponse(
  val results: List<GeocodingResultDto>? = null,
)

@JsonClass(generateAdapter = true)
data class GeocodingResultDto(
  val id: Long,
  val name: String,
  val latitude: Double,
  val longitude: Double,
  val country: String? = null,
  val admin1: String? = null,
  val timezone: String? = null,
)
