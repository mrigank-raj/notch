package com.mrigank.notch

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View

/**
 * Every haptic in Notch, in one place to tune (P81). Rule: haptics only confirm a user action or mark a key moment;
 * never on each counted reel, scrolling, ordinary buttons, or cards and banners appearing.
 * Single taps use the system's haptic constants through View.performHapticFeedback, which follows the phone's
 * touch-feedback setting. The two patterns (double-tap success, heavy thud) use the vibrator and check that setting
 * themselves. The limit-crossed "thud-thud" is an alert (P13), not touch feedback: it ignores the touch-feedback setting
 * but plays as a notification vibration, so silent mode and Do Not Disturb mute it (P82).
 */
object Haptics {
    // --- single taps (system constants) ---
    /** Light tick: a dial step, a chart day selected, the raise wait ending. */
    fun tick(v: View) = v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    /** Soft click: switches (7/30, Reels/Time), saving a raise, tap-to-peek opening. */
    fun click(v: View) = v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
    /** Positive confirmation: lowering the limit, "Lock it in". */
    fun confirm(v: View) = v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)
    /** Firmer step on the dial (multiples of 50). */
    fun firm(v: View) = v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 27) HapticFeedbackConstants.KEYBOARD_PRESS else HapticFeedbackConstants.VIRTUAL_KEY)
    /** Distinct bump: the dial hits its min or max. */
    fun edge(v: View) = v.performHapticFeedback(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)
    /** Very faint tick when the pill's mood changes; switch off with DetectionConfig.HAPTIC_MOOD_TICK. */
    fun moodTick(v: View) { if (DetectionConfig.HAPTIC_MOOD_TICK) v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }

    // --- patterns (vibrator) ---
    /** Short double-tap success: the pill was detected and "There you are." appears. */
    fun success(c: Context) { if (touchFeedbackOn(c)) play(c, Pattern.SUCCESS) }
    /** One heavy thud: a today-only raise was applied. */
    fun thud(c: Context) { if (touchFeedbackOn(c)) play(c, Pattern.THUD) }
    /**
     * Limit crossed (P13, replaces the 300 ms buzz): a short "thud-thud". Not gated by touch feedback, but muted in
     * silent mode and Do Not Disturb (P82): checked here, and tagged as a notification vibration so the system agrees.
     */
    fun limitCrossed(c: Context) {
        val ringer = c.getSystemService(android.media.AudioManager::class.java).ringerMode
        val dnd = c.getSystemService(android.app.NotificationManager::class.java).currentInterruptionFilter
        if (ringer == android.media.AudioManager.RINGER_MODE_SILENT) return
        if (dnd != android.app.NotificationManager.INTERRUPTION_FILTER_ALL && dnd != android.app.NotificationManager.INTERRUPTION_FILTER_UNKNOWN) return
        play(c, Pattern.THUD_THUD, alert = true)
    }

    private enum class Pattern { SUCCESS, THUD, THUD_THUD }

    private fun touchFeedbackOn(c: Context) =
        Settings.System.getInt(c.contentResolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, 1) != 0

    private fun vibrator(c: Context): Vibrator =
        if (Build.VERSION.SDK_INT >= 31) c.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") c.getSystemService(Vibrator::class.java)

    /** Rich primitives where the phone supports them (Android 11+), else a short waveform with the same rhythm. */
    private fun play(c: Context, p: Pattern, alert: Boolean = false) {
        val v = vibrator(c)
        if (!v.hasVibrator()) return
        fun go(e: VibrationEffect) = when {
            !alert -> v.vibrate(e)
            Build.VERSION.SDK_INT >= 33 -> v.vibrate(e, android.os.VibrationAttributes.createForUsage(android.os.VibrationAttributes.USAGE_NOTIFICATION))
            else -> @Suppress("DEPRECATION") v.vibrate(e, android.media.AudioAttributes.Builder()
                .setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_EVENT).build())
        }
        if (Build.VERSION.SDK_INT >= 31) {
            val heavy = VibrationEffect.Composition.PRIMITIVE_THUD
            val light = VibrationEffect.Composition.PRIMITIVE_CLICK
            val need = if (p == Pattern.SUCCESS) intArrayOf(light) else intArrayOf(heavy)
            if (v.areAllPrimitivesSupported(*need)) {
                val comp = VibrationEffect.startComposition()
                when (p) {
                    Pattern.SUCCESS -> comp.addPrimitive(light, .6f).addPrimitive(light, 1f, 90)
                    Pattern.THUD -> comp.addPrimitive(heavy, 1f)
                    Pattern.THUD_THUD -> comp.addPrimitive(heavy, 1f).addPrimitive(heavy, 1f, 120)
                }
                go(comp.compose()); return
            }
        }
        go(when (p) {
            Pattern.SUCCESS -> VibrationEffect.createWaveform(longArrayOf(0, 18, 90, 24), intArrayOf(0, 140, 0, 220), -1)
            Pattern.THUD -> VibrationEffect.createOneShot(45, 255)
            Pattern.THUD_THUD -> VibrationEffect.createWaveform(longArrayOf(0, 45, 110, 45), intArrayOf(0, 255, 0, 255), -1)
        })
    }
}
