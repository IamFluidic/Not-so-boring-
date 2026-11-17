package com.example.viewmodel

import android.annotation.SuppressLint
import android.app.Application
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.TactileSoundPlayer
import com.example.data.model.CityLoadState
import com.example.data.model.RadarLayer
import com.example.data.model.RadarLoadState
import com.example.data.model.SavedCity
import com.example.data.model.ThemeAppearanceMode
import com.example.data.model.WeatherPreferences
import com.example.data.network.OpenMeteoNetwork
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.WeatherRepository
import com.example.ui.theme.WeatherSkin
import com.example.widget.SkyPopWidgetUpdater
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class WeatherUiState(
  val cities: List<SavedCity> = UserPreferencesRepository.DEFAULT_CITIES,
  val activeCityId: String = UserPreferencesRepository.DEFAULT_CITIES.first().id,
  val weatherByCity: Map<String, CityLoadState> = emptyMap(),
  val radarByCity: Map<String, RadarLoadState> = emptyMap(),
  val selectedHourByCity: Map<String, Int> = emptyMap(),
  val selectedRadarLayer: RadarLayer = RadarLayer.PRECIPITATION,
  val preferences: WeatherPreferences = WeatherPreferences(),
  val isRefreshing: Boolean = false,
  val searchQuery: String = "",
  val searchResults: List<SavedCity> = emptyList(),
  val isSearching: Boolean = false,
  val searchError: String? = null,
  val isLocatingGps: Boolean = false,
  val locationBannerMessage: String? = null,
)

class WeatherViewModel(application: Application) : AndroidViewModel(application) {
  private val prefsRepo = UserPreferencesRepository(application.applicationContext)
  private val weatherRepo = WeatherRepository()
  private val soundPlayer = TactileSoundPlayer()

  private val weatherByCityFlow = MutableStateFlow<Map<String, CityLoadState>>(emptyMap())
  private val radarByCityFlow = MutableStateFlow<Map<String, RadarLoadState>>(emptyMap())
  private val selectedHourByCityFlow = MutableStateFlow<Map<String, Int>>(emptyMap())
  private val selectedRadarLayerFlow = MutableStateFlow(RadarLayer.PRECIPITATION)
  private val isRefreshingFlow = MutableStateFlow(false)
  private val searchQueryFlow = MutableStateFlow("")
  private val searchResultsFlow = MutableStateFlow<List<SavedCity>>(emptyList())
  private val isSearchingFlow = MutableStateFlow(false)
  private val searchErrorFlow = MutableStateFlow<String?>(null)
  private val isLocatingGpsFlow = MutableStateFlow(false)
  private val locationBannerFlow = MutableStateFlow<String?>(null)

  private var searchJob: Job? = null
  private val activeCityJobs = mutableMapOf<String, Job>()
  private val radarJobByCity = mutableMapOf<String, Job>()

  companion object {
    private const val CITY_CACHE_TTL_MS = 5 * 60 * 1000L
    private const val MAX_CACHED_RADAR_CITIES = 2
  }

  private data class AuxiliaryState(
    val isRefreshing: Boolean,
    val searchQuery: String,
    val searchResults: List<SavedCity>,
    val isSearching: Boolean,
    val searchError: String?,
    val isLocatingGps: Boolean,
    val locationBannerMessage: String?,
    val radarByCity: Map<String, RadarLoadState>,
    val selectedRadarLayer: RadarLayer,
  )

  private val searchAuxFlow =
    combine(
      isRefreshingFlow,
      searchQueryFlow,
      searchResultsFlow,
      isSearchingFlow,
      searchErrorFlow,
    ) { refreshing, query, results, searching, error ->
      AuxiliaryState(
        isRefreshing = refreshing,
        searchQuery = query,
        searchResults = results,
        isSearching = searching,
        searchError = error,
        isLocatingGps = false,
        locationBannerMessage = null,
        radarByCity = emptyMap(),
        selectedRadarLayer = RadarLayer.PRECIPITATION,
      )
    }

  private val radarAndGpsAuxFlow =
    combine(
      isLocatingGpsFlow,
      locationBannerFlow,
      radarByCityFlow,
      selectedRadarLayerFlow,
    ) { loc, msg, radar, layer ->
      listOf(loc, msg, radar, layer)
    }

