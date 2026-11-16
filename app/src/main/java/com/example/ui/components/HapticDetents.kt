package com.example.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Physical tactile haptic helpers for mechanical dial, weekly dock, & hourly timeline scrubbing.
 */
object HapticDetents {
  private var lastTickTimeMs = 0L

  fun engageScrubber(view: View, haptics: HapticFeedback, enabled: Boolean) {
    if (!enabled) return
    trigger(
      view = view,
      haptics = haptics,
      viewConstant = HapticFeedbackConstants.CONTEXT_CLICK,
      predefinedEffectId =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.EFFECT_CLICK else -1,
      durationMs = 14L,
      amplitude = 175,
      composeFallback = HapticFeedbackType.TextHandleMove,
    )
  }

  fun hourTick(
    view: View,
    haptics: HapticFeedback,
    enabled: Boolean,
    isMilestone: Boolean,
  ) {
    if (!enabled) return
    val now = System.currentTimeMillis()
    if (!isMilestone && now - lastTickTimeMs < 18L) return
    lastTickTimeMs = now

    val constant =
      when {
        isMilestone && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
          HapticFeedbackConstants.CONFIRM
        isMilestone -> HapticFeedbackConstants.CONTEXT_CLICK
        else -> HapticFeedbackConstants.CLOCK_TICK
      }
    val effectId =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        if (isMilestone) VibrationEffect.EFFECT_HEAVY_CLICK else VibrationEffect.EFFECT_TICK
      } else {
        -1
      }

    trigger(
      view = view,
      haptics = haptics,
      viewConstant = constant,
      predefinedEffectId = effectId,
      durationMs = if (isMilestone) 18L else 9L,
      amplitude = if (isMilestone) 210 else 135,
      composeFallback =
        if (isMilestone) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
    )
  }

  fun releaseScrubber(view: View, haptics: HapticFeedback, enabled: Boolean) {
    if (!enabled) return
    val constant =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        HapticFeedbackConstants.TEXT_HANDLE_MOVE
      } else {
        HapticFeedbackConstants.CLOCK_TICK
      }
    trigger(
      view = view,
      haptics = haptics,
      viewConstant = constant,
      predefinedEffectId =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) VibrationEffect.EFFECT_TICK else -1,
      durationMs = 10L,
      amplitude = 140,
      composeFallback = HapticFeedbackType.TextHandleMove,
    )
  }

  private fun trigger(
    view: View,
    haptics: HapticFeedback,
    viewConstant: Int,
    predefinedEffectId: Int,
    durationMs: Long,
    amplitude: Int,
    composeFallback: HapticFeedbackType,
  ) {
    @Suppress("DEPRECATION")
    val flags = HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING
    val performed = runCatching { view.performHapticFeedback(viewConstant, flags) }.getOrDefault(false)
    if (performed) return

    val vibrated = vibrateDirectly(view.context, predefinedEffectId, durationMs, amplitude)
    if (!vibrated) {
      haptics.performHapticFeedback(composeFallback)
    }
  }

  private fun vibrateDirectly(
    context: Context,
    predefinedEffectId: Int,
    durationMs: Long,
    amplitude: Int,
  ): Boolean {
    return runCatching {
      val vibrator: Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
          @Suppress("DEPRECATION")
          context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
      if (vibrator == null || !vibrator.hasVibrator()) return false

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && predefinedEffectId >= 0) {
        vibrator.vibrate(VibrationEffect.createPredefined(predefinedEffectId))
      } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
      } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(durationMs)
      }
      true
    }.getOrDefault(false)
  }
}
