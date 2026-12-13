package com.purpleglass.music.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

object Haptics {
    /**
     * Triggers a crisp, silent tactile vibration pulse (never emits sound).
     */
    fun tick(context: Context, view: View? = null, strong: Boolean = false) {
        val vibrated = runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }

            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val effectId = if (strong) VibrationEffect.EFFECT_CLICK else VibrationEffect.EFFECT_TICK
                    vibrator.vibrate(VibrationEffect.createPredefined(effectId))
                } else {
                    vibrator.vibrate(
                        VibrationEffect.createOneShot(
                            if (strong) 22L else 14L,
                            if (strong) 150 else 100
                        )
                    )
                }
                true
            } else false
        }.getOrDefault(false)

        if (!vibrated) {
            view?.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
        }
    }
}
