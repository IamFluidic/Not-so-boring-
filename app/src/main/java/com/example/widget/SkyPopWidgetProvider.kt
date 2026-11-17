package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.model.CityWeather
import com.example.data.network.OpenMeteoNetwork
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.WeatherRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

abstract class BaseSkyPopWidgetProvider(
  private val defaultStyle: WidgetSizeStyle,
) : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    val pendingResult = goAsync()
    widgetScope.launch {
      try {
        SkyPopWidgetUpdater.updateWidgetsForIds(
          context = context.applicationContext,
          appWidgetManager = appWidgetManager,
          appWidgetIds = appWidgetIds,
          defaultStyle = defaultStyle,
        )
      } finally {
        pendingResult.finish()
      }
    }
  }

  override fun onAppWidgetOptionsChanged(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetId: Int,
    newOptions: Bundle,
  ) {
    val pendingResult = goAsync()
    widgetScope.launch {
      try {
        SkyPopWidgetUpdater.updateWidgetsForIds(
          context = context.applicationContext,
          appWidgetManager = appWidgetManager,
          appWidgetIds = intArrayOf(appWidgetId),
          defaultStyle = defaultStyle,
          optionsOverride = newOptions,
        )
      } finally {
        pendingResult.finish()
      }
    }
  }

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    if (intent.action == ACTION_REFRESH_WIDGET) {
      val pendingResult = goAsync()
      widgetScope.launch {
        try {
          SkyPopWidgetUpdater.refreshAllWidgets(context.applicationContext, forceNetwork = true)
        } finally {
          pendingResult.finish()
        }
      }
    }
  }

  companion object {
    const val ACTION_REFRESH_WIDGET = "com.example.widget.ACTION_REFRESH_WIDGET"
    private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  }
}

/**
 * Compact 2×2 Sculptural Home Screen Widget (resizable up to full Forecast Deck).
 */
class SkyPopCompactWidgetProvider :
  BaseSkyPopWidgetProvider(defaultStyle = WidgetSizeStyle.COMPACT)

/**
 * Wide 4×2 / 4×3 Forecast Deck Home Screen Widget with 3D temperature, witty briefing, and hourly strip.
 */
class SkyPopForecastWidgetProvider :
  BaseSkyPopWidgetProvider(defaultStyle = WidgetSizeStyle.MEDIUM)

object SkyPopWidgetUpdater {
  private val updaterScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  @Volatile private var cachedSnapshotWeather: CityWeather? = null

  /**
   * Called from [com.example.viewmodel.WeatherViewModel] whenever the active city, weather data,
   * units, color skin, or day/night appearance mode changes so all pinned home screen widgets stay
   * immediately in sync.
   */
  fun pushWeatherAndSyncWidgets(context: Context, latestActiveWeather: CityWeather? = null) {
    if (latestActiveWeather != null) {
      cachedSnapshotWeather = latestActiveWeather
    }
    val appContext = context.applicationContext
    updaterScope.launch {
      refreshAllWidgets(appContext, forceNetwork = false)
    }
  }

  /**
   * Requests the Android launcher to pin the Compact (2×2) or Forecast Deck (4×2) widget directly
   * onto the user's home screen (Android 8.0+ / API 26+).
   */
  fun requestPinWidget(context: Context, compactWidget: Boolean): Boolean {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return false
    val appWidgetManager = AppWidgetManager.getInstance(context)
    if (!appWidgetManager.isRequestPinAppWidgetSupported) return false
    val provider =
      ComponentName(
        context,
        if (compactWidget) SkyPopCompactWidgetProvider::class.java
        else SkyPopForecastWidgetProvider::class.java,
      )
    return runCatching {
      appWidgetManager.requestPinAppWidget(provider, null, null)
    }.getOrDefault(false)
  }

  suspend fun refreshAllWidgets(context: Context, forceNetwork: Boolean = false) {
    val appWidgetManager = AppWidgetManager.getInstance(context)
    val compactComponent = ComponentName(context, SkyPopCompactWidgetProvider::class.java)
    val forecastComponent = ComponentName(context, SkyPopForecastWidgetProvider::class.java)

    val compactIds = appWidgetManager.getAppWidgetIds(compactComponent)
    val forecastIds = appWidgetManager.getAppWidgetIds(forecastComponent)
    if (compactIds.isEmpty() && forecastIds.isEmpty()) return

    val (snapshot, prefs) = resolveSnapshot(context, forceNetwork = forceNetwork)

    if (compactIds.isNotEmpty()) {
      renderIdsWithSnapshot(
        context = context,
        appWidgetManager = appWidgetManager,
        appWidgetIds = compactIds,
        defaultStyle = WidgetSizeStyle.COMPACT,
        snapshot = snapshot,
        prefs = prefs,
      )
    }
    if (forecastIds.isNotEmpty()) {
      renderIdsWithSnapshot(
        context = context,
        appWidgetManager = appWidgetManager,
        appWidgetIds = forecastIds,
        defaultStyle = WidgetSizeStyle.MEDIUM,
        snapshot = snapshot,
        prefs = prefs,
      )
    }
  }

