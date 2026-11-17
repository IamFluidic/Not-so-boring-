package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.WeatherSkin
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class BevelProfile {
  CHISELED_PRISM,
  STEPPED_NEON,
  SOFT_CERAMIC_DOME,
}

/**
 * Precomputed 2D Euclidean distance field and 3D surface normals for a rendered numeral string,
 * supporting distinct skin-specific bevel profiles (chiseled prism, stepped neon, ceramic dome).
 */
internal class BevelGeometry(
  val renderPath: Path,
  val renderWidth: Float,
  val renderHeight: Float,
  val fieldWidth: Int,
  val fieldHeight: Int,
  val marginPx: Int,
  val heightMap: FloatArray,
  val nx: FloatArray,
  val ny: FloatArray,
  val nz: FloatArray,
  val visibleMask: BooleanArray,
)

internal object BeveledNumeralRenderer {
  private const val EDT_INF = 1e9f
  private const val REF_TEXT_SIZE = 220f
  private const val MAX_CACHED_GEOMETRIES = 6

  private val geometryCache = LruCache<String, BevelGeometry>(MAX_CACHED_GEOMETRIES)

  fun clearCache() {
    geometryCache.evictAll()
  }

  fun buildGeometry(
    text: String,
    typeface: Typeface,
    maxBoxWidthPx: Float,
    maxBoxHeightPx: Float,
    profile: BevelProfile = BevelProfile.CHISELED_PRISM,
  ): BevelGeometry? {
    if (text.isBlank() || maxBoxWidthPx <= 4f || maxBoxHeightPx <= 4f) return null

    val cacheKey =
      "$text|${profile.ordinal}|${maxBoxWidthPx.roundToInt()}|${maxBoxHeightPx.roundToInt()}|${System.identityHashCode(typeface)}"
    geometryCache.get(cacheKey)?.let { return it }

    val textPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.typeface = typeface
        textSize = REF_TEXT_SIZE
        letterSpacing =
          when (profile) {
            BevelProfile.CHISELED_PRISM -> 0.018f
            BevelProfile.STEPPED_NEON -> -0.02f
            BevelProfile.SOFT_CERAMIC_DOME -> -0.01f
          }
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
      }

    val rawPath = Path()
    textPaint.getTextPath(text, 0, text.length, 0f, 0f, rawPath)
    val rawBounds = RectF()
    rawPath.computeBounds(rawBounds, true)
    if (rawBounds.width() <= 1f || rawBounds.height() <= 1f) return null

    val fitScale =
      minOf(
        (maxBoxWidthPx * 0.90f) / rawBounds.width(),
        (maxBoxHeightPx * 0.90f) / rawBounds.height(),
      )
    val renderWidth = rawBounds.width() * fitScale
    val renderHeight = rawBounds.height() * fitScale

    val renderPath = Path(rawPath)
    val renderMatrix =
      Matrix().apply {
        postTranslate(-rawBounds.left, -rawBounds.top)
        postScale(fitScale, fitScale)
      }
    renderPath.transform(renderMatrix)

    val margin = 2
    // Compact distance-field grid (edges stay vector-clipped via renderPath) cuts array & bitmap RAM ~44%
    val targetFieldH = renderHeight.roundToInt().coerceIn(84, 152)
    val aspect = (renderWidth / renderHeight).coerceIn(0.25f, 3.0f)
    val innerFieldW = (targetFieldH * aspect).roundToInt().coerceIn(32, 224)
    val fieldW = innerFieldW + margin * 2
    val fieldH = targetFieldH + margin * 2

    val fieldScaleX = innerFieldW / rawBounds.width()
    val fieldScaleY = targetFieldH / rawBounds.height()
    val fieldPath = Path(rawPath)
    val fieldMatrix =
      Matrix().apply {
        postTranslate(-rawBounds.left, -rawBounds.top)
        postScale(fieldScaleX, fieldScaleY)
        postTranslate(margin.toFloat(), margin.toFloat())
      }
    fieldPath.transform(fieldMatrix)

