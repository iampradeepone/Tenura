package com.tenura.app.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Three kinds of touch feedback, used consistently:
 * - [tap]: a light tick on Save, switches, chips and chart bars;
 * - [confirm]: a clear "done" when something is saved;
 * - [heavy]: a firmer bump before something that erases, reverses or discards.
 * The phone's own "Touch feedback" setting still decides whether any of these are felt.
 */
class Haptics(private val view: View) {
    fun tap() { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }

    fun confirm() {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.KEYBOARD_TAP)
    }

    fun heavy() {
        view.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { Haptics(view) }
}
