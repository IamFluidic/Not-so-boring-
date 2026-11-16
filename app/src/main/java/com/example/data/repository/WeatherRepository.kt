package com.example.data.repository

import android.content.Context
import android.location.Geocoder
import com.example.data.model.AirQualitySummary
import com.example.data.model.CityWeather
import com.example.data.model.DailyForecast
import com.example.data.model.HourlyPoint
import com.example.data.model.RadarGridData
import com.example.data.model.RadarGridPoint
import com.example.data.model.RadarGridPointDto
import com.example.data.model.SavedCity
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition
import com.example.data.network.OpenMeteoAirQualityService
import com.example.data.network.OpenMeteoForecastService
import com.example.data.network.OpenMeteoGeocodingService
import com.example.data.network.OpenMeteoNetwork
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

class WeatherRepository(
  private val forecastService: OpenMeteoForecastService = OpenMeteoNetwork.forecastService,
  private val airQualityService: OpenMeteoAirQualityService = OpenMeteoNetwork.airQualityService,
  private val geocodingService: OpenMeteoGeocodingService = OpenMeteoNetwork.geocodingService,
) {

  private val radarListType =
    Types.newParameterizedType(List::class.java, RadarGridPointDto::class.java)
  private val radarListAdapter = OpenMeteoNetwork.moshi.adapter<List<RadarGridPointDto>>(radarListType)
  private val radarSingleAdapter = OpenMeteoNetwork.moshi.adapter(RadarGridPointDto::class.java)

  suspend fun fetchCityWeather(city: SavedCity): CityWeather = coroutineScope {
    val forecastDeferred = async {
      forecastService.getForecast(latitude = city.latitude, longitude = city.longitude)
    }
    val airQualityDeferred = async {
      runCatching {
        airQualityService.getAirQuality(latitude = city.latitude, longitude = city.longitude)
      }.getOrNull()
    }

    val forecast = forecastDeferred.await()
    val aqiResponse = airQualityDeferred.await()

    val current = forecast.current ?: error("Missing current weather block")
    val hourlyDto = forecast.hourly
    val dailyDto = forecast.daily

    val currentHourPrefix = current.time.take(13) // YYYY-MM-DDTHH
    val allHourlyTimes = hourlyDto?.time.orEmpty()
    val startIdx =
      allHourlyTimes.indexOfFirst { it.startsWith(currentHourPrefix) }.let { if (it < 0) 0 else it }

    val sunriseIso = dailyDto?.sunrise?.firstOrNull()
    val sunsetIso = dailyDto?.sunset?.firstOrNull()
    val riseMins = extractMinutesOfDay(sunriseIso) ?: 390
    val setMins = extractMinutesOfDay(sunsetIso) ?: 1110

    val hourlyPoints = mutableListOf<HourlyPoint>()
    val endIdx = minOf(startIdx + 24, allHourlyTimes.size)
    for (i in startIdx until endIdx) {
      val iso = allHourlyTimes[i]
      val code = hourlyDto?.weatherCode?.getOrNull(i) ?: current.weatherCode
      val isDayFlag = (hourlyDto?.isDay?.getOrNull(i) ?: current.isDay) == 1
      val hTemp = hourlyDto?.temperature2m?.getOrNull(i) ?: current.temperature2m
      val hHum = hourlyDto?.relativeHumidity2m?.getOrNull(i) ?: current.relativeHumidity2m
      val hWind = hourlyDto?.windSpeed10m?.getOrNull(i) ?: current.windSpeed10m
      val feelsResult =
        FeelsLikeCalculator.calculate(
          airTempC = hTemp,
          humidityPercent = hHum,
          windSpeedKmh = hWind,
        )
      val hourMins = extractMinutesOfDay(iso)
      val hourPhase =
        if (hourMins != null) resolveTimeOfDayPhase(hourMins, riseMins, setMins, isDayFlag)
        else if (isDayFlag) TimeOfDayPhase.DAYLIGHT else TimeOfDayPhase.NIGHT

      hourlyPoints +=
        HourlyPoint(
          isoTime = iso,
          hourLabel = if (i == startIdx) "Now" else formatHourOnly(iso),
          fullTimeLabel = formatHourAmPm(iso),
          tempC = hTemp,
          feelsLikeC = feelsResult.feelsLikeC,
          feelsLikeResult = feelsResult,
          weatherCode = code,
          condition = WeatherCondition.fromWmoCode(code),
          isDay = isDayFlag,
          precipProb = hourlyDto?.precipitationProbability?.getOrNull(i) ?: 0,
          windSpeedKmh = hWind,
          windDirectionDeg =
            hourlyDto?.windDirection10m?.getOrNull(i) ?: current.windDirection10m,
          uvIndex = hourlyDto?.uvIndex?.getOrNull(i) ?: 0.0,
          humidity = hHum,
          pressureHpa = hourlyDto?.surfacePressure?.getOrNull(i) ?: current.surfacePressure,
          visibilityKm = (hourlyDto?.visibility?.getOrNull(i) ?: 16000.0) / 1000.0,
          cloudCoverPct = hourlyDto?.cloudCover?.getOrNull(i) ?: current.cloudCover,
          timeOfDayPhase = hourPhase,
        )
    }

    val dailyList = mutableListOf<DailyForecast>()
    val dailyTimes = dailyDto?.time.orEmpty()
    for (i in dailyTimes.indices) {
      val dateStr = dailyTimes[i]
      val code = dailyDto?.weatherCode?.getOrNull(i) ?: current.weatherCode
      dailyList +=
        DailyForecast(
          dateIso = dateStr,
          dayLabel = if (i == 0) "Today" else formatDayName(dateStr),
          shortDate = formatShortDate(dateStr),
          weatherCode = code,
          condition = WeatherCondition.fromWmoCode(code),
          tempMaxC = dailyDto?.temperature2mMax?.getOrNull(i) ?: current.temperature2m,
          tempMinC = dailyDto?.temperature2mMin?.getOrNull(i) ?: current.temperature2m,
          precipProbMax = dailyDto?.precipitationProbabilityMax?.getOrNull(i) ?: 0,
          precipSumMm = dailyDto?.precipitationSum?.getOrNull(i) ?: 0.0,
          uvIndexMax = dailyDto?.uvIndexMax?.getOrNull(i) ?: 0.0,
          windSpeedMaxKmh = dailyDto?.windSpeed10mMax?.getOrNull(i) ?: current.windSpeed10m,
          sunrise = formatTimeClock(dailyDto?.sunrise?.getOrNull(i)),
          sunset = formatTimeClock(dailyDto?.sunset?.getOrNull(i)),
        )
    }

    val currentHourly = hourlyPoints.firstOrNull()
    val today = dailyList.firstOrNull()

    val currentFeels =
      FeelsLikeCalculator.calculate(
        airTempC = current.temperature2m,
        humidityPercent = current.relativeHumidity2m,
        windSpeedKmh = current.windSpeed10m,
      )

    val aqiCurrent = aqiResponse?.current
    val aqiSummary =
      aqiCurrent?.usAqi?.let { usAqi ->
        AirQualitySummary(
          usAqi = usAqi,
          pm25 = aqiCurrent.pm25 ?: 0.0,
          pm10 = aqiCurrent.pm10 ?: 0.0,
          categoryLabel =
            when {
              usAqi <= 50 -> "Crisp & Clean"
              usAqi <= 100 -> "Moderate"
              usAqi <= 150 -> "Sensitive"
              else -> "Hazy Air"
            },
        )
      }

    CityWeather(
      city = city,
      localTimeDisplay = formatTimeClock(current.time),
      currentTempC = current.temperature2m,
      feelsLikeC = currentFeels.feelsLikeC,
      feelsLikeResult = currentFeels,
      condition = WeatherCondition.fromWmoCode(current.weatherCode),
      isDay = current.isDay == 1,
      humidity = current.relativeHumidity2m,
      cloudCoverPct = current.cloudCover,
      windSpeedKmh = current.windSpeed10m,
      windGustsKmh = current.windGusts10m,
      windDirectionDeg = current.windDirection10m,
      pressureHpa = current.surfacePressure,
      uvIndex = currentHourly?.uvIndex ?: 0.0,
      visibilityKm = currentHourly?.visibilityKm ?: 16.0,
      dewPointC = hourlyDto?.dewPoint2m?.getOrNull(startIdx) ?: (current.temperature2m - 4.0),
      precipProbNow = currentHourly?.precipProb ?: 0,
      todayHighC = today?.tempMaxC ?: current.temperature2m,
      todayLowC = today?.tempMinC ?: current.temperature2m,
      sunriseDisplay = today?.sunrise ?: "--:--",
      sunsetDisplay = today?.sunset ?: "--:--",
      dayProgress = computeDayProgress(current.time, sunriseIso, sunsetIso),
      hourly = hourlyPoints,
      daily = dailyList,
      airQuality = aqiSummary,
      moonPhase = MoonPhaseCalculator.calculateFromIso(current.time, forecast.utcOffsetSeconds),
      timeOfDayPhase =
        computeTimeOfDayPhase(
          currentIso = current.time,
          sunriseIso = sunriseIso,
          sunsetIso = sunsetIso,
          isDay = current.isDay == 1,
        ),
      utcOffsetSeconds = forecast.utcOffsetSeconds,
      fetchedAtMillis = System.currentTimeMillis(),
    )
  }

  /**
   * Fetches a 4x4 regional meteorological grid (16 coordinates) around [city] in a single
   * Open-Meteo multi-point request for animated precipitation, cloud cover, and wind flow radar.
   */
  suspend fun fetchRadarGrid(city: SavedCity, currentHourIsoPrefix: String?): RadarGridData =
    withContext(Dispatchers.IO) {
      val rows = 4
      val cols = 4
      val spanLat = 2.4
      val spanLon = 2.8

      val lats = mutableListOf<Double>()
      val lons = mutableListOf<Double>()
      for (r in 0 until rows) {
        val latFrac = 0.5 - (r.toDouble() / (rows - 1).toDouble()) // North (+span/2) to South (-span/2)
        val lat = (city.latitude + latFrac * spanLat).coerceIn(-85.0, 85.0)
        for (c in 0 until cols) {
          val lonFrac = (c.toDouble() / (cols - 1).toDouble()) - 0.5 // West to East
          val lon = ((city.longitude + lonFrac * spanLon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0
          lats += lat
          lons += lon
        }
      }

      val latQuery = lats.joinToString(",") { String.format(Locale.US, "%.4f", it) }
      val lonQuery = lons.joinToString(",") { String.format(Locale.US, "%.4f", it) }

      val rawJson = forecastService.getRadarGridRaw(latQuery, lonQuery).string().trim()
      val dtos =
        if (rawJson.startsWith("[")) {
          radarListAdapter.fromJson(rawJson).orEmpty()
        } else {
          listOfNotNull(radarSingleAdapter.fromJson(rawJson))
        }

      if (dtos.isEmpty()) error("Empty radar grid response")

      val sampleTimes = dtos.first().hourly?.time.orEmpty()
      val startIdx =
        if (!currentHourIsoPrefix.isNullOrBlank()) {
          sampleTimes.indexOfFirst { it.startsWith(currentHourIsoPrefix) }.let { if (it < 0) 0 else it }
        } else {
          0
        }
      val frameCount = minOf(12, (sampleTimes.size - startIdx).coerceAtLeast(1))
      val timeLabels =
        (0 until frameCount).map { offset ->
          val iso = sampleTimes.getOrNull(startIdx + offset).orEmpty()
          if (offset == 0) "Now" else formatHourAmPm(iso)
        }

      val points =
        dtos.mapIndexed { idx, dto ->
          val row = idx / cols
          val col = idx % cols
          val hourly = dto.hourly
          val precipSlice =
            (0 until frameCount).map { o -> hourly?.precipitation?.getOrNull(startIdx + o) ?: 0.0 }
          val cloudSlice =
            (0 until frameCount).map { o -> hourly?.cloudCover?.getOrNull(startIdx + o) ?: 0 }
          val windSlice =
            (0 until frameCount).map { o -> hourly?.windSpeed10m?.getOrNull(startIdx + o) ?: 0.0 }
          val dirSlice =
            (0 until frameCount).map { o -> hourly?.windDirection10m?.getOrNull(startIdx + o) ?: 0 }

          RadarGridPoint(
            row = row,
            col = col,
            latitude = dto.latitude,
            longitude = dto.longitude,
            hourlyPrecipMm = precipSlice,
            hourlyCloudPct = cloudSlice,
            hourlyWindKmh = windSlice,
            hourlyWindDirDeg = dirSlice,
          )
        }

      RadarGridData(
        cityId = city.id,
        cityName = city.name,
        centerLat = city.latitude,
        centerLon = city.longitude,
        rows = rows,
        cols = cols,
        spanLatDeg = spanLat,
        spanLonDeg = spanLon,
        timeLabels = timeLabels,
        points = points,
      )
    }

  suspend fun searchCities(query: String): List<SavedCity> {
    val trimmed = query.trim()
    if (trimmed.length < 2) return emptyList()
    val response = geocodingService.searchCities(query = trimmed)
    return response.results.orEmpty().map { dto ->
      SavedCity(
        id = "geo-${dto.id}",
        name = dto.name,
        region = dto.admin1.orEmpty(),
        country = dto.country.orEmpty(),
        latitude = dto.latitude,
        longitude = dto.longitude,
        timezone = dto.timezone ?: "auto",
      )
    }
  }

  @Suppress("DEPRECATION")
  suspend fun buildCityFromCoordinates(
    context: Context,
    latitude: Double,
    longitude: Double,
  ): SavedCity =
    withContext(Dispatchers.IO) {
      var cityName = "Current Spot"
      var region = ""
      var country = ""
      runCatching {
        val geocoder = Geocoder(context, Locale.getDefault())
        val addresses = geocoder.getFromLocation(latitude, longitude, 1)
        val first = addresses?.firstOrNull()
        if (first != null) {
          cityName =
            first.locality
              ?: first.subAdminArea
              ?: first.adminArea
              ?: first.featureName
              ?: "Current Spot"
          region = first.adminArea.orEmpty()
          country = first.countryName.orEmpty()
        }
      }
      SavedCity(
        id = "gps-current",
        name = cityName,
        region = region,
        country = country,
        latitude = latitude,
        longitude = longitude,
        isCurrentLocation = true,
      )
    }

  private fun formatHourOnly(iso: String): String {
    val hh = iso.substringAfter("T", "").take(2).toIntOrNull() ?: return "--"
    return when {
      hh == 0 -> "12a"
      hh < 12 -> "${hh}a"
      hh == 12 -> "12p"
      else -> "${hh - 12}p"
    }
  }

  private fun formatHourAmPm(iso: String): String {
    val hh = iso.substringAfter("T", "").take(2).toIntOrNull() ?: return "--:--"
    val suffix = if (hh < 12) "AM" else "PM"
    val hour12 = when {
      hh == 0 -> 12
      hh > 12 -> hh - 12
      else -> hh
    }
    return "$hour12:00 $suffix"
  }

  private fun formatTimeClock(iso: String?): String {
    if (iso.isNullOrBlank() || !iso.contains("T")) return "--:--"
    val timePart = iso.substringAfter("T")
    val hh = timePart.take(2).toIntOrNull() ?: return "--:--"
    val mm = timePart.drop(3).take(2).toIntOrNull() ?: 0
    val suffix = if (hh < 12) "AM" else "PM"
    val hour12 = when {
      hh == 0 -> 12
      hh > 12 -> hh - 12
      else -> hh
    }
    return String.format(Locale.US, "%d:%02d %s", hour12, mm, suffix)
  }

  private fun formatDayName(dateIso: String): String {
    return runCatching {
      val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
      val out = SimpleDateFormat("EEE", Locale.US)
      val date = parser.parse(dateIso)
      if (date != null) out.format(date) else dateIso
    }.getOrDefault(dateIso)
  }

  private fun formatShortDate(dateIso: String): String {
    return runCatching {
      val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
      val out = SimpleDateFormat("MMM d", Locale.US)
      val date = parser.parse(dateIso)
      if (date != null) out.format(date) else ""
    }.getOrDefault("")
  }

  private fun computeDayProgress(currentIso: String, sunriseIso: String?, sunsetIso: String?): Float {
    val nowMins = extractMinutesOfDay(currentIso) ?: return 0.5f
    val riseMins = extractMinutesOfDay(sunriseIso) ?: 390
    val setMins = extractMinutesOfDay(sunsetIso) ?: 1110
    if (setMins <= riseMins) return 0.5f
    return ((nowMins - riseMins).toFloat() / (setMins - riseMins).toFloat()).coerceIn(0f, 1f)
  }

  private fun computeTimeOfDayPhase(
    currentIso: String,
    sunriseIso: String?,
    sunsetIso: String?,
    isDay: Boolean,
  ): TimeOfDayPhase {
    val nowMins = extractMinutesOfDay(currentIso)
    val riseMins = extractMinutesOfDay(sunriseIso) ?: 390
    val setMins = extractMinutesOfDay(sunsetIso) ?: 1110
    return if (nowMins != null) {
      resolveTimeOfDayPhase(nowMins, riseMins, setMins, isDay)
    } else {
      if (isDay) TimeOfDayPhase.DAYLIGHT else TimeOfDayPhase.NIGHT
    }
  }

  private fun extractMinutesOfDay(iso: String?): Int? {
    if (iso.isNullOrBlank() || !iso.contains("T")) return null
    val timePart = iso.substringAfter("T")
    val hh = timePart.take(2).toIntOrNull() ?: return null
    val mm = timePart.drop(3).take(2).toIntOrNull() ?: return null
    return hh * 60 + mm
  }

  companion object {
    fun resolveTimeOfDayPhase(
      nowMins: Int,
      sunriseMins: Int,
      sunsetMins: Int,
      isDay: Boolean,
    ): TimeOfDayPhase {
      val dawnStart = sunriseMins - 40
      val dawnEnd = sunriseMins + 45
      val middayMins = (sunriseMins + sunsetMins) / 2
      val morningEnd = minOf(sunriseMins + 180, middayMins - 30)
      val goldenStart = maxOf(sunsetMins - 75, middayMins + 30)
      val goldenEnd = sunsetMins + 15
      val duskEnd = sunsetMins + 60

      return when {
        nowMins in dawnStart..dawnEnd -> TimeOfDayPhase.DAWN
        nowMins in (dawnEnd + 1)..morningEnd -> TimeOfDayPhase.MORNING
        nowMins in (morningEnd + 1) until goldenStart -> TimeOfDayPhase.DAYLIGHT
        nowMins in goldenStart..goldenEnd -> TimeOfDayPhase.GOLDEN_HOUR
        nowMins in (goldenEnd + 1)..duskEnd -> TimeOfDayPhase.DUSK
        !isDay -> TimeOfDayPhase.NIGHT
        else -> TimeOfDayPhase.DAYLIGHT
      }
    }
  }
}
