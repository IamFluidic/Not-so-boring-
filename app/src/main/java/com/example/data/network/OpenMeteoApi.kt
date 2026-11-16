package com.example.data.network

import com.example.data.model.AirQualityResponse
import com.example.data.model.GeocodingResponse
import com.example.data.model.OpenMeteoForecastResponse
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.ResponseBody
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.io.File
import java.util.concurrent.TimeUnit

interface OpenMeteoForecastService {
  @GET("v1/forecast")
  suspend fun getForecast(
    @Query("latitude") latitude: Double,
    @Query("longitude") longitude: Double,
    @Query("current")
    current: String =
      "temperature_2m,relative_humidity_2m,apparent_temperature,cloud_cover,is_day,weather_code,surface_pressure,wind_speed_10m,wind_direction_10m,wind_gusts_10m",
    @Query("hourly")
    hourly: String =
      "temperature_2m,apparent_temperature,relative_humidity_2m,dew_point_2m,precipitation_probability,cloud_cover,weather_code,surface_pressure,visibility,wind_speed_10m,wind_direction_10m,uv_index,is_day",
    @Query("daily")
    daily: String =
      "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_sum,precipitation_probability_max,wind_speed_10m_max",
    @Query("timezone") timezone: String = "auto",
    @Query("forecast_days") forecastDays: Int = 8,
  ): OpenMeteoForecastResponse

  @GET("v1/forecast")
  suspend fun getRadarGridRaw(
    @Query("latitude") latitudes: String,
    @Query("longitude") longitudes: String,
    @Query("hourly")
    hourly: String = "precipitation,cloud_cover,wind_speed_10m,wind_direction_10m",
    @Query("timezone") timezone: String = "auto",
    @Query("forecast_days") forecastDays: Int = 2,
  ): ResponseBody
}

interface OpenMeteoAirQualityService {
  @GET("v1/air-quality")
  suspend fun getAirQuality(
    @Query("latitude") latitude: Double,
    @Query("longitude") longitude: Double,
    @Query("current") current: String = "us_aqi,pm10,pm2_5",
  ): AirQualityResponse
}

interface OpenMeteoGeocodingService {
  @GET("v1/search")
  suspend fun searchCities(
    @Query("name") query: String,
    @Query("count") count: Int = 10,
    @Query("language") language: String = "en",
    @Query("format") format: String = "json",
  ): GeocodingResponse
}

object OpenMeteoNetwork {
  @Volatile private var httpCacheDir: File? = null

  fun init(cacheRootDir: File) {
    if (httpCacheDir == null) {
      httpCacheDir = File(cacheRootDir, "open_meteo_http_cache")
    }
  }

  val moshi: Moshi by lazy {
    Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
  }

  private val okHttpClient: OkHttpClient by lazy {
    val builder =
      OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(4, 2, TimeUnit.MINUTES))
    httpCacheDir?.let { dir ->
      builder.cache(Cache(dir, 8L * 1024L * 1024L))
    }
    builder.build()
  }

  val forecastService: OpenMeteoForecastService by lazy {
    Retrofit.Builder()
      .baseUrl("https://api.open-meteo.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(OpenMeteoForecastService::class.java)
  }

  val airQualityService: OpenMeteoAirQualityService by lazy {
    Retrofit.Builder()
      .baseUrl("https://air-quality-api.open-meteo.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(OpenMeteoAirQualityService::class.java)
  }

  val geocodingService: OpenMeteoGeocodingService by lazy {
    Retrofit.Builder()
      .baseUrl("https://geocoding-api.open-meteo.com/")
      .client(okHttpClient)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(OpenMeteoGeocodingService::class.java)
  }
}
