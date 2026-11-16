package com.example.data.repository

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

data class MoonPhaseInfo(
  /** Normalized synodic cycle fraction in [0.0, 1.0): 0.0 = New, 0.25 = First Quarter, 0.5 = Full, 0.75 = Last Quarter */
  val phase: Double,
  /** Illuminated disk percentage 0..100 */
  val illuminationPct: Int,
  /** Lunar age in days within the 29.530588853-day synodic month */
  val ageDays: Double,
  /** Standard astronomical phase name */
  val phaseName: String,
  /** True during waxing half of cycle (right limb lit in Northern Hemisphere) */
  val isWaxing: Boolean,
)

/**
 * Astronomical lunar phase calculator using Jean Meeus' synodic lunation epoch
 * (New Moon 2000-01-06 18:14 UTC, JD 2451550.259722) and mean synodic month (29.530588853 days).
 */
object MoonPhaseCalculator {
  private const val SYNODIC_MONTH_DAYS = 29.530588853
  // 2000-01-06T18:14:00Z in epoch milliseconds
  private const val EPOCH_NEW_MOON_MS = 947182440000L
  private const val MS_PER_DAY = 86_400_000.0

  fun calculateNow(): MoonPhaseInfo = calculate(System.currentTimeMillis())

  fun calculateFromIso(localIsoTime: String, utcOffsetSeconds: Int): MoonPhaseInfo {
    val utcMillis =
      runCatching {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US).apply {
          timeZone = TimeZone.getTimeZone("UTC")
        }
        val parsed = fmt.parse(localIsoTime.take(16))?.time ?: System.currentTimeMillis()
        parsed - (utcOffsetSeconds * 1000L)
      }.getOrDefault(System.currentTimeMillis())

    return calculate(utcMillis)
  }

  fun calculate(utcMillis: Long): MoonPhaseInfo {
    val daysSinceEpoch = (utcMillis - EPOCH_NEW_MOON_MS).toDouble() / MS_PER_DAY
    val rawCycles = daysSinceEpoch / SYNODIC_MONTH_DAYS
    val phase = ((rawCycles % 1.0) + 1.0) % 1.0
    val ageDays = phase * SYNODIC_MONTH_DAYS
    val illumination = ((1.0 - cos(2.0 * PI * phase)) * 0.5).coerceIn(0.0, 1.0)
    val illuminationPct = (illumination * 100.0).roundToInt()

    val phaseName =
      when {
        phase < 0.03 || phase >= 0.97 -> "New Moon"
        phase < 0.22 -> "Waxing Crescent"
        phase < 0.28 -> "First Quarter"
        phase < 0.47 -> "Waxing Gibbous"
        phase < 0.53 -> "Full Moon"
        phase < 0.72 -> "Waning Gibbous"
        phase < 0.78 -> "Last Quarter"
        else -> "Waning Crescent"
      }

    return MoonPhaseInfo(
      phase = phase,
      illuminationPct = illuminationPct,
      ageDays = ageDays,
      phaseName = phaseName,
      isWaxing = phase < 0.5,
    )
  }
}