    val maskBitmap = Bitmap.createBitmap(fieldW, fieldH, Bitmap.Config.ARGB_8888)
    val maskCanvas = Canvas(maskBitmap)
    maskCanvas.drawColor(AndroidColor.BLACK)
    val maskPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        style = Paint.Style.FILL
      }
    maskCanvas.drawPath(fieldPath, maskPaint)

    val total = fieldW * fieldH
    val maskPixels = IntArray(total)
    maskBitmap.getPixels(maskPixels, 0, fieldW, 0, 0, fieldW, fieldH)
    maskBitmap.recycle()

    val edt = FloatArray(total)
    for (i in 0 until total) {
      val red = (maskPixels[i] ushr 16) and 0xFF
      edt[i] = if (red >= 128) EDT_INF else 0f
    }

    run2dSquaredEdt(edt, fieldW, fieldH)

    val dist = FloatArray(total)
    var maxDist = 0f
    for (i in 0 until total) {
      val d = sqrt(edt[i])
      dist[i] = d
      if (d > maxDist) maxDist = d
    }

    val bevelFraction =
      when (profile) {
        BevelProfile.CHISELED_PRISM -> 0.68f
        BevelProfile.STEPPED_NEON -> 0.52f
        BevelProfile.SOFT_CERAMIC_DOME -> 0.90f
      }
    val bevelRadius = (maxDist * bevelFraction).coerceIn(5f, 42f)
    val heightMap = FloatArray(total)
    for (i in 0 until total) {
      val t = (dist[i] / bevelRadius).coerceIn(0f, 1f)
      heightMap[i] =
        when (profile) {
          BevelProfile.CHISELED_PRISM -> {
            // Double-tiered chiseled prism: steep outer chamfer + sculpted inner crown
            when {
              t <= 0f -> 0f
              t < 0.45f -> (t / 0.45f) * 0.62f
              else -> 0.62f + ((t - 0.45f) / 0.55f) * 0.38f
            }
          }
          BevelProfile.STEPPED_NEON ->
            when {
              t <= 0f -> 0f
              t < 0.32f -> (t / 0.32f) * 0.48f
              t < 0.58f -> 0.48f + ((t - 0.32f) / 0.26f) * 0.28f
              else -> 1f
            }
          BevelProfile.SOFT_CERAMIC_DOME -> sin((t * PI * 0.5)).toFloat()
        }
    }

    val nx = FloatArray(total)
    val ny = FloatArray(total)
    val nz = FloatArray(total)
    val visible = BooleanArray(total)
    val slopeScale =
      when (profile) {
        BevelProfile.CHISELED_PRISM -> 1.88f
        BevelProfile.STEPPED_NEON -> 1.55f
        BevelProfile.SOFT_CERAMIC_DOME -> 1.48f
      }

    for (y in 0 until fieldH) {
      val ym1 = (y - 1).coerceAtLeast(0)
      val yp1 = (y + 1).coerceAtMost(fieldH - 1)
      for (x in 0 until fieldW) {
        val idx = y * fieldW + x
        val hCenter = dist[idx]
        if (hCenter > 0f) {
          visible[idx] = true
          val xm1 = (x - 1).coerceAtLeast(0)
          val xp1 = (x + 1).coerceAtMost(fieldW - 1)
          val gx = (heightMap[y * fieldW + xp1] - heightMap[y * fieldW + xm1]) * 0.5f * bevelRadius
          val gy = (heightMap[yp1 * fieldW + x] - heightMap[ym1 * fieldW + x]) * 0.5f * bevelRadius

          val vx = -gx * slopeScale
          val vy = -gy * slopeScale
          val vz = 1f
          val invLen = 1f / sqrt(vx * vx + vy * vy + vz * vz)
          nx[idx] = vx * invLen
          ny[idx] = vy * invLen
          nz[idx] = vz * invLen
        }
      }
    }

    // 2px exterior color-bleed dilation so bilinear scaling inside clipPath never samples black
    val origVisible = visible.copyOf()
    for (y in 0 until fieldH) {
      for (x in 0 until fieldW) {
        val idx = y * fieldW + x
        if (!origVisible[idx]) {
          var bestDistSq = 99
          var bestIdx = -1
          for (dy in -2..2) {
            val sy = y + dy
            if (sy !in 0 until fieldH) continue
            for (dx in -2..2) {
              val sx = x + dx
              if (sx !in 0 until fieldW) continue
              val sIdx = sy * fieldW + sx
              if (origVisible[sIdx]) {
                val dSq = dx * dx + dy * dy
                if (dSq < bestDistSq) {
                  bestDistSq = dSq
                  bestIdx = sIdx
                }
              }
            }
          }
          if (bestIdx >= 0) {
            visible[idx] = true
            nx[idx] = nx[bestIdx]
            ny[idx] = ny[bestIdx]
            nz[idx] = nz[bestIdx]
          }
        }
      }
    }

    val built =
      BevelGeometry(
        renderPath = renderPath,
        renderWidth = renderWidth,
        renderHeight = renderHeight,
        fieldWidth = fieldW,
        fieldHeight = fieldH,
        marginPx = margin,
        heightMap = heightMap,
        nx = nx,
        ny = ny,
        nz = nz,
        visibleMask = visible,
      )
    geometryCache.put(cacheKey, built)
    return built
  }

  fun shadeIntoBitmap(
    geometry: BevelGeometry,
    bitmap: Bitmap,
    pixelBuffer: IntArray,
    skin: WeatherSkin = WeatherSkin.SUNLIT_CLAY,
    isDark: Boolean = skin.isDark,
    topColor: Color,
    midColor: Color,
    bottomColor: Color,
    rimHighlight: Color,
    deepShadow: Color,
    accentColor: Color = rimHighlight,
    secondaryAccent: Color = rimHighlight,
    keyLightX: Float,
    keyLightY: Float,
  ) {
    if (bitmap.isRecycled) return
    val w = geometry.fieldWidth
    val h = geometry.fieldHeight
    val total = w * h
    if (pixelBuffer.size < total) return

    val rawZ = 0.78f
    val lInv = 1f / sqrt(keyLightX * keyLightX + keyLightY * keyLightY + rawZ * rawZ)
    val lx = keyLightX * lInv
    val ly = keyLightY * lInv
    val lz = rawZ * lInv

    // Halfway vector H = normalize(L + V) with V = (0, 0, 1) for Blinn-Phong specular gleam
    val hxRaw = lx
    val hyRaw = ly
    val hzRaw = lz + 1f
    val hInv = 1f / sqrt(hxRaw * hxRaw + hyRaw * hyRaw + hzRaw * hzRaw)
    val hx = hxRaw * hInv
    val hy = hyRaw * hInv
    val hz = hzRaw * hInv

    val rimOpaque = rimHighlight.copy(alpha = 1f)
    val shadowOpaque = deepShadow.copy(alpha = 1f)
    val accentOpaque = accentColor.copy(alpha = 1f)
    val secondaryOpaque = secondaryAccent.copy(alpha = 1f)
    val innerH = (h - geometry.marginPx * 2).coerceAtLeast(1).toFloat()

    for (y in 0 until h) {
      val yFrac = ((y - geometry.marginPx) / innerH).coerceIn(0f, 1f)
      val basePlateau =
        when (skin) {
          WeatherSkin.SUNLIT_CLAY ->
            if (yFrac < 0.5f) lerp(topColor, midColor, yFrac * 2f)
            else lerp(midColor, bottomColor, (yFrac - 0.5f) * 2f)
          WeatherSkin.MIDNIGHT_ARCADE ->
            if (isDark) lerp(Color(0xFF0E1729), Color(0xFF1A2B45), yFrac)
            else lerp(Color(0xFF132642), Color(0xFF1E3960), yFrac)
          WeatherSkin.MATCHA_MIST ->
            if (isDark) lerp(Color(0xFF1E4431), Color(0xFF0E251A), yFrac)
            else lerp(Color(0xFF2D5E44), Color(0xFF173526), yFrac)
          WeatherSkin.COBALT_STUDIO ->
            if (isDark) lerp(Color(0xFF1B3F8B), Color(0xFF0F255A), yFrac)
            else lerp(Color(0xFF183A82), Color(0xFF0D2354), yFrac)
        }

      val rowStart = y * w
      for (x in 0 until w) {
        val idx = rowStart + x
        if (!geometry.visibleMask[idx]) {
          pixelBuffer[idx] = 0
          continue
        }

        val normX = geometry.nx[idx]
        val normY = geometry.ny[idx]
        val normZ = geometry.nz[idx]
        val hVal = geometry.heightMap[idx]
        val ndotl = normX * lx + normY * ly + normZ * lz
        val ndoth = (normX * hx + normY * hy + normZ * hz).coerceAtLeast(0f)
        val spec2 = ndoth * ndoth
        val spec4 = spec2 * spec2
        val spec16 = spec4 * spec4
        val fresnelEdge = (1f - normZ).coerceIn(0f, 1f)

        val litColor: Color =
          when (skin) {
            WeatherSkin.SUNLIT_CLAY -> {
              val bevelDelta = ndotl - lz
              val zenithFill = -normY * 0.28f
              val slopePresence = abs(normX) + abs(normY)
              val aoDarken = if (slopePresence > 0.04f) (1f - hVal) * 0.19f else 0f
              val innerRidgeBoost =
                if (hVal in 0.52f..0.72f) (1f - abs(hVal - 0.62f) / 0.10f) * 0.16f else 0f

              val rawShade = bevelDelta * 1.45f + zenithFill + innerRidgeBoost - aoDarken
              val baseShaded =
                if (rawShade >= 0f) {
                  lerp(basePlateau, rimOpaque, (rawShade * 0.90f).coerceIn(0f, 0.94f))
                } else {
                  lerp(basePlateau, shadowOpaque, (-rawShade * 1.05f).coerceIn(0f, 0.95f))
                }
              val specBoost = (spec16 * 0.38f + fresnelEdge * (ndotl.coerceAtLeast(0f)) * 0.28f).coerceIn(0f, 0.52f)
              val withSpecular = lerp(baseShaded, lerp(rimOpaque, Color.White, 0.42f), specBoost)
              val hash = ((x * 73856093) xor (y * 19349663)) and 0xFF
              val grain = (hash / 255f - 0.5f) * 0.022f
              Color(
                red = (withSpecular.red + grain).coerceIn(0f, 1f),
                green = (withSpecular.green + grain).coerceIn(0f, 1f),
                blue = (withSpecular.blue + grain).coerceIn(0f, 1f),
                alpha = 1f,
              )
            }

            WeatherSkin.MIDNIGHT_ARCADE -> {
              // Glowing electric-cyan neon bevel frame + crisp horizontal arcade scanlines + inner step
              val isScanline = (y % 4) == 0
              val faceBase =
                if (isScanline) lerp(basePlateau, accentOpaque, 0.12f) else basePlateau
              val stepped =
                when {
                  hVal < 0.20f -> lerp(accentOpaque, Color.White, 0.58f)
                  hVal < 0.48f -> lerp(accentOpaque, secondaryOpaque, ((hVal - 0.20f) / 0.28f).coerceIn(0f, 1f))
                  hVal < 0.72f -> lerp(secondaryOpaque, faceBase, ((hVal - 0.48f) / 0.24f).coerceIn(0f, 1f))
                  else -> {
                    val sheen = ((-normX * lx - normY * ly).coerceAtLeast(0f) * 0.42f + spec16 * 0.35f).coerceIn(0f, 0.55f)
                    lerp(faceBase, secondaryOpaque, sheen)
                  }
                }
              lerp(stepped, Color.White, (spec16 * 0.30f).coerceIn(0f, 0.35f))
            }

            WeatherSkin.MATCHA_MIST -> {
              // Glossy pillowy botanical ceramic dome with warm yuzu-cream specular curve
              val specular = ((ndotl - 0.66f) * 2.8f).coerceIn(0f, 0.82f) + spec16 * 0.35f
              val domeLight = (ndotl * 0.55f + 0.48f).coerceIn(0f, 1f)
              val rimGlow = (fresnelEdge * 0.35f).coerceIn(0f, 0.28f)
              val body =
                lerp(
                  Color(0xFF0D2317),
                  lerp(basePlateau, Color(0xFF8CC2A2), 0.42f + rimGlow),
                  domeLight,
                )
              lerp(body, Color(0xFFF8FDEC), (specular * 0.86f).coerceIn(0f, 0.92f))
            }

            WeatherSkin.COBALT_STUDIO -> {
              // Architectural blueprint grid face + crisp technical chalk-blue bevel line
              val isGridLine = (x % 14 == 0) || (y % 14 == 0)
              val bevelDelta = ndotl - lz
              val faceBase =
                if (isGridLine) lerp(basePlateau, secondaryOpaque, 0.30f) else basePlateau
              val baseCobalt =
                when {
                  hVal < 0.18f -> lerp(secondaryOpaque, Color.White, 0.65f)
                  hVal in 0.56f..0.68f -> lerp(faceBase, secondaryOpaque, 0.48f)
                  bevelDelta > 0.04f -> lerp(faceBase, Color.White, (bevelDelta * 0.72f + spec16 * 0.28f).coerceIn(0f, 0.68f))
                  bevelDelta < -0.04f -> lerp(faceBase, Color(0xFF060E26), (-bevelDelta * 0.90f).coerceIn(0f, 0.82f))
                  else -> faceBase
                }
              lerp(baseCobalt, Color.White, (spec16 * 0.25f).coerceIn(0f, 0.30f))
            }
          }

        pixelBuffer[idx] = litColor.toArgb()
      }
    }

    bitmap.setPixels(pixelBuffer, 0, w, 0, 0, w, h)
  }

  private fun run2dSquaredEdt(grid: FloatArray, width: Int, height: Int) {
    val maxDim = maxOf(width, height)
    val f = FloatArray(maxDim)
    val out = FloatArray(maxDim)
    val v = IntArray(maxDim)
    val z = FloatArray(maxDim + 1)

    // Pass 1: columns
    for (x in 0 until width) {
      for (y in 0 until height) {
        f[y] = grid[y * width + x]
      }
      edt1d(f, height, out, v, z)
      for (y in 0 until height) {
        grid[y * width + x] = out[y]
      }
    }

    // Pass 2: rows
    for (y in 0 until height) {
      val rowOffset = y * width
      for (x in 0 until width) {
        f[x] = grid[rowOffset + x]
      }
      edt1d(f, width, out, v, z)
      for (x in 0 until width) {
        grid[rowOffset + x] = out[x]
      }
    }
  }

  private fun edt1d(
    f: FloatArray,
    n: Int,
    out: FloatArray,
    v: IntArray,
    z: FloatArray,
  ) {
    var k = 0
    v[0] = 0
    z[0] = -1e12f
    z[1] = 1e12f

    for (q in 1 until n) {
      var s: Float
      while (true) {
        val r = v[k]
        s = ((f[q] + q * q) - (f[r] + r * r)) / (2f * q - 2f * r)
        if (s > z[k] || k == 0) break
        k--
      }
      if (s <= z[k] && k == 0) {
        v[0] = q
        z[0] = -1e12f
        z[1] = 1e12f
      } else {
        k++
        v[k] = q
        z[k] = s
        z[k + 1] = 1e12f
      }
    }

    k = 0
    for (q in 0 until n) {
      while (z[k + 1] < q) k++
      val r = v[k]
      val d = (q - r).toFloat()
      out[q] = d * d + f[r]
    }
  }
}
