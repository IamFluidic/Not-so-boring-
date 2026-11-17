package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CityLoadState
import com.example.data.model.CityWeather
import com.example.data.model.RadarLoadState
import com.example.data.model.SavedCity
import com.example.data.model.ThemeAppearanceMode
import com.example.data.model.WeatherCondition
import com.example.data.repository.MoonPhaseCalculator
import com.example.ui.components.CapsuleTimelineBar
import com.example.ui.components.CompactDailyStrip
import com.example.ui.components.DioramaParticleSimulation
import com.example.ui.components.FeelsLikeBreakdownCard
import com.example.ui.components.GlassmorphicPanel
import com.example.ui.components.GlobalAtmosphericBackground
import com.example.ui.components.HapticDetents
import com.example.ui.components.HourlyScrubberCard
import com.example.ui.components.MoonPhaseModalSheet
import com.example.ui.components.SculpturalHeroTemperature
import com.example.ui.components.TactileCard
import com.example.ui.components.TactilePillButton
import com.example.ui.components.WeatherDioramaCanvas
import com.example.ui.components.WeatherRadarFullScreenSheet
import com.example.ui.components.captureGlassBackdrop
import com.example.ui.components.rememberAccelerometerTiltState
import com.example.ui.components.rememberDynamicBackdropState
import com.example.ui.theme.AtmosphereEngine
import com.example.ui.theme.SkyPopTheme
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.viewmodel.WeatherUiState
import com.example.viewmodel.WeatherViewModel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherHomeScreen(
  uiState: WeatherUiState,
  viewModel: WeatherViewModel,
) {
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  var showCitySheet by remember { mutableStateOf(false) }
  var showStudioSheet by remember { mutableStateOf(false) }
  var showHourlySheet by remember { mutableStateOf(false) }
  var showRadarSheet by remember { mutableStateOf(false) }
  var showFeelsLikeSheet by remember { mutableStateOf(false) }
  var showMoonPhaseSheet by remember { mutableStateOf(false) }
  var showFeelsLikeOnHero by remember { mutableStateOf(false) }

  val cities = uiState.cities
  val activeIndex =
    cities.indexOfFirst { it.id == uiState.activeCityId }.let { if (it < 0) 0 else it }

  val pagerState = rememberPagerState(initialPage = activeIndex, pageCount = { cities.size })

  LaunchedEffect(activeIndex, cities.size) {
    if (cities.isNotEmpty() && pagerState.currentPage != activeIndex) {
      pagerState.animateScrollToPage(activeIndex.coerceIn(0, cities.lastIndex))
    }
  }

  LaunchedEffect(pagerState, cities) {
    snapshotFlow { pagerState.settledPage }
      .collect { page ->
        val city = cities.getOrNull(page)
        if (city != null && city.id != uiState.activeCityId) {
          viewModel.selectCity(city.id)
          if (uiState.preferences.hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          }
        }
      }
  }

  val activeCity = cities.getOrNull(pagerState.currentPage) ?: cities.firstOrNull()
  val activeLoadState = activeCity?.let { uiState.weatherByCity[it.id] }
  val activeWeather =
    (activeLoadState as? CityLoadState.Success)?.data
      ?: (activeLoadState as? CityLoadState.Error)?.cached
  val activeSelectedHour = activeCity?.let { uiState.selectedHourByCity[it.id] ?: 0 } ?: 0
  val activeScrubbedPoint =
    if (activeSelectedHour > 0) activeWeather?.hourly?.getOrNull(activeSelectedHour) else null
  val activeRadarState = activeCity?.let { uiState.radarByCity[it.id] } ?: RadarLoadState.Loading
  val atmosphere = SkyPopTheme.atmosphere
  val activeCondition =
    activeScrubbedPoint?.condition ?: activeWeather?.condition ?: WeatherCondition.PARTLY_CLOUDY
  val rawActiveIsDay = activeScrubbedPoint?.isDay ?: activeWeather?.isDay ?: true
  val activeIsDay =
    when (uiState.preferences.appearanceMode) {
      ThemeAppearanceMode.AUTO -> rawActiveIsDay
      ThemeAppearanceMode.DAY -> true
      ThemeAppearanceMode.NIGHT -> false
    }
  val activeWindKmh = activeScrubbedPoint?.windSpeedKmh ?: activeWeather?.windSpeedKmh ?: 8.0
  val activeCloudPct = activeScrubbedPoint?.cloudCoverPct ?: activeWeather?.cloudCoverPct ?: 40

  val anySheetOpen =
    showCitySheet ||
      showStudioSheet ||
      showHourlySheet ||
      showRadarSheet ||
      showFeelsLikeSheet ||
      showMoonPhaseSheet

  val modalBackdropBlur by
    animateDpAsState(
      targetValue = if (anySheetOpen) 16.dp else 0.dp,
      animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
      label = "modal_stage_blur",
    )

  Box(modifier = Modifier.fillMaxSize()) {
    GlobalAtmosphericBackground(
      condition = activeCondition,
      isDay = activeIsDay,
      windSpeedKmh = activeWindKmh,
      cloudCoverPct = activeCloudPct,
      atmosphere = atmosphere,
      isPaused = showRadarSheet,
      modifier = Modifier.fillMaxSize().testTag("global_atmospheric_background"),
    )

    Column(
      modifier =
        Modifier.fillMaxSize()
          .then(
            if (modalBackdropBlur > 0.5.dp) {
              Modifier.blur(radius = modalBackdropBlur, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            } else {
              Modifier
            }
          )
          .statusBarsPadding()
          .navigationBarsPadding(),
    ) {
      // Minimalist Full-Screen Top Header matching the reference screenshot:
      // Centered uppercase city name + top-right circular hexagon button
      MinimalFullScreenHeader(
        cityName = activeCity?.name ?: "SELECT CITY",
        scrubbedTimeLabel = activeScrubbedPoint?.hourLabel,
        hapticsEnabled = uiState.preferences.hapticsEnabled,
        onResetLiveTime = {
          activeCity?.let { viewModel.selectScrubberHour(it.id, 0) }
        },
        onOpenCities = {
          viewModel.playPopSoundIfEnabled()
          viewModel.ensureAllCitiesLoaded()
          showCitySheet = true
        },
        onOpenStudio = {
          viewModel.playPopSoundIfEnabled()
          showStudioSheet = true
        },
      )

      HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 0,
        modifier = Modifier.weight(1f).fillMaxWidth(),
      ) { page ->
        val city = cities[page]
        val isActivePage = city.id == activeCity?.id
        LaunchedEffect(isActivePage, city.id) {
          if (isActivePage) {
            viewModel.ensureCityLoaded(city)
          }
        }
        val loadState = uiState.weatherByCity[city.id] ?: CityLoadState.Loading
        val selectedHourIdx = uiState.selectedHourByCity[city.id] ?: 0

        FullScreenWeatherStage(
          city = city,
          isActivePage = isActivePage,
          isOccludedByModal = anySheetOpen,
          loadState = loadState,
          selectedHourIndex = selectedHourIdx,
          cityCount = cities.size,
          currentCityPage = page,
          useFahrenheit = uiState.preferences.useFahrenheit,
          appearanceMode = uiState.preferences.appearanceMode,
          showFeelsLike = showFeelsLikeOnHero,
          hapticsEnabled = uiState.preferences.hapticsEnabled,
          onToggleFeelsLike = {
            viewModel.playPopSoundIfEnabled()
            showFeelsLikeOnHero = !showFeelsLikeOnHero
          },
          onSelectCityPage = { targetPage ->
            scope.launch { pagerState.animateScrollToPage(targetPage) }
          },
          onOpenDetails = {
            viewModel.playPopSoundIfEnabled()
            showHourlySheet = true
          },
          onRetry = { viewModel.loadCity(city, force = true) },
          onBounce = { viewModel.playPopSoundIfEnabled() },
        )
      }
    }

    if (showCitySheet) {
      CityManagerSheet(
        cities = uiState.cities,
        activeCityId = uiState.activeCityId,
        weatherByCity = uiState.weatherByCity,
        useFahrenheit = uiState.preferences.useFahrenheit,
        hapticsEnabled = uiState.preferences.hapticsEnabled,
        searchQuery = uiState.searchQuery,
        searchResults = uiState.searchResults,
        isSearching = uiState.isSearching,
        searchError = uiState.searchError,
        isLocatingGps = uiState.isLocatingGps,
        locationBannerMessage = uiState.locationBannerMessage,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onSelectCity = { id ->
          viewModel.playPopSoundIfEnabled()
          viewModel.selectCity(id)
        },
        onAddCity = { city ->
          viewModel.playPopSoundIfEnabled()
          viewModel.addAndSelectCity(city)
        },
        onRemoveCity = { id ->
          viewModel.playPopSoundIfEnabled()
          viewModel.removeCity(id)
        },
        onReorderCities = { newOrder ->
          viewModel.playTickSoundIfEnabled()
          viewModel.reorderCities(newOrder)
        },
        onUseGpsLocation = {
          viewModel.playPopSoundIfEnabled()
          viewModel.fetchCurrentGpsLocation()
        },
        onDismiss = {
          viewModel.clearLocationBanner()
          showCitySheet = false
        },
      )
    }

    if (showStudioSheet) {
      SettingsStudioSheet(
        preferences = uiState.preferences,
        onOpenHourlyTimeline = { showHourlySheet = true },
        onOpenRadarMap = {
          if (activeCity != null && activeRadarState !is RadarLoadState.Ready) {
            viewModel.loadRadarForCity(
              activeCity,
              activeWeather?.hourly?.firstOrNull()?.isoTime?.take(13),
              force = true,
            )
          }
          showRadarSheet = true
        },
        onOpenFeelsLikeDetails = { showFeelsLikeSheet = true },
        onOpenMoonPhase = { showMoonPhaseSheet = true },
        onSelectSkin = { skin ->
          viewModel.playPopSoundIfEnabled()
          viewModel.setSkin(skin)
        },
        onSelectAppearanceMode = { mode ->
          viewModel.playPopSoundIfEnabled()
          viewModel.setAppearanceMode(mode)
        },
        onToggleFahrenheit = { enabled ->
          viewModel.playPopSoundIfEnabled()
          viewModel.setUseFahrenheit(enabled)
        },
        onToggleMph = { enabled ->
          viewModel.playPopSoundIfEnabled()
          viewModel.setUseMph(enabled)
        },
        onToggleHaptics = { enabled -> viewModel.setHapticsEnabled(enabled) },
        onToggleSound = { enabled -> viewModel.setSoundEnabled(enabled) },
        onDismiss = { showStudioSheet = false },
      )
    }

    if (showHourlySheet && activeCity != null && activeWeather != null) {
      HourlyScrubberModalSheet(
        weather = activeWeather,
        selectedHourIndex = activeSelectedHour,
        useFahrenheit = uiState.preferences.useFahrenheit,
        hapticsEnabled = uiState.preferences.hapticsEnabled,
        onSelectHour = { idx -> viewModel.selectScrubberHour(activeCity.id, idx) },
        onDismiss = { showHourlySheet = false },
      )
    }

    if (showRadarSheet) {
      when (val rState = activeRadarState) {
        is RadarLoadState.Ready -> {
          WeatherRadarFullScreenSheet(
            grid = rState.data,
            selectedLayer = uiState.selectedRadarLayer,
            useMph = uiState.preferences.useMph,
            hapticsEnabled = uiState.preferences.hapticsEnabled,
            onSelectLayer = viewModel::selectRadarLayer,
            onTick = { viewModel.playTickSoundIfEnabled() },
            onDismiss = { showRadarSheet = false },
          )
        }
        else -> {
          RadarStatusModalSheet(
            cityName = activeCity?.name ?: "Region",
            radarState = rState,
            hapticsEnabled = uiState.preferences.hapticsEnabled,
            onRetry = {
              if (activeCity != null) {
                viewModel.loadRadarForCity(
                  activeCity,
                  activeWeather?.hourly?.firstOrNull()?.isoTime?.take(13),
                  force = true,
                )
              }
            },
            onDismiss = { showRadarSheet = false },
          )
        }
      }
    }

    if (showFeelsLikeSheet && activeWeather != null) {
      FeelsLikeDetailsModal(
        weather = activeWeather,
        useFahrenheit = uiState.preferences.useFahrenheit,
        useMph = uiState.preferences.useMph,
        hapticsEnabled = uiState.preferences.hapticsEnabled,
        onCardPop = { viewModel.playPopSoundIfEnabled() },
        onDismiss = { showFeelsLikeSheet = false },
      )
    }

    if (showMoonPhaseSheet && activeWeather != null) {
      MoonPhaseModalSheet(
        cityName = activeWeather.city.name,
        currentMoonPhase = activeWeather.moonPhase,
        onTick = { viewModel.playTickSoundIfEnabled() },
        onDismiss = { showMoonPhaseSheet = false },
      )
    }
  }
}

