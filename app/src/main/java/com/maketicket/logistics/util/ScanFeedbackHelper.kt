package com.maketicket.logistics.util

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Proveedor centralizado de vibración háptica y confirmación sonora para el escáner QR.
 */
class ScanFeedbackHelper(private val context: Context) {

    private var toneGenerator: ToneGenerator? = null

    private fun getToneGenerator(): ToneGenerator? {
        if (toneGenerator == null) {
            toneGenerator = runCatching {
                ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
            }.getOrNull()
        }
        return toneGenerator
    }

    @Suppress("DEPRECATION")
    private fun getVibrator(): Vibrator? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    fun playSuccess() {
        runCatching {
            val vibrator = getVibrator()
            if (vibrator?.hasVibrator() == true) {
                vibrator.vibrate(VibrationEffect.createOneShot(90L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
        runCatching {
            getToneGenerator()?.startTone(ToneGenerator.TONE_PROP_BEEP, 130)
        }
    }

    fun playError() {
        runCatching {
            val vibrator = getVibrator()
            if (vibrator?.hasVibrator() == true) {
                val timings = longArrayOf(0L, 110L, 70L, 160L)
                val amplitudes = intArrayOf(0, 220, 0, 255)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            }
        }
        runCatching {
            getToneGenerator()?.startTone(ToneGenerator.TONE_SUP_ERROR, 240)
        }
    }

    fun release() {
        runCatching { toneGenerator?.release() }
        toneGenerator = null
    }
}
