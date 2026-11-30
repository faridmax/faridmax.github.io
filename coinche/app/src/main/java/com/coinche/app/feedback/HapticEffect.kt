package com.coinche.app.feedback

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import kotlinx.coroutines.flow.Flow

/** Joue les retours haptiques émis par le ViewModel (déjà filtrés selon le réglage « Vibrations »). */
@Composable
fun HapticEffect(haptics: Flow<Haptic>) {
    val view = LocalView.current
    LaunchedEffect(haptics, view) {
        haptics.collect { haptic ->
            val constant = when (haptic) {
                Haptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
                Haptic.CONFIRM ->
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM
                    else HapticFeedbackConstants.VIRTUAL_KEY
                Haptic.HEAVY -> HapticFeedbackConstants.LONG_PRESS
            }
            view.performHapticFeedback(constant)
        }
    }
}