@Composable
private fun MinimalFullScreenHeader(
  cityName: String,
  scrubbedTimeLabel: String?,
  hapticsEnabled: Boolean,
  onResetLiveTime: () -> Unit,
  onOpenCities: () -> Unit,
  onOpenStudio: () -> Unit,
) {
  val colors = SkyPopTheme.colors
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current

  Box(
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 6.dp),
  ) {
    if (scrubbedTimeLabel != null) {
      Row(
        modifier =
          Modifier.align(Alignment.CenterStart)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(999.dp))
            .background(colors.accent)
            .clickable {
              HapticDetents.engageScrubber(view, haptic, hapticsEnabled)
              onResetLiveTime()
            }
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("header_live_reset_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Refresh,
          contentDescription = "Return to live time",
          tint = colors.onAccent,
          modifier = Modifier.size(13.dp),
        )
        Text(
          text = "LIVE",
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = colors.onAccent,
        )
      }
    }

    // Centered uppercase city name matching "LISBON"
    Column(
      modifier =
        Modifier.align(Alignment.Center)
          .minimumInteractiveComponentSize()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = {
              if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              onOpenCities()
            },
          )
          .padding(horizontal = 16.dp, vertical = 6.dp)
          .testTag("open_cities_button"),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = cityName.uppercase(),
        style =
          TextStyle(
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            letterSpacing = 2.5.sp,
          ),
        color = colors.textPrimary.copy(alpha = 0.88f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (scrubbedTimeLabel != null) {
        Text(
          text = scrubbedTimeLabel.uppercase(),
          style = MaterialTheme.typography.labelSmall,
          fontWeight = FontWeight.Bold,
          color = colors.accent,
        )
      }
    }

    // Top-right frosted glass hexagon button matching tactile glassmorphism aesthetic
    GlassmorphicPanel(
      modifier =
        Modifier.align(Alignment.CenterEnd)
          .minimumInteractiveComponentSize()
          .size(40.dp)
          .testTag("open_studio_button"),
      shape = CircleShape,
      cornerRadius = 20.dp,
      restingLipHeight = 2.dp,
      tintAlpha = if (colors.isDark) 0.72f else 0.80f,
      hapticsEnabled = hapticsEnabled,
      onClick = onOpenStudio,
    ) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(16.dp)) {
          val cx = size.width / 2f
          val cy = size.height / 2f
          val r = size.minDimension * 0.44f
          val path = Path()
          for (i in 0 until 6) {
            val angle = (i * 60.0 - 90.0) * PI / 180.0
            val px = cx + (r * cos(angle)).toFloat()
            val py = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
          }
          path.close()
          drawPath(path = path, color = colors.textSecondary.copy(alpha = 0.85f))
        }
      }
    }
  }
}

