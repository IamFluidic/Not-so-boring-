package com.example.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.abs

/**
 * Pure math utilities for remapping Android accelerometer samples to screen-space tilt forces
 * and applying an exponential low-pass filter to eliminate high-frequency hand jitter.
 */
object AccelerometerTiltMath {
  private const val GRAVITY_EARTH = 9.81f
  private const val FILTER_ALPHA = 0.22f
  internal const val SNAPSHOT_WRITE_EPSILON = 0.004f

  data class TiltSample(
    val tiltX: Float,
    val tiltY: Float,
    val gravityDownFactor: Float,
  )

  fun remapToDisplayAxes(
    rawX: Float,
    rawY: Float,
    displayRotation: Int,
  ): Pair<Float, Float> {
    return when (displayRotation) {
      Surface.ROTATION_90 -> -rawY to rawX
      Surface.ROTATION_180 -> -rawX to -rawY
      Surface.ROTATION_270 -> rawY to -rawX
      else -> rawX to rawY
    }
  }

  /**
   * Maps screen-aligned accelerometer gravity values (in m/s^2) to normalized physics forces:
   * - [TiltSample.tiltX]: lateral roll in [-1f, 1f] (+ is tilted right, pulling particles rightward)
   * - [TiltSample.tiltY]: pitch delta relative to a natural ~45° viewing posture in [-1f, 1f]
   * - [TiltSample.gravityDownFactor]: downward gravity multiplier in [0.24f, 1.15f]
   */
  fun mapSample(
    rawX: Float,
    rawY: Float,
    rawZ: Float,
    displayRotation: Int,
  ): TiltSample {
    val (sx, sy) = remapToDisplayAxes(rawX, rawY, displayRotation)
    // Sensor +X points right and measures normal force (-gravityX), so tilting right makes sx < 0.
    // Negating sx makes tiltX > 0 pull particles physically toward the right (downhill) edge.
    val rawTiltX = (-sx / GRAVITY_EARTH).coerceIn(-1f, 1f)
    // Resting hand-held pitch around 45° has rawZ ~ 4.8 m/s^2; deviations push particles forward/back.
    val rawTiltY = ((rawZ - 4.8f) / GRAVITY_EARTH).coerceIn(-1f, 1f)
    val downFactor = (abs(sy) / GRAVITY_EARTH).coerceIn(0.24f, 1.15f)
    return TiltSample(
      tiltX = if (abs(rawTiltX) < 0.025f) 0f else rawTiltX,
      tiltY = if (abs(rawTiltY) < 0.03f) 0f else rawTiltY,
      gravityDownFactor = downFactor,
    )
  }

  fun lowPass(previous: Float, target: Float, alpha: Float = FILTER_ALPHA): Float {
    return previous + alpha * (target - previous)
  }

  fun exceedsThreshold(current: Float, next: Float, epsilon: Float = SNAPSHOT_WRITE_EPSILON): Boolean {
    return abs(next - current) >= epsilon
  }
}

@Stable
class AccelerometerTiltState {
  var tiltX by mutableFloatStateOf(0f)
    internal set
  var tiltY by mutableFloatStateOf(0f)
    internal set
  var gravityDownFactor by mutableFloatStateOf(1f)
    internal set
  var isSensorAvailable by mutableStateOf(false)
    internal set
}

@Composable
fun rememberAccelerometerTiltState(enabled: Boolean = true): AccelerometerTiltState {
  val context = LocalContext.current
  val configuration: Configuration = LocalConfiguration.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val state = remember { AccelerometerTiltState() }

  val sensorManager = remember(context) {
    context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
  }
  val accelerometer = remember(sensorManager) {
    sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
  }
  val cachedDisplayRotation = remember(context, configuration.orientation) {
    resolveDisplayRotation(context)
  }

  state.isSensorAvailable = accelerometer != null

  DisposableEffect(enabled, lifecycleOwner, sensorManager, accelerometer, cachedDisplayRotation) {
    if (!enabled || sensorManager == null || accelerometer == null) {
      state.tiltX = 0f
      state.tiltY = 0f
      state.gravityDownFactor = 1f
      return@DisposableEffect onDispose {}
    }

    var registered = false

    val listener =
      object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
          if (event.values.size < 3) return
          val sample =
            AccelerometerTiltMath.mapSample(
              rawX = event.values[0],
              rawY = event.values[1],
              rawZ = event.values[2],
              displayRotation = cachedDisplayRotation,
            )
          val nextX = AccelerometerTiltMath.lowPass(state.tiltX, sample.tiltX)
          val nextY = AccelerometerTiltMath.lowPass(state.tiltY, sample.tiltY)
          val nextDown = AccelerometerTiltMath.lowPass(state.gravityDownFactor, sample.gravityDownFactor)

          if (AccelerometerTiltMath.exceedsThreshold(state.tiltX, nextX)) {
            state.tiltX = nextX
          }
          if (AccelerometerTiltMath.exceedsThreshold(state.tiltY, nextY)) {
            state.tiltY = nextY
          }
          if (AccelerometerTiltMath.exceedsThreshold(state.gravityDownFactor, nextDown)) {
            state.gravityDownFactor = nextDown
          }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
      }

    fun registerIfNeeded() {
      if (!registered) {
        // SENSOR_DELAY_GAME (~50Hz) + 16ms FIFO batching delivers 60fps-smooth tilt response
        registered =
          sensorManager.registerListener(
            listener,
            accelerometer,
            SensorManager.SENSOR_DELAY_GAME,
            16_000,
          )
      }
    }

    fun unregisterIfNeeded() {
      if (registered) {
        sensorManager.unregisterListener(listener)
        registered = false
      }
    }

    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> registerIfNeeded()
        Lifecycle.Event.ON_PAUSE -> unregisterIfNeeded()
        else -> Unit
      }
    }

    if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
      registerIfNeeded()
    }
    lifecycleOwner.lifecycle.addObserver(observer)

    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
      unregisterIfNeeded()
    }
  }

  return state
}

@Suppress("DEPRECATION")
private fun resolveDisplayRotation(context: Context): Int {
  return try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      context.display?.rotation ?: Surface.ROTATION_0
    } else {
      val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
      wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
    }
  } catch (_: UnsupportedOperationException) {
    Surface.ROTATION_0
  }
}
