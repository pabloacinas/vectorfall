package com.vectorfall.game.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

class HapticsManager(context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    var enabled: Boolean = true

    fun pulse(durationMs: Long, amplitude: Int) {
        if (!enabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        try {
            val amp = amplitude.coerceIn(1, 255)
            v.vibrate(VibrationEffect.createOneShot(durationMs, amp))
        } catch (_: Throwable) {
            // Gracefully ignore if device restricts vibration
        }
    }

    fun lightTap() = pulse(14L, 70)
    fun dashPulse() = pulse(24L, 120)
    fun hurtPulse() = pulse(65L, 210)
    fun bombPulse() = pulse(110L, 255)
}