@Composable
private fun FullScreenWeatherStage(
  city: SavedCity,
  isActivePage: Boolean,
  isOccludedByModal: Boolean,
  loadState: CityLoadState,
  selectedHourIndex: Int,
  cityCount: Int,
  currentCityPage: Int,
  useFahrenheit: Boolean,
  appearanceMode: ThemeAppearanceMode,
  showFeelsLike: Boolean,
  hapticsEnabled: Boolean,
  onToggleFeelsLike: () -> Unit,
  onSelectCityPage: (Int) -> Unit,
  onOpenDetails: () -> Unit,
  onRetry: () -> Unit,
  onBounce: () -> Unit,
) {
  val colors = SkyPopTheme.colors

  when (loadState) {
    is CityLoadState.Loading -> {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = colors.accent, strokeWidth = 3.dp)
      }
    }

    is CityLoadState.Error -> {
      val cached = loadState.cached
      if (cached != null) {
        FullScreenWeatherBody(
          weather = cached,
          isActivePage = isActivePage,
          isOccludedByModal = isOccludedByModal,
          selectedHourIndex = selectedHourIndex,
          cityCount = cityCount,
          currentCityPage = currentCityPage,
          useFahrenheit = useFahrenheit,
          appearanceMode = appearanceMode,
          showFeelsLike = showFeelsLike,
          hapticsEnabled = hapticsEnabled,
          onToggleFeelsLike = onToggleFeelsLike,
          onSelectCityPage = onSelectCityPage,
          onOpenDetails = onOpenDetails,
          onBounce = onBounce,
        )
      } else {
        Box(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          TactileCard(modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()) {
            Column(
              modifier = Modifier.padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Text(
                text = "Could not load ${city.name}",
                style = MaterialTheme.typography.titleLarge,
                color = colors.textPrimary,
              )
              Text(
                text = loadState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
              )
              TactilePillButton(
                onClick = onRetry,
                containerColor = colors.accent,
                hapticsEnabled = hapticsEnabled,
                modifier = Modifier.testTag("retry_weather_button"),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Retry weather fetch",
                    tint = colors.onAccent,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = "Try Again",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onAccent,
                  )
                }
              }
            }
          }
        }
      }
    }

    is CityLoadState.Success -> {
      FullScreenWeatherBody(
        weather = loadState.data,
        isActivePage = isActivePage,
        isOccludedByModal = isOccludedByModal,
        selectedHourIndex = selectedHourIndex,
        cityCount = cityCount,
        currentCityPage = currentCityPage,
        useFahrenheit = useFahrenheit,
        appearanceMode = appearanceMode,
        showFeelsLike = showFeelsLike,
        hapticsEnabled = hapticsEnabled,
        onToggleFeelsLike = onToggleFeelsLike,
        onSelectCityPage = onSelectCityPage,
        onOpenDetails = onOpenDetails,
        onBounce = onBounce,
      )
    }
  }
}

