package com.konjed.ray.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/** Small, purposeful vibrations, mapped to Android's built-in haptic patterns. */
class Haptics(private val view: View) {
    private fun play(c: Int) { view.performHapticFeedback(c) }

    /** Any ordinary button press. */
    fun tap() = play(HapticFeedbackConstants.VIRTUAL_KEY)

    /** Picking something from a list, flipping a switch, opening a menu. */
    fun tick() = play(if (Build.VERSION.SDK_INT >= 27) HapticFeedbackConstants.KEYBOARD_TAP else HapticFeedbackConstants.VIRTUAL_KEY)

    /** Something succeeded: connected, check OK, saved, copied. */
    fun success() = play(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS)

    /** Something failed: check failed, invalid input, connection error. */
    fun error() = play(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)

    /** A swipe passed the point where letting go will act. */
    fun threshold() = play(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE else HapticFeedbackConstants.CONTEXT_CLICK)

    /** A heavier action like starting/stopping the VPN or deleting. */
    fun heavy() = play(HapticFeedbackConstants.LONG_PRESS)
}

@Composable
fun rememberHaptics(): Haptics {
    val v = LocalView.current
    return remember(v) { Haptics(v) }
}