  private val auxiliaryFlow =
    combine(searchAuxFlow, radarAndGpsAuxFlow) { aux, extra ->
      @Suppress("UNCHECKED_CAST")
      aux.copy(
        isLocatingGps = extra[0] as Boolean,
        locationBannerMessage = extra[1] as String?,
        radarByCity = extra[2] as Map<String, RadarLoadState>,
        selectedRadarLayer = extra[3] as RadarLayer,
      )
    }

  val uiState: StateFlow<WeatherUiState> =
    combine(
      prefsRepo.savedCitiesFlow,
      prefsRepo.activeCityIdFlow,
      prefsRepo.preferencesFlow,
      weatherByCityFlow,
      selectedHourByCityFlow,
    ) { cities, activeId, prefs, weatherMap, hourMap ->
      WeatherUiState(
        cities = cities,
        activeCityId =
          if (cities.any { it.id == activeId }) activeId else cities.firstOrNull()?.id.orEmpty(),
        weatherByCity = weatherMap,
        selectedHourByCity = hourMap,
        preferences = prefs,
      )
    }.combine(auxiliaryFlow) { state, aux ->
      state.copy(
        isRefreshing = aux.isRefreshing,
        searchQuery = aux.searchQuery,
        searchResults = aux.searchResults,
        isSearching = aux.isSearching,
        searchError = aux.searchError,
        isLocatingGps = aux.isLocatingGps,
        locationBannerMessage = aux.locationBannerMessage,
        radarByCity = aux.radarByCity,
        selectedRadarLayer = aux.selectedRadarLayer,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = WeatherUiState(),
    )

  init {
    OpenMeteoNetwork.init(application.cacheDir)
    viewModelScope.launch {
      combine(prefsRepo.savedCitiesFlow, prefsRepo.activeCityIdFlow) { cities, activeId ->
        cities to activeId
      }.collect { (cities, activeId) ->
        val validIds = cities.mapTo(HashSet(cities.size)) { it.id }
        weatherByCityFlow.update { map -> map.filterKeys { it in validIds } }
        radarByCityFlow.update { map -> map.filterKeys { it in validIds } }
        selectedHourByCityFlow.update { map -> map.filterKeys { it in validIds } }

        val targetCity = cities.firstOrNull { it.id == activeId } ?: cities.firstOrNull()
        if (targetCity != null) {
          val existing = weatherByCityFlow.value[targetCity.id]
          if (existing == null || existing is CityLoadState.Error) {
            loadCity(targetCity)
          }
        }
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    soundPlayer.release()
    activeCityJobs.values.forEach { it.cancel() }
    activeCityJobs.clear()
    radarJobByCity.values.forEach { it.cancel() }
    radarJobByCity.clear()
  }

  fun ensureCityLoaded(city: SavedCity) {
    val existing = weatherByCityFlow.value[city.id]
    if (existing == null || existing is CityLoadState.Error) {
      loadCity(city)
    }
  }

  fun ensureAllCitiesLoaded() {
    uiState.value.cities.forEach { city ->
      ensureCityLoaded(city)
    }
  }

  fun loadCity(city: SavedCity, force: Boolean = false) {
    val current = weatherByCityFlow.value[city.id]
    if (!force && current is CityLoadState.Success) {
      val ageMs = System.currentTimeMillis() - current.data.fetchedAtMillis
      if (ageMs < CITY_CACHE_TTL_MS) {
        return
      }
    }

    if (!force && activeCityJobs[city.id]?.isActive == true) {
      return
    }

    val cached = (current as? CityLoadState.Success)?.data
      ?: (current as? CityLoadState.Error)?.cached

    if (cached == null) {
      weatherByCityFlow.update { it + (city.id to CityLoadState.Loading) }
    }

    activeCityJobs[city.id]?.cancel()
    activeCityJobs[city.id] =
      viewModelScope.launch {
        runCatching { weatherRepo.fetchCityWeather(city) }
          .onSuccess { weather ->
            weatherByCityFlow.update { it + (city.id to CityLoadState.Success(weather)) }
            if (city.id == uiState.value.activeCityId || city.id == uiState.value.cities.firstOrNull()?.id) {
              SkyPopWidgetUpdater.pushWeatherAndSyncWidgets(getApplication(), weather)
            }
          }
          .onFailure { err ->
            weatherByCityFlow.update {
              it +
                (city.id to
                  CityLoadState.Error(
                    message = err.localizedMessage ?: "Unable to reach weather satellites.",
                    cached = cached,
                  ))
            }
          }
      }
  }

  fun loadRadarForCity(
    city: SavedCity,
    currentHourPrefix: String? = null,
    force: Boolean = false,
  ) {
    val existing = radarByCityFlow.value[city.id]
    if (!force && existing is RadarLoadState.Ready) return
    if (!force && radarJobByCity[city.id]?.isActive == true) return

    radarByCityFlow.update { it + (city.id to RadarLoadState.Loading) }
    radarJobByCity[city.id]?.cancel()
    radarJobByCity[city.id] =
      viewModelScope.launch {
        runCatching { weatherRepo.fetchRadarGrid(city, currentHourPrefix) }
          .onSuccess { grid ->
            radarByCityFlow.update { currentMap ->
              val next = currentMap.toMutableMap()
              next[city.id] = RadarLoadState.Ready(grid)
              // Bound cached 4x4 radar grids in memory to avoid retaining large multi-city matrices
              while (next.size > MAX_CACHED_RADAR_CITIES) {
                val evictKey = next.keys.firstOrNull { it != city.id } ?: break
                next.remove(evictKey)
              }
              next
            }
          }
          .onFailure { err ->
            radarByCityFlow.update {
              it + (city.id to RadarLoadState.Error(err.localizedMessage ?: "Radar grid unavailable"))
            }
          }
      }
  }

  fun selectRadarLayer(layer: RadarLayer) {
    if (selectedRadarLayerFlow.value != layer) {
      selectedRadarLayerFlow.value = layer
      playPopSoundIfEnabled()
    }
  }

  fun refreshActiveCity(city: SavedCity) {
    viewModelScope.launch {
      isRefreshingFlow.value = true
      runCatching { weatherRepo.fetchCityWeather(city) }
        .onSuccess { weather ->
          weatherByCityFlow.update { it + (city.id to CityLoadState.Success(weather)) }
          selectedHourByCityFlow.update { it + (city.id to 0) }
          loadRadarForCity(city, weather.hourly.firstOrNull()?.isoTime?.take(13), force = true)
          SkyPopWidgetUpdater.pushWeatherAndSyncWidgets(getApplication(), weather)
        }
        .onFailure { err ->
          val existing = weatherByCityFlow.value[city.id]
          val cached =
            (existing as? CityLoadState.Success)?.data
              ?: (existing as? CityLoadState.Error)?.cached
          weatherByCityFlow.update {
            it +
              (city.id to
                CityLoadState.Error(
                  message = err.localizedMessage ?: "Couldn't refresh weather right now.",
                  cached = cached,
                ))
          }
        }
      isRefreshingFlow.value = false
    }
  }

  fun selectCity(cityId: String) {
    viewModelScope.launch {
      prefsRepo.setActiveCityId(cityId)
      val activeWeather = (weatherByCityFlow.value[cityId] as? CityLoadState.Success)?.data
      SkyPopWidgetUpdater.pushWeatherAndSyncWidgets(getApplication(), activeWeather)
    }
  }

  fun selectScrubberHour(cityId: String, hourIndex: Int) {
    val previous = selectedHourByCityFlow.value[cityId] ?: 0
    if (previous != hourIndex) {
      selectedHourByCityFlow.update { it + (cityId to hourIndex) }
      if (uiState.value.preferences.soundEffectsEnabled) {
        soundPlayer.playTick()
      }
    }
  }

  fun playPopSoundIfEnabled() {
    if (uiState.value.preferences.soundEffectsEnabled) {
      soundPlayer.playPop()
    }
  }

  fun playTickSoundIfEnabled() {
    if (uiState.value.preferences.soundEffectsEnabled) {
      soundPlayer.playTick()
    }
  }

  fun onSearchQueryChange(query: String) {
    searchQueryFlow.value = query
    searchErrorFlow.value = null
    searchJob?.cancel()

    val trimmed = query.trim()
    if (trimmed.length < 2) {
      searchResultsFlow.value = emptyList()
      isSearchingFlow.value = false
      return
    }

    searchJob =
      viewModelScope.launch {
        isSearchingFlow.value = true
        delay(320)
        runCatching { weatherRepo.searchCities(trimmed) }
          .onSuccess { results ->
            searchResultsFlow.value = results
            isSearchingFlow.value = false
          }
          .onFailure { err ->
            searchErrorFlow.value = err.localizedMessage ?: "Search failed. Check connection."
            isSearchingFlow.value = false
          }
      }
  }

  fun addAndSelectCity(city: SavedCity) {
    viewModelScope.launch {
      val currentList = uiState.value.cities.toMutableList()
      val existingIndex =
        currentList.indexOfFirst {
          it.id == city.id ||
            (it.name.equals(city.name, ignoreCase = true) &&
              kotlin.math.abs(it.latitude - city.latitude) < 0.05)
        }
      val targetCity =
        if (existingIndex >= 0) {
          currentList[existingIndex]
        } else {
          if (city.isCurrentLocation) {
            currentList.removeAll { it.isCurrentLocation }
            currentList.add(0, city)
          } else {
            currentList.add(city)
          }
          prefsRepo.saveCities(currentList)
          city
        }
      prefsRepo.setActiveCityId(targetCity.id)
      loadCity(targetCity, force = true)
      searchQueryFlow.value = ""
      searchResultsFlow.value = emptyList()
    }
  }

  fun removeCity(cityId: String) {
    viewModelScope.launch {
      val currentList = uiState.value.cities
      if (currentList.size <= 1) return@launch
      val updated = currentList.filterNot { it.id == cityId }
      prefsRepo.saveCities(updated)
      if (uiState.value.activeCityId == cityId && updated.isNotEmpty()) {
        prefsRepo.setActiveCityId(updated.first().id)
      }
    }
  }

  fun reorderCities(newOrder: List<SavedCity>) {
    val previousCities = uiState.value.cities
    if (newOrder.isEmpty() || newOrder == previousCities) return
    val newFirstCityId = newOrder.first().id
    val firstCityChanged = previousCities.firstOrNull()?.id != newFirstCityId
    viewModelScope.launch {
      prefsRepo.saveCities(newOrder)
      if (firstCityChanged) {
        prefsRepo.setActiveCityId(newFirstCityId)
      }
      val firstWeather = (weatherByCityFlow.value[newFirstCityId] as? CityLoadState.Success)?.data
      SkyPopWidgetUpdater.pushWeatherAndSyncWidgets(getApplication(), firstWeather)
    }
  }

  @SuppressLint("MissingPermission")
  fun fetchCurrentGpsLocation(onFinished: (() -> Unit)? = null) {
    viewModelScope.launch {
      isLocatingGpsFlow.value = true
      locationBannerFlow.value = null
      val context = getApplication<Application>().applicationContext
      val client = LocationServices.getFusedLocationProviderClient(context)

      val location =
        runCatching {
          suspendCancellableCoroutine<Location?> { cont ->
            val cts = CancellationTokenSource()
            cont.invokeOnCancellation { cts.cancel() }
            client
              .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token)
              .addOnSuccessListener { loc ->
                if (loc != null) {
                  cont.resume(loc)
                } else {
                  client.lastLocation
                    .addOnSuccessListener { last -> cont.resume(last) }
                    .addOnFailureListener { cont.resume(null) }
                }
              }
              .addOnFailureListener {
                client.lastLocation
                  .addOnSuccessListener { last -> cont.resume(last) }
                  .addOnFailureListener { cont.resume(null) }
              }
          }
        }.getOrNull()

      if (location != null) {
        val gpsCity =
          weatherRepo.buildCityFromCoordinates(context, location.latitude, location.longitude)
        addAndSelectCity(gpsCity)
        locationBannerFlow.value = "Pinpointed ${gpsCity.name}"
        onFinished?.invoke()
      } else {
        locationBannerFlow.value = "GPS signal unavailable. Try searching your city."
      }
      isLocatingGpsFlow.value = false
    }
  }

  fun clearLocationBanner() {
    locationBannerFlow.value = null
  }

  fun setUseFahrenheit(enabled: Boolean) {
    viewModelScope.launch {
      prefsRepo.setUseFahrenheit(enabled)
      SkyPopWidgetUpdater.pushWeatherAndSyncWidgets(getApplication())
    }
  }

  fun setUseMph(enabled: Boolean) {
    viewModelScope.launch {
      prefsRepo.setUseMph(enabled)
      SkyPopWidgetUpdater.pushWeatherAndSyncWidgets(getApplication())
    }
  }

  fun setSkin(skin: WeatherSkin) {
    viewModelScope.launch {
      prefsRepo.setSkin(skin)
      SkyPopWidgetUpdater.pushWeatherAndSyncWidgets(getApplication())
    }
  }

  fun setAppearanceMode(mode: ThemeAppearanceMode) {
    viewModelScope.launch {
      prefsRepo.setAppearanceMode(mode)
      SkyPopWidgetUpdater.pushWeatherAndSyncWidgets(getApplication())
    }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setHapticsEnabled(enabled) }
  }

  fun setSoundEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setSoundEnabled(enabled) }
  }
}
