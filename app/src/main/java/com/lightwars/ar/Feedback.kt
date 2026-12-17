package com.lightwars.ar

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Sons e vibração gerados pelo próprio sistema (sem arquivos de áudio). */
class Feedback(context: Context) {
    private val tone: ToneGenerator? = try {
        ToneGenerator(AudioManager.STREAM_MUSIC, 70)
    } catch (_: RuntimeException) { null }

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun shoot() = tone?.startTone(ToneGenerator.TONE_PROP_BEEP, 60)
    fun hitConfirmed(headshot: Boolean) =
        tone?.startTone(if (headshot) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP2, 120)
    fun flash() = tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 150)
    fun countdown() = tone?.startTone(ToneGenerator.TONE_PROP_PROMPT, 120)

    fun vibrate(ms: Long) {
        vibrator?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
    }

    fun release() = tone?.release()
}
