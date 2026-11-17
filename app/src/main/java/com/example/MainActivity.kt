package com.example

import android.content.ComponentCallbacks2
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CityLoadState
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition
import com.example.data.repository.MoonPhaseCalculator
import com.example.ui.components.BeveledNumeralRenderer
import com.example.ui.screens.WeatherHomeScreen
import com.example.ui.theme.SkyPopTheme
import com.example.viewmodel.WeatherViewModel

class MainActivity : ComponentActivity() {
  private val viewModel: WeatherViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val activeLoad = uiState.weatherByCity[uiState.activeCityId]
      val activeWeather =
        (activeLoad as? CityLoadState.Success)?.data
          ?: (activeLoad as? CityLoadState.Error)?.cached
      val selectedHourIdx = uiState.selectedHourByCity[uiState.activeCityId] ?: 0
      val activeHourly =
        if (selectedHourIdx > 0) activeWeather?.hourly?.getOrNull(selectedHourIdx) else null
      val isNightAtmosphere = (activeHourly?.isDay ?: activeWeather?.isDay) == false
      val effectiveMoon =
        remember(activeHourly?.isoTime, activeWeather?.utcOffsetSeconds, activeWeather?.moonPhase) {
          val weather = activeWeather
          if (activeHourly != null && weather != null) {
            MoonPhaseCalculator.calculateFromIso(activeHourly.isoTime, weather.utcOffsetSeconds)
          } else {
            weather?.moonPhase
          }
        }

      SkyPopTheme(
        skin = uiState.preferences.skin,
        appearanceMode = uiState.preferences.appearanceMode,
        isNightAtmosphere = isNightAtmosphere,
        timeOfDayPhase =
          activeHourly?.timeOfDayPhase ?: activeWeather?.timeOfDayPhase ?: TimeOfDayPhase.DAYLIGHT,
        condition =
          activeHourly?.condition ?: activeWeather?.condition ?: WeatherCondition.PARTLY_CLOUDY,
        cloudCoverPct = activeHourly?.cloudCoverPct ?: activeWeather?.cloudCoverPct ?: 40,
        isWaxingMoon = effectiveMoon?.isWaxing ?: true,
      ) {
        WeatherHomeScreen(uiState = uiState, viewModel = viewModel)
      }
    }
  }

  override fun onTrimMemory(level: Int) {
    super.onTrimMemory(level)
    if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
      BeveledNumeralRenderer.clearCache()
    }
  }
}
