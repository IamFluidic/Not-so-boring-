package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * Physical tactile haptic helpers for mechanical dial & timeline scrubber interactions.
 */
object HapticDetents {
  fun engageScrubber(view: View, haptics: HapticFeedback, enabled: Boolean) {
    if (!enabled) return
    val performed = view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    if (!performed) {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  fun hourTick(
    view: View,
    haptics: HapticFeedback,
    enabled: Boolean,
    isMilestone: Boolean,
  ) {
    if (!enabled) return
    val constant =
      when {
        isMilestone && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R ->
          HapticFeedbackConstants.CONFIRM
        isMilestone -> HapticFeedbackConstants.CONTEXT_CLICK
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
          HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
        else -> HapticFeedbackConstants.CLOCK_TICK
      }
    val performed = view.performHapticFeedback(constant)
    if (!performed) {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }

  fun releaseScrubber(view: View, haptics: HapticFeedback, enabled: Boolean) {
    if (!enabled) return
    val constant =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        HapticFeedbackConstants.TEXT_HANDLE_MOVE
      } else {
        HapticFeedbackConstants.CLOCK_TICK
      }
    val performed = view.performHapticFeedback(constant)
    if (!performed) {
      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
  }
}
