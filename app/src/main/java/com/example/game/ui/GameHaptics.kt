package com.example.game.ui

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Plays subtle, crisp, non-fatiguing haptic feedback patterns tailored to each game impact type.
 * Uses explicit low-to-medium amplitudes on devices with amplitude control and graceful
 * system haptic constants fallback otherwise.
 */
class GameHapticsController(context: Context) {

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()?.takeIf { runCatching { it.hasVibrator() }.getOrDefault(false) }

    private val hasAmplitudeControl: Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            runCatching { vibrator?.hasAmplitudeControl() == true }.getOrDefault(false)

    private var lastLightSmashMs = 0L
    private var lastLaserMs = 0L
    private var lastSuperMs = 0L

    fun perform(event: GameHapticEvent, view: View) {
        val now = SystemClock.uptimeMillis()
        when (event) {
            GameHapticEvent.LightSmash -> {
                if (now - lastLightSmashMs < 48L) return
                lastLightSmashMs = now
                playOneShotOrFallback(
                    durationMs = 13L,
                    amplitude = 72,
                    view = view,
                    fallbackConstant = HapticFeedbackConstants.CLOCK_TICK
                )
            }
            GameHapticEvent.LaserSmash -> {
                if (now - lastLaserMs < 95L) return
                lastLaserMs = now
                playOneShotOrFallback(
                    durationMs = 9L,
                    amplitude = 56,
                    view = view,
                    fallbackConstant = HapticFeedbackConstants.CLOCK_TICK
                )
            }
            GameHapticEvent.HeavySuperSmash -> {
                if (now - lastSuperMs < 82L) return
                lastSuperMs = now
                playWaveformOrFallback(
                    timings = longArrayOf(0L, 16L, 22L, 13L),
                    amplitudes = intArrayOf(0, 128, 0, 90),
                    view = view,
                    fallbackConstant = HapticFeedbackConstants.VIRTUAL_KEY
                )
            }
            GameHapticEvent.PowerActivate -> {
                playWaveformOrFallback(
                    timings = longArrayOf(0L, 11L, 28L, 15L),
                    amplitudes = intArrayOf(0, 68, 0, 118),
                    view = view,
                    fallbackConstant = HapticFeedbackConstants.VIRTUAL_KEY
                )
            }
            GameHapticEvent.Crash -> {
                playWaveformOrFallback(
                    timings = longArrayOf(0L, 26L, 34L, 20L),
                    amplitudes = intArrayOf(0, 160, 0, 108),
                    view = view,
                    fallbackConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.REJECT
                    } else {
                        HapticFeedbackConstants.LONG_PRESS
                    }
                )
            }
            GameHapticEvent.Victory -> {
                playWaveformOrFallback(
                    timings = longArrayOf(0L, 12L, 42L, 14L, 48L, 22L),
                    amplitudes = intArrayOf(0, 72, 0, 102, 0, 142),
                    view = view,
                    fallbackConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        HapticFeedbackConstants.CONFIRM
                    } else {
                        HapticFeedbackConstants.VIRTUAL_KEY
                    }
                )
            }
        }
    }

    private fun playOneShotOrFallback(
        durationMs: Long,
        amplitude: Int,
        view: View,
        fallbackConstant: Int
    ) {
        val vib = vibrator
        if (vib != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ok = runCatching {
                val amp = if (hasAmplitudeControl) amplitude.coerceIn(1, 255) else VibrationEffect.DEFAULT_AMPLITUDE
                vib.vibrate(VibrationEffect.createOneShot(durationMs, amp))
                true
            }.getOrDefault(false)
            if (ok) return
        }
        view.performHapticFeedback(fallbackConstant)
    }

    private fun playWaveformOrFallback(
        timings: LongArray,
        amplitudes: IntArray,
        view: View,
        fallbackConstant: Int
    ) {
        val vib = vibrator
        if (vib != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ok = runCatching {
                val effect = if (hasAmplitudeControl) {
                    VibrationEffect.createWaveform(timings, amplitudes, -1)
                } else {
                    VibrationEffect.createWaveform(timings, -1)
                }
                vib.vibrate(effect)
                true
            }.getOrDefault(false)
            if (ok) return
        }
        view.performHapticFeedback(fallbackConstant)
    }
}
