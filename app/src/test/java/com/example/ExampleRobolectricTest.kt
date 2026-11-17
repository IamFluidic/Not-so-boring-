package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import android.view.Surface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.OpenMeteoForecastResponse
import com.example.data.model.SavedCity
import com.example.data.model.TimeOfDayPhase
import com.example.data.model.WeatherCondition
import com.example.data.network.OpenMeteoNetwork
import com.squareup.moshi.Types
import com.example.ui.components.AccelerometerTiltMath
import com.example.ui.components.AtmosphericBackdropMath
import com.example.ui.components.BevelProfile
import com.example.ui.components.BeveledNumeralRenderer
import com.example.ui.components.DioramaParticleSimulation
import com.example.ui.components.DioramaStageGeometry
import com.example.ui.components.GlassmorphicSpec
import com.example.ui.components.HeroTemperatureTiltMath
import com.example.ui.theme.WeatherSkin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("SkyPop", appName)
  }

  @Test
  fun `bevel geometry produces chiseled normals and directional shading`() {
    val geometry =
      BeveledNumeralRenderer.buildGeometry(
        text = "31",
        typeface = Typeface.DEFAULT_BOLD,
        maxBoxWidthPx = 420f,
        maxBoxHeightPx = 360f,
      )
    assertNotNull(geometry)
    val geo = geometry!!
    assertTrue("Expected positive render dimensions", geo.renderWidth > 50f && geo.renderHeight > 100f)
    assertTrue("Expected interior height values up to 1.0", geo.heightMap.maxOrNull()!! > 0.9f)
    assertTrue("Expected non-zero bevel normal slopes", geo.ny.any { it < -0.25f } && geo.ny.any { it > 0.25f })

    val bmp = Bitmap.createBitmap(geo.fieldWidth, geo.fieldHeight, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(geo.fieldWidth * geo.fieldHeight)
    BeveledNumeralRenderer.shadeIntoBitmap(
      geometry = geo,
      bitmap = bmp,
      pixelBuffer = pixels,
      topColor = Color(0xFF454240),
      midColor = Color(0xFF393634),
      bottomColor = Color(0xFF2D2B29),
      rimHighlight = Color(0xFF635E5B),
      deepShadow = Color(0xFF131212),
      keyLightX = -0.3f,
      keyLightY = -0.8f,
    )

    val opaqueCount = pixels.count { AndroidColor.alpha(it) == 255 }
    assertTrue("Expected opaque shaded bevel pixels, got $opaqueCount", opaqueCount > 500)
    assertEquals(0, AndroidColor.alpha(pixels[0]))
  }

  @Test
  fun `every skin shades unique numeral geometry without empty output`() {
    val cases =
      listOf(
        WeatherSkin.SUNLIT_CLAY to BevelProfile.CHISELED_PRISM,
        WeatherSkin.MIDNIGHT_ARCADE to BevelProfile.STEPPED_NEON,
        WeatherSkin.MATCHA_MIST to BevelProfile.SOFT_CERAMIC_DOME,
        WeatherSkin.COBALT_STUDIO to BevelProfile.CHISELED_PRISM,
      )

    for ((skin, profile) in cases) {
      val geo =
        BeveledNumeralRenderer.buildGeometry(
          text = "72",
          typeface = Typeface.DEFAULT_BOLD,
          maxBoxWidthPx = 380f,
          maxBoxHeightPx = 320f,
          profile = profile,
        )
      assertNotNull("Expected geometry for $skin", geo)
      val nonNullGeo = geo!!
      val bmp = Bitmap.createBitmap(nonNullGeo.fieldWidth, nonNullGeo.fieldHeight, Bitmap.Config.ARGB_8888)
      val pixels = IntArray(nonNullGeo.fieldWidth * nonNullGeo.fieldHeight)
      BeveledNumeralRenderer.shadeIntoBitmap(
        geometry = nonNullGeo,
        bitmap = bmp,
        pixelBuffer = pixels,
        skin = skin,
        topColor = Color(0xFF454240),
        midColor = Color(0xFF393634),
        bottomColor = Color(0xFF2D2B29),
        rimHighlight = Color(0xFF635E5B),
        deepShadow = Color(0xFF131212),
        accentColor = Color(0xFF38BDF8),
        secondaryAccent = Color(0xFF818CF8),
        keyLightX = -0.3f,
        keyLightY = -0.7f,
      )
      val opaqueCount = pixels.count { AndroidColor.alpha(it) == 255 }
      assertTrue("Expected opaque pixels for $skin, got $opaqueCount", opaqueCount > 500)
    }
  }

  @Test
  fun `accelerometer tilt math maps device roll and orientation accurately`() {
    // Tilting device right produces negative sensor X; lateral screen pull should be positive
    val tiltedRight = AccelerometerTiltMath.mapSample(rawX = -5.5f, rawY = 7.8f, rawZ = 2.0f, displayRotation = Surface.ROTATION_0)
    assertTrue("Expected positive tiltX when tilted right, got ${tiltedRight.tiltX}", tiltedRight.tiltX > 0.45f)

    // Lying flat face-up reduces vertical downward gravity factor compared to upright portrait
    val lyingFlat = AccelerometerTiltMath.mapSample(rawX = 0f, rawY = 0f, rawZ = 9.81f, displayRotation = Surface.ROTATION_0)
    assertTrue("Expected gentler fall factor when flat, got ${lyingFlat.gravityDownFactor}", lyingFlat.gravityDownFactor < 0.35f)

    // Landscape ROTATION_90 remaps sensor Y into screen X
    val landscapeTilt = AccelerometerTiltMath.mapSample(rawX = 7.0f, rawY = 5.0f, rawZ = 4.8f, displayRotation = Surface.ROTATION_90)
    assertTrue("Expected positive tiltX for landscape tilt, got ${landscapeTilt.tiltX}", landscapeTilt.tiltX > 0.4f)

    // Hero temperature numeral tilts and shifts 3D extrusion opposite to device roll
    val heroTiltRight = HeroTemperatureTiltMath.compute(sensorTiltX = 0.65f, sensorTiltY = 0.2f)
    val heroTiltLeft = HeroTemperatureTiltMath.compute(sensorTiltX = -0.65f, sensorTiltY = -0.2f)
    assertTrue("Expected positive rotationZ and rotationY on right tilt", heroTiltRight.rotationZDeg > 3f && heroTiltRight.rotationYDeg > 6f)
    assertTrue("Expected negative rotationZ and rotationY on left tilt", heroTiltLeft.rotationZDeg < -3f && heroTiltLeft.rotationYDeg < -6f)
    assertTrue("Expected extrusion direction X to shift between left and right tilt", heroTiltRight.extrusionDirX < heroTiltLeft.extrusionDirX)
  }

  @Test
  fun `diorama particles steer and change velocity with accelerometer tilt`() {
    val simRight = DioramaParticleSimulation()
    val simLeft = DioramaParticleSimulation()

    repeat(15) {
      simRight.step(
        dtSeconds = 0.016f,
        condition = WeatherCondition.RAIN,
        windSpeedKmh = 10.0,
        tiltX = 0.75f,
        tiltY = 0f,
        gravityDownFactor = 1f,
      )
      simLeft.step(
        dtSeconds = 0.016f,
        condition = WeatherCondition.RAIN,
        windSpeedKmh = 10.0,
        tiltX = -0.75f,
        tiltY = 0f,
        gravityDownFactor = 1f,
      )
    }

    val rainCount = simRight.activeCountFor(WeatherCondition.RAIN)
    val avgVxRight = simRight.particles.take(rainCount).map { it.vx }.average()
    val avgVxLeft = simLeft.particles.take(rainCount).map { it.vx }.average()

    assertTrue("Expected rightward rain velocity on right tilt, got $avgVxRight", avgVxRight > 0.20)
    assertTrue("Expected leftward rain velocity on left tilt, got $avgVxLeft", avgVxLeft < -0.20)
    assertTrue(simRight.frameVersion == 15L)

    // Blowing snow falls slower vertically when holding phone nearly flat
    val snowUpright = DioramaParticleSimulation()
    val snowFlat = DioramaParticleSimulation()
    repeat(12) {
      snowUpright.step(0.016f, WeatherCondition.SNOW, 6.0, 0f, 0f, gravityDownFactor = 1.0f)
      snowFlat.step(0.016f, WeatherCondition.SNOW, 6.0, 0f, 0f, gravityDownFactor = 0.25f)
    }
    val snowCount = snowUpright.activeCountFor(WeatherCondition.SNOW)
    assertTrue(
      "Expected upright snow to fall faster than flat snow",
      snowUpright.particles.take(snowCount).map { it.vy }.average() >
        snowFlat.particles.take(snowCount).map { it.vy }.average(),
    )
  }

  @Test
  fun `glassmorphic spec calibrates readable scrim alpha and aligns backdrop crop`() {
    val lightBlurAlpha = GlassmorphicSpec.resolveTintAlpha(isDark = false, hasLiveBackdropBlur = true)
    val darkBlurAlpha = GlassmorphicSpec.resolveTintAlpha(isDark = true, hasLiveBackdropBlur = true)
    val lightFallbackAlpha = GlassmorphicSpec.resolveTintAlpha(isDark = false, hasLiveBackdropBlur = false)

    // Blurred panels let background diorama glow show while retaining solid readable scrim >= 0.55
    assertTrue("Expected dark blurred alpha >= 0.55f, got $darkBlurAlpha", darkBlurAlpha >= 0.55f)
    assertTrue("Expected light blurred alpha > dark blurred alpha for sun contrast", lightBlurAlpha > darkBlurAlpha)
    assertTrue("Expected fallback scrim to be more opaque than live GPU blur", lightFallbackAlpha > lightBlurAlpha)

    val shift = GlassmorphicSpec.backdropTranslation(
      panelRootOrigin = Offset(24f, 610f),
      hostRootOrigin = Offset(0f, 110f),
    )
    assertEquals(-24f, shift.x, 0.001f)
    assertEquals(-500f, shift.y, 0.001f)
  }

  @Test
  fun `beveled numeral geometry uses bounded field size and lru cache`() {
    BeveledNumeralRenderer.clearCache()
    val first =
      BeveledNumeralRenderer.buildGeometry(
        text = "68",
        typeface = Typeface.DEFAULT_BOLD,
        maxBoxWidthPx = 420f,
        maxBoxHeightPx = 360f,
      )
    val second =
      BeveledNumeralRenderer.buildGeometry(
        text = "68",
        typeface = Typeface.DEFAULT_BOLD,
        maxBoxWidthPx = 420f,
        maxBoxHeightPx = 360f,
      )
    assertNotNull(first)
    assertTrue("Expected cache hit returning identical instance", first === second)
    assertTrue(
      "Expected memory-bounded distance field height <= 156px, got ${first!!.fieldHeight}",
      first.fieldHeight <= 156,
    )

    // Deadband filters stationary accelerometer micro-jitter while preserving deliberate motion
    assertTrue(!AccelerometerTiltMath.exceedsThreshold(0.250f, 0.251f))
    assertTrue(AccelerometerTiltMath.exceedsThreshold(0.250f, 0.265f))
  }

  @Test
  fun `sun and moon bounds fit cleanly above hero temperature region`() {
    val stageWidth = 1080f
    val stageHeight = 1980f
    val metrics =
      DioramaStageGeometry.computeMetrics(
        width = stageWidth,
        height = stageHeight,
        isFullStageBackdrop = true,
      )
    val sunBottomY = metrics.cy + metrics.baseRadius * DioramaStageGeometry.CLEAR_SUN_SCALE
    val moonBottomY = metrics.cy + metrics.baseRadius * DioramaStageGeometry.CLEAR_MOON_SCALE

    // Bottom dock takes ~19% height; remaining 81% gives weight 0.82/(0.82+1.12) = ~34.2% to diorama slot
    val heroRegionTopY = stageHeight * 0.34f
    assertTrue(
      "Expected clear sun bottom ($sunBottomY) above hero temp top ($heroRegionTopY)",
      sunBottomY < heroRegionTopY,
    )
    assertTrue(
      "Expected clear moon bottom ($moonBottomY) above hero temp top ($heroRegionTopY)",
      moonBottomY < heroRegionTopY,
    )
  }

  @Test
  fun `global atmospheric background scales clouds mist and distant lightning envelopes`() {
    val clearOpacity = AtmosphericBackdropMath.cloudLayerOpacity(WeatherCondition.CLEAR, 5)
    val overcastOpacity = AtmosphericBackdropMath.cloudLayerOpacity(WeatherCondition.OVERCAST, 90)
    val stormOpacity = AtmosphericBackdropMath.cloudLayerOpacity(WeatherCondition.THUNDERSTORM, 95)

    assertEquals(0f, clearOpacity, 0.001f)
    assertTrue("Expected overcast clouds > 0.20f, got $overcastOpacity", overcastOpacity > 0.20f)
    assertTrue("Expected thunderstorm clouds >= overcast clouds", stormOpacity >= overcastOpacity)

    assertTrue(
      AtmosphericBackdropMath.cloudDriftSpeedFactor(35.0) >
        AtmosphericBackdropMath.cloudDriftSpeedFactor(4.0)
    )
    assertTrue(
      AtmosphericBackdropMath.mistOpacity(WeatherCondition.FOG, 0.72f) >
        AtmosphericBackdropMath.mistOpacity(WeatherCondition.CLEAR, 0.04f)
    )
    assertEquals(1.0f, AtmosphericBackdropMath.stormPresenceTarget(WeatherCondition.THUNDERSTORM), 0.001f)
    assertEquals(0f, AtmosphericBackdropMath.stormPresenceTarget(WeatherCondition.CLEAR), 0.001f)

    // Distant lightning hits peak around 1.65s, quiets during calm interval 4.0s, and shifts anchor around 6.85s
    val peakA = AtmosphericBackdropMath.lightningFlashEnvelope(1.65f)
    val calmGap = AtmosphericBackdropMath.lightningFlashEnvelope(4.20f)
    val peakB = AtmosphericBackdropMath.lightningFlashEnvelope(6.85f)
    assertTrue("Expected strong flash peak at 1.65s, got $peakA", peakA > 0.90f)
    assertEquals(0f, calmGap, 0.001f)
    assertTrue("Expected second cluster flash at 6.85s, got $peakB", peakB > 0.80f)

    val anchorA = AtmosphericBackdropMath.lightningStrikeAnchor(1.65f)
    val anchorB = AtmosphericBackdropMath.lightningStrikeAnchor(6.85f)
    assertTrue("Expected lightning clusters to shift across sky horizon", anchorA != anchorB)
  }

  @Test
  fun `global atmospheric tint filter maps warm amber for clear sun and cold blue for snow`() {
    val sunnyAmber =
      AtmosphericBackdropMath.conditionTintFilter(
        condition = WeatherCondition.CLEAR,
        isDay = true,
        timeOfDay = TimeOfDayPhase.DAYLIGHT,
      )
    val snowBlue =
      AtmosphericBackdropMath.conditionTintFilter(
        condition = WeatherCondition.SNOW,
        isDay = true,
        timeOfDay = TimeOfDayPhase.DAYLIGHT,
      )
    val stormViolet =
      AtmosphericBackdropMath.conditionTintFilter(
        condition = WeatherCondition.THUNDERSTORM,
        isDay = false,
        timeOfDay = TimeOfDayPhase.NIGHT,
      )

    // Warm amber has dominant red > blue; cold snow blue has dominant blue > red
    assertTrue("Expected sunny tint red > blue, got $sunnyAmber", sunnyAmber.red > sunnyAmber.blue)
    assertTrue("Expected snow tint blue > red, got $snowBlue", snowBlue.blue > snowBlue.red)
    assertTrue("Expected storm night tint blue > red", stormViolet.blue > stormViolet.red)

    // Filter stays subtle across all conditions so foreground legibility and skins are preserved
    assertTrue(sunnyAmber.alpha in 0.05f..0.16f)
    assertTrue(snowBlue.alpha in 0.05f..0.16f)
    assertTrue(stormViolet.alpha in 0.05f..0.16f)
  }

  @Test
  fun `moshi parses forecast dto and round trips saved city without ksp codegen`() {
    val forecastJson =
      """
      {
        "latitude": 35.0116,
        "longitude": 135.7681,
        "utc_offset_seconds": 32400,
        "current": {
          "time": "2026-11-16T09:00",
          "temperature_2m": 12.4,
          "relative_humidity_2m": 62,
          "apparent_temperature": 11.1,
          "cloud_cover": 25,
          "is_day": 1,
          "weather_code": 2,
          "surface_pressure": 1018.2,
          "wind_speed_10m": 9.5,
          "wind_direction_10m": 140,
          "wind_gusts_10m": 16.0
        }
      }
      """.trimIndent()
    val forecast =
      OpenMeteoNetwork.moshi.adapter(OpenMeteoForecastResponse::class.java).fromJson(forecastJson)
    assertNotNull(forecast)
    assertEquals(32400, forecast!!.utcOffsetSeconds)
    assertEquals(12.4, forecast.current!!.temperature2m, 0.001)
    assertEquals(140, forecast.current!!.windDirection10m)

    val listType = Types.newParameterizedType(List::class.java, SavedCity::class.java)
    val cityAdapter = OpenMeteoNetwork.moshi.adapter<List<SavedCity>>(listType)
    val cities =
      listOf(
        SavedCity(
          id = "kyoto",
          name = "Kyoto",
          region = "Kyoto",
          country = "Japan",
          latitude = 35.0116,
          longitude = 135.7681,
          timezone = "Asia/Tokyo",
        )
      )
    val encoded = cityAdapter.toJson(cities)
    val decoded = cityAdapter.fromJson(encoded)
    assertEquals(cities, decoded)
  }
}
