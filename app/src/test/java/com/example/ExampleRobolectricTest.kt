package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.BeveledNumeralRenderer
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
}
