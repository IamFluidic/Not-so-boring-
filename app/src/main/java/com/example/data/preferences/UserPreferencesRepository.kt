package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.SavedCity
import com.example.data.model.ThemeAppearanceMode
import com.example.data.model.WeatherPreferences
import com.example.data.network.OpenMeteoNetwork
import com.example.ui.theme.WeatherSkin
import com.squareup.moshi.Types
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.skyPopDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "skypop_preferences")

class UserPreferencesRepository(private val context: Context) {

  private object Keys {
    val USE_FAHRENHEIT = booleanPreferencesKey("use_fahrenheit")
    val USE_MPH = booleanPreferencesKey("use_mph")
    val SKIN_ID = stringPreferencesKey("skin_id")
    val APPEARANCE_MODE_ID = stringPreferencesKey("appearance_mode_id")
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
    val SAVED_CITIES_JSON = stringPreferencesKey("saved_cities_json")
    val ACTIVE_CITY_ID = stringPreferencesKey("active_city_id")
  }

  private val cityListType =
    Types.newParameterizedType(List::class.java, SavedCity::class.java)
  private val cityListAdapter = OpenMeteoNetwork.moshi.adapter<List<SavedCity>>(cityListType)

  val preferencesFlow: Flow<WeatherPreferences> =
    context.skyPopDataStore.data.map { prefs ->
      WeatherPreferences(
        useFahrenheit = prefs[Keys.USE_FAHRENHEIT] ?: false,
        useMph = prefs[Keys.USE_MPH] ?: false,
        skin = WeatherSkin.fromId(prefs[Keys.SKIN_ID]),
        appearanceMode = ThemeAppearanceMode.fromId(prefs[Keys.APPEARANCE_MODE_ID]),
        hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
        soundEffectsEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
      )
    }

  val savedCitiesFlow: Flow<List<SavedCity>> =
    context.skyPopDataStore.data.map { prefs ->
      val raw = prefs[Keys.SAVED_CITIES_JSON]
      val parsed =
        if (!raw.isNullOrBlank()) {
          runCatching { cityListAdapter.fromJson(raw) }.getOrNull()
        } else {
          null
        }
      if (parsed.isNullOrEmpty()) DEFAULT_CITIES else parsed
    }

  val activeCityIdFlow: Flow<String> =
    context.skyPopDataStore.data.map { prefs ->
      prefs[Keys.ACTIVE_CITY_ID] ?: DEFAULT_CITIES.first().id
    }

  suspend fun setUseFahrenheit(useFahrenheit: Boolean) {
    context.skyPopDataStore.edit { it[Keys.USE_FAHRENHEIT] = useFahrenheit }
  }

  suspend fun setUseMph(useMph: Boolean) {
    context.skyPopDataStore.edit { it[Keys.USE_MPH] = useMph }
  }

  suspend fun setSkin(skin: WeatherSkin) {
    context.skyPopDataStore.edit { it[Keys.SKIN_ID] = skin.id }
  }

  suspend fun setAppearanceMode(mode: ThemeAppearanceMode) {
    context.skyPopDataStore.edit { it[Keys.APPEARANCE_MODE_ID] = mode.id }
  }

  suspend fun setHapticsEnabled(enabled: Boolean) {
    context.skyPopDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
  }

  suspend fun setSoundEnabled(enabled: Boolean) {
    context.skyPopDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
  }

  suspend fun setActiveCityId(cityId: String) {
    context.skyPopDataStore.edit { it[Keys.ACTIVE_CITY_ID] = cityId }
  }

  suspend fun saveCities(cities: List<SavedCity>) {
    val safeList = cities.ifEmpty { DEFAULT_CITIES }
    context.skyPopDataStore.edit {
      it[Keys.SAVED_CITIES_JSON] = cityListAdapter.toJson(safeList)
    }
  }

  companion object {
    val DEFAULT_CITIES =
      listOf(
        SavedCity(
          id = "sf-us",
          name = "San Francisco",
          region = "California",
          country = "United States",
          latitude = 37.7749,
          longitude = -122.4194,
          timezone = "America/Los_Angeles",
        ),
        SavedCity(
          id = "lisbon-pt",
          name = "Lisbon",
          region = "Lisbon",
          country = "Portugal",
          latitude = 38.7223,
          longitude = -9.1393,
          timezone = "Europe/Lisbon",
        ),
        SavedCity(
          id = "tokyo-jp",
          name = "Tokyo",
          region = "Tokyo",
          country = "Japan",
          latitude = 35.6762,
          longitude = 139.6503,
          timezone = "Asia/Tokyo",
        ),
        SavedCity(
          id = "reykjavik-is",
          name = "Reykjavik",
          region = "Capital Region",
          country = "Iceland",
          latitude = 64.1466,
          longitude = -21.9426,
          timezone = "Atlantic/Reykjavik",
        ),
      )
  }
}