@Composable
private fun FullScreenWeatherBody(
  weather: CityWeather,
  isActivePage: Boolean,
  isOccludedByModal: Boolean,
  selectedHourIndex: Int,
  cityCount: Int,
  currentCityPage: Int,
  useFahrenheit: Boolean,
  appearanceMode: ThemeAppearanceMode,
  showFeelsLike: Boolean,
  hapticsEnabled: Boolean,
  onToggleFeelsLike: () -> Unit,
  onSelectCityPage: (Int) -> Unit,
  onOpenDetails: () -> Unit,
  onBounce: () -> Unit,
) {
  val colors = SkyPopTheme.colors
  val activeAtmosphere = SkyPopTheme.atmosphere
  val safeHourIndex =
    if (weather.hourly.isNotEmpty()) selectedHourIndex.coerceIn(0, weather.hourly.lastIndex) else 0
  val scrubbedPoint = if (safeHourIndex > 0) weather.hourly.getOrNull(safeHourIndex) else null

  val displayTempC = scrubbedPoint?.tempC ?: weather.currentTempC
  val displayFeelsLike = scrubbedPoint?.feelsLikeResult ?: weather.feelsLikeResult
  val displayCondition = scrubbedPoint?.condition ?: weather.condition
  val rawDisplayIsDay = scrubbedPoint?.isDay ?: weather.isDay
  val displayIsDay =
    when (appearanceMode) {
      ThemeAppearanceMode.AUTO -> rawDisplayIsDay
      ThemeAppearanceMode.DAY -> true
      ThemeAppearanceMode.NIGHT -> false
    }
  val displayWindKmh = scrubbedPoint?.windSpeedKmh ?: weather.windSpeedKmh
  val displayCloudPct = scrubbedPoint?.cloudCoverPct ?: weather.cloudCoverPct
  val displayPhase = scrubbedPoint?.timeOfDayPhase ?: weather.timeOfDayPhase
  val displayMoonPhase =
    remember(scrubbedPoint?.isoTime, weather.utcOffsetSeconds, weather.moonPhase) {
      scrubbedPoint?.let {
        MoonPhaseCalculator.calculateFromIso(it.isoTime, weather.utcOffsetSeconds)
      } ?: weather.moonPhase
    }

  val cityAtmosphere =
    if (isActivePage) {
      activeAtmosphere
    } else {
      remember(
        colors.skin,
        appearanceMode,
        displayPhase,
        displayCondition,
        displayCloudPct,
        displayMoonPhase.isWaxing,
      ) {
        AtmosphereEngine.resolve(
          skin = colors.skin,
          timeOfDay = displayPhase,
          condition = displayCondition,
          cloudCoverPct = displayCloudPct,
          isWaxingMoon = displayMoonPhase.isWaxing,
          appearanceMode = appearanceMode,
        ).lighting
      }
    }

  // Allocate GPU GraphicsLayer backdrop only for the visible active page; skip recording when occluded by modals
  val backdropState = if (isActivePage) rememberDynamicBackdropState() else null
  val sharedParticleSystem = remember { DioramaParticleSimulation() }
  val sensorTilt = rememberAccelerometerTiltState(enabled = isActivePage && !isOccludedByModal)
  val haptic = LocalHapticFeedback.current
  var dragTilt by remember { mutableStateOf(Offset.Zero) }
  var bounceTriggerCount by remember { mutableIntStateOf(0) }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    // Backdrop Capture Layer: full-stage 3D diorama, lower-horizon orbs & kinetic particles
    Box(
      modifier =
        Modifier.fillMaxSize()
          .captureGlassBackdrop(
            state = backdropState,
            enabled = isActivePage && !isOccludedByModal,
          ),
      contentAlignment = Alignment.TopCenter,
    ) {
      WeatherDioramaCanvas(
        condition = displayCondition,
        isDay = displayIsDay,
        windSpeedKmh = displayWindKmh,
        cloudCoverPct = displayCloudPct,
        hapticsEnabled = hapticsEnabled,
        onBounce = onBounce,
        moonPhase = displayMoonPhase,
        atmosphere = cityAtmosphere,
        isStageActive = isActivePage,
        isOccludedByModal = isOccludedByModal,
        isFullStageBackdrop = true,
        handlePointerGestures = false,
        externalBounceTrigger = bounceTriggerCount,
        externalDragTilt = dragTilt,
        externalSensorTilt = sensorTilt,
        particleSystem = sharedParticleSystem,
        modifier = Modifier.widthIn(max = 540.dp).fillMaxSize(),
      )
    }

    // Sharp Foreground HUD Layer: top diorama gesture hitbox, chiseled temp numeral & glass dock
    Column(
      modifier =
        Modifier.widthIn(max = 540.dp)
          .fillMaxSize()
          .padding(horizontal = 18.dp)
          .padding(bottom = 14.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // Dedicated top gesture region matching the upper 3D diorama cluster
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .weight(0.82f)
            .testTag("weather_diorama_stage")
            .pointerInput(hapticsEnabled) {
              detectTapGestures(
                onTap = {
                  bounceTriggerCount++
                  if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  }
                  onBounce()
                }
              )
            }
            .pointerInput(Unit) {
              detectDragGestures(
                onDragEnd = { dragTilt = Offset.Zero },
                onDragCancel = { dragTilt = Offset.Zero },
                onDrag = { _, dragAmount ->
                  dragTilt =
                    Offset(
                      x = (dragTilt.x + dragAmount.x * 0.45f).coerceIn(-48f, 48f),
                      y = (dragTilt.y + dragAmount.y * 0.45f).coerceIn(-36f, 36f),
                    )
                },
              )
            }
      )

      Spacer(modifier = Modifier.height(6.dp))

      // Towering 3D-beveled numeral + bold Title-Case condition label
      SculpturalHeroTemperature(
        tempC = displayTempC,
        feelsLikeResult = displayFeelsLike,
        condition = displayCondition,
        isDay = displayIsDay,
        useFahrenheit = useFahrenheit,
        showFeelsLike = showFeelsLike,
        hapticsEnabled = hapticsEnabled,
        onToggleFeelsLike = onToggleFeelsLike,
        atmosphere = cityAtmosphere,
        sensorTiltX = sensorTilt.tiltX,
        sensorTiltY = sensorTilt.tiltY,
        dragTiltOffset = dragTilt,
        onDragDelta = { dragAmount ->
          dragTilt =
            Offset(
              x = (dragTilt.x + dragAmount.x * 0.45f).coerceIn(-48f, 48f),
              y = (dragTilt.y + dragAmount.y * 0.45f).coerceIn(-36f, 36f),
            )
        },
        onDragReset = { dragTilt = Offset.Zero },
        modifier = Modifier.fillMaxWidth().weight(1.12f),
      )

      Spacer(modifier = Modifier.height(10.dp))

      // Glassmorphic 7-day outlook dock blurring live background diorama content beneath it
      CompactDailyStrip(
        daily = weather.daily,
        useFahrenheit = useFahrenheit,
        cityCount = cityCount,
        currentCityPage = currentCityPage,
        hapticsEnabled = hapticsEnabled,
        onSelectCityPage = onSelectCityPage,
        onOpenDetails = onOpenDetails,
        backdropState = backdropState,
        backdropTickProvider = { sharedParticleSystem.frameVersion },
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HourlyScrubberModalSheet(
  weather: CityWeather,
  selectedHourIndex: Int,
  useFahrenheit: Boolean,
  hapticsEnabled: Boolean,
  onSelectHour: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SkyPopTheme.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val safeIndex =
    if (weather.hourly.isNotEmpty()) selectedHourIndex.coerceIn(0, weather.hourly.lastIndex) else 0
  val activePoint = weather.hourly.getOrNull(safeIndex)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.background.copy(alpha = if (colors.isDark) 0.78f else 0.85f),
    contentColor = colors.textPrimary,
    scrimColor = Color.Black.copy(alpha = 0.14f),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 28.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "HOURLY FORECAST · ${weather.city.name.uppercase()}",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
          )
          Text(
            text =
              if (safeIndex == 0 || activePoint == null) "Right Now"
              else "${activePoint.fullTimeLabel} · ${activePoint.condition.label}",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary,
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("close_hourly_sheet_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close hourly scrubber",
            tint = colors.textSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      CapsuleTimelineBar(
        hourly = weather.hourly,
        selectedIndex = safeIndex,
        todayHighC = weather.todayHighC,
        todayLowC = weather.todayLowC,
        useFahrenheit = useFahrenheit,
        hapticsEnabled = hapticsEnabled,
        onSelectHour = onSelectHour,
      )

      Spacer(modifier = Modifier.height(14.dp))

      HourlyScrubberCard(
        hourly = weather.hourly,
        selectedIndex = safeIndex,
        useFahrenheit = useFahrenheit,
        hapticsEnabled = hapticsEnabled,
        onSelectHour = onSelectHour,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FeelsLikeDetailsModal(
  weather: CityWeather,
  useFahrenheit: Boolean,
  useMph: Boolean,
  hapticsEnabled: Boolean,
  onCardPop: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SkyPopTheme.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.background.copy(alpha = if (colors.isDark) 0.78f else 0.85f),
    contentColor = colors.textPrimary,
    scrimColor = Color.Black.copy(alpha = 0.14f),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 28.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "PERSONALIZED TELEMETRY",
            style = MaterialTheme.typography.labelMedium,
            color = colors.textMuted,
          )
          Text(
            text = "${weather.city.name} Feels Like",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.textPrimary,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close feels like details",
            tint = colors.textSecondary,
          )
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      FeelsLikeBreakdownCard(
        airTempC = weather.currentTempC,
        humidity = weather.humidity,
        windSpeedKmh = weather.windSpeedKmh,
        feelsLikeResult = weather.feelsLikeResult,
        useFahrenheit = useFahrenheit,
        useMph = useMph,
        hapticsEnabled = hapticsEnabled,
        onCardPop = onCardPop,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RadarStatusModalSheet(
  cityName: String,
  radarState: RadarLoadState,
  hapticsEnabled: Boolean,
  onRetry: () -> Unit,
  onDismiss: () -> Unit,
) {
  val colors = SkyPopTheme.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.background.copy(alpha = if (colors.isDark) 0.78f else 0.85f),
    contentColor = colors.textPrimary,
    scrimColor = Color.Black.copy(alpha = 0.14f),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "REGIONAL RADAR · ${cityName.uppercase()}",
          style = MaterialTheme.typography.labelMedium,
          color = colors.textMuted,
        )
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close radar sheet",
            tint = colors.textSecondary,
          )
        }
      }

      if (radarState is RadarLoadState.Error) {
        Text(
          text = radarState.message,
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
        TactilePillButton(
          onClick = onRetry,
          containerColor = colors.accent,
          hapticsEnabled = hapticsEnabled,
        ) {
          Text(
            text = "Reload Radar",
            style = MaterialTheme.typography.titleMedium,
            color = colors.onAccent,
          )
        }
      } else {
        CircularProgressIndicator(color = colors.accent, strokeWidth = 3.dp)
        Text(
          text = "Loading live radar grid...",
          style = MaterialTheme.typography.bodyMedium,
          color = colors.textSecondary,
        )
      }
    }
  }
}
