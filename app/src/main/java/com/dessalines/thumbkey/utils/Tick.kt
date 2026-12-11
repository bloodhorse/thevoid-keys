package com.dessalines.thumbkey.utils

import android.content.Context
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

// the light tick for anything that moves under the thumb (a slice crossed, a character eaten or put back, the
// cursor stepping). View.performHapticFeedback with TEXT_HANDLE_MOVE or SEGMENT_FREQUENT_TICK never reaches the
// motor on his Nothing Phone (1): dumpsys vibrator_manager only ever shows KEYBOARD_TAP from the keyboard. a
// prebaked TICK straight to the vibrator does play, the way thevoid's own ticks do. touch usage, so android's
// touch-haptics switch still rules it.
// the faint one is for a slice crossed: on his motor the prebaked TICK runs as long as the press's CLICK (~134 ms in
// dumpsys), and a diagonal crosses the straight beside it right after the press, so every diagonal read as a double
// press. a few ms at low amplitude is a whisper beside the click (his motor has amplitude control); without amplitude
// control it falls back to the TICK
object Tick {
    const val FAINT_MS = 10L
    const val FAINT_AMP = 70

    private var vibrator: Vibrator? = null
    private val effect by lazy {
        if (Build.VERSION.SDK_INT >= 29) {
            VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK)
        } else {
            VibrationEffect.createOneShot(10, VibrationEffect.DEFAULT_AMPLITUDE)
        }
    }

    private val whisper by lazy { VibrationEffect.createOneShot(FAINT_MS, FAINT_AMP) }

    fun play(
        c: Context,
        faint: Boolean = false,
    ) {
        val v =
            vibrator ?: (
                if (Build.VERSION.SDK_INT >= 31) {
                    c.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            )?.also { vibrator = it } ?: return
        if (!v.hasVibrator()) return
        val effect = if (faint && v.hasAmplitudeControl()) whisper else effect
        if (Build.VERSION.SDK_INT >= 33) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
        } else {
            v.vibrate(effect)
        }
    }
}
