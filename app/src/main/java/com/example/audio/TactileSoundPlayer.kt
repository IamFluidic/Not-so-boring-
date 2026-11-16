package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates ultra-short procedural tactile mechanical clicks (no external audio assets required)
 * for scrubbing the hourly dial and pressing tactile widgets.
 */
class TactileSoundPlayer {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val sampleRate = 22050
  private val tickSamples: ShortArray = buildWoodClickWaveform(freqHz = 980.0, durationMs = 14)
  private val popSamples: ShortArray = buildWoodClickWaveform(freqHz = 620.0, durationMs = 22)

  @Volatile private var lastTickMs: Long = 0L

  fun playTick() {
    val now = System.currentTimeMillis()
    if (now - lastTickMs < 28L) return
    lastTickMs = now
    playPcm(tickSamples)
  }

  fun playPop() {
    playPcm(popSamples)
  }

  private fun playPcm(samples: ShortArray) {
    scope.launch {
      runCatching {
        val minBuf =
          AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
        val bufferBytes = maxOf(minBuf, samples.size * 2)
        val track =
          AudioTrack.Builder()
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            )
            .setAudioFormat(
              AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            )
            .setBufferSizeInBytes(bufferBytes)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(samples, 0, samples.size)
        track.setVolume(0.28f)
        track.play()
        kotlinx.coroutines.delay(55)
        track.stop()
        track.release()
      }
    }
  }

  private fun buildWoodClickWaveform(freqHz: Double, durationMs: Int): ShortArray {
    val count = (sampleRate * durationMs) / 1000
    val out = ShortArray(count)
    for (i in 0 until count) {
      val t = i.toDouble() / sampleRate
      val envelope = exp(-t * 220.0)
      val wave = sin(2.0 * PI * freqHz * t) * 0.7 + sin(2.0 * PI * (freqHz * 1.65) * t) * 0.3
      out[i] = (wave * envelope * Short.MAX_VALUE * 0.55).toInt().coerceIn(
        Short.MIN_VALUE.toInt(),
        Short.MAX_VALUE.toInt(),
      ).toShort()
    }
    return out
  }
}
