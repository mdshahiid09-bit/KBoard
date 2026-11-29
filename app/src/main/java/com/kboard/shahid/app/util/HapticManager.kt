package com.kboard.shahid.app.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

class HapticManager(context: Context) {

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun vibrateKey(enabled: Boolean, strength: Float, view: View? = null, isLongPress: Boolean = false) {
        if (!enabled || strength <= 0.01f) return
        val v = vibrator
        if (v != null && v.hasVibrator()) {
            try {
                val duration = if (isLongPress) (18 + strength * 24).toLong() else (6 + strength * 18).toLong()
                val amplitude = (strength.coerceIn(0.05f, 1f) * 255).toInt().coerceIn(1, 255)
                if (v.hasAmplitudeControl()) {
                    v.vibrate(VibrationEffect.createOneShot(duration, amplitude))
                } else {
                    v.vibrate(VibrationEffect.createOneShot(duration, VibrationEffect.DEFAULT_AMPLITUDE))
                }
                return
            } catch (_: Exception) {
                // fallback below
            }
        }
        view?.performHapticFeedback(
            if (isLongPress) HapticFeedbackConstants.LONG_PRESS else HapticFeedbackConstants.KEYBOARD_TAP,
            HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING
        )
    }
}
