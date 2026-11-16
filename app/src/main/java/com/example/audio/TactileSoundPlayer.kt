package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Generates ultra-short procedural tactile mechanical clicks (no external audio assets required)
 * for scrubbing the hourly dial and pressing tactile widgets, reusing static AudioTracks to avoid
 * per-tap native audio allocations and leaking threads.
 */
class TactileSoundPlayer {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val sampleRate = 22050
  private val tickSamples: ShortArray = buildWoodClickWaveform(freqHz = 980.0, durationMs = 14)
  private val popSamples: ShortArray = buildWoodClickWaveform(freqHz = 620.0, durationMs = 22)
  private val audioLock = Any()

  private var tickTrack: AudioTrack? = null
  private var popTrack: AudioTrack? = null
  @Volatile private var released: Boolean = false
  @Volatile private var lastTickMs: Long = 0L

  fun playTick() {
    if (released) return
    val now = System.currentTimeMillis()
    if (now - lastTickMs < 32L) return
    lastTickMs = now
    playPooled(isTick = true)
  }

  fun playPop() {
    if (released) return
    playPooled(isTick = false)
  }

  fun release() {
    released = true
    scope.cancel()
    synchronized(audioLock) {
      runCatching {
        tickTrack?.stop()
        tickTrack?.release()
      }
      runCatching {
        popTrack?.stop()
        popTrack?.release()
      }
      tickTrack = null
      popTrack = null
    }
  }

  private fun playPooled(isTick: Boolean) {
    scope.launch {
      if (released) return@launch
      synchronized(audioLock) {
        if (released) return@synchronized
        runCatching {
          val samples = if (isTick) tickSamples else popSamples
          val track =
            (if (isTick) tickTrack else popTrack)?.takeIf {
              it.state == AudioTrack.STATE_INITIALIZED
            }
              ?: createStaticTrack(samples).also { created ->
                if (isTick) tickTrack = created else popTrack = created
              }

          if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
            track.stop()
          }
          track.reloadStaticData()
          track.play()
        }
      }
    }
  }

  private fun createStaticTrack(samples: ShortArray): AudioTrack {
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
    return track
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