  suspend fun updateWidgetsForIds(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
    defaultStyle: WidgetSizeStyle,
    optionsOverride: Bundle? = null,
  ) {
    if (appWidgetIds.isEmpty()) return
    val (snapshot, prefs) = resolveSnapshot(context, forceNetwork = false)
    renderIdsWithSnapshot(
      context = context,
      appWidgetManager = appWidgetManager,
      appWidgetIds = appWidgetIds,
      defaultStyle = defaultStyle,
      snapshot = snapshot,
      prefs = prefs,
      optionsOverride = optionsOverride,
    )
  }

  private suspend fun resolveSnapshot(
    context: Context,
    forceNetwork: Boolean,
  ): Pair<WidgetSnapshot, com.example.data.model.WeatherPreferences> {
    OpenMeteoNetwork.init(context.cacheDir)
    val prefsRepo = UserPreferencesRepository(context)
    val prefs = runCatching { prefsRepo.preferencesFlow.first() }.getOrDefault(
      com.example.data.model.WeatherPreferences()
    )
    val cities =
      runCatching { prefsRepo.savedCitiesFlow.first() }
        .getOrDefault(UserPreferencesRepository.DEFAULT_CITIES)
    val activeId =
      runCatching { prefsRepo.activeCityIdFlow.first() }
        .getOrDefault(cities.first().id)
    val primaryCity = cities.firstOrNull { it.id == activeId } ?: cities.first()

    val inMemory = cachedSnapshotWeather
    val validCached =
      if (!forceNetwork && inMemory != null && inMemory.city.id == primaryCity.id) {
        inMemory
      } else {
        null
      }

    val weather =
      validCached
        ?: runCatching {
          val fetched = WeatherRepository().fetchCityWeather(primaryCity)
          cachedSnapshotWeather = fetched
          fetched
        }.getOrNull()
        ?: inMemory

    val snapshot =
      if (weather != null) {
        WidgetSnapshot.fromCityWeather(weather, prefs)
      } else {
        WidgetSnapshot.fallback(primaryCity, prefs)
      }
    return snapshot to prefs
  }

  private fun renderIdsWithSnapshot(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
    defaultStyle: WidgetSizeStyle,
    snapshot: WidgetSnapshot,
    prefs: com.example.data.model.WeatherPreferences,
    optionsOverride: Bundle? = null,
  ) {
    val density = context.resources.displayMetrics.density.coerceIn(1f, 3.5f)

    val launchIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val launchPendingIntent =
      PendingIntent.getActivity(
        context,
        0,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val refreshIntent =
      Intent(context, SkyPopCompactWidgetProvider::class.java).apply {
        action = BaseSkyPopWidgetProvider.ACTION_REFRESH_WIDGET
      }
    val refreshPendingIntent =
      PendingIntent.getBroadcast(
        context,
        1,
        refreshIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    for (widgetId in appWidgetIds) {
      val opts = optionsOverride ?: appWidgetManager.getAppWidgetOptions(widgetId)
      val minWidthDp =
        opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 }
          ?: when (defaultStyle) {
            WidgetSizeStyle.COMPACT -> 160
            WidgetSizeStyle.MEDIUM -> 280
            WidgetSizeStyle.EXPANDED -> 320
          }
      val minHeightDp =
        opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0).takeIf { it > 0 }
          ?: when (defaultStyle) {
            WidgetSizeStyle.COMPACT -> 150
            WidgetSizeStyle.MEDIUM -> 145
            WidgetSizeStyle.EXPANDED -> 230
          }

      val resolvedStyle =
        if (opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) > 0) {
          SkyPopWidgetRenderer.resolveSizeStyle(minWidthDp, minHeightDp)
        } else {
          defaultStyle
        }

      // Render at crisp display density while staying well under RemoteViews binder limits
      val renderScale = density.coerceAtMost(2.25f)
      val widthPx = (minWidthDp * renderScale).roundToInt().coerceIn(280, 920)
      val heightPx = (minHeightDp * renderScale).roundToInt().coerceIn(240, 760)

      val bitmap =
        SkyPopWidgetRenderer.renderWidgetBitmap(
          context = context,
          snapshot = snapshot,
          preferences = prefs,
          widthPx = widthPx,
          heightPx = heightPx,
          sizeStyle = resolvedStyle,
        )

      val views = RemoteViews(context.packageName, R.layout.widget_skypop_weather)
      views.setImageViewBitmap(R.id.widget_canvas_image, bitmap)
      views.setOnClickPendingIntent(R.id.widget_root_container, launchPendingIntent)
      views.setOnClickPendingIntent(R.id.widget_canvas_image, launchPendingIntent)
      views.setOnClickPendingIntent(R.id.widget_refresh_hit_area, refreshPendingIntent)

      appWidgetManager.updateAppWidget(widgetId, views)
    }
  }
}
