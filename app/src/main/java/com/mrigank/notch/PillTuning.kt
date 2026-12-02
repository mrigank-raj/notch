package com.mrigank.notch

import android.content.Context

/**
 * TEMPORARY (P63): the debug screen's "Pill offset" slider. Lets the owner tune the pill's distance from the top of
 * the screen by eye; the chosen value then goes into [PillOverlay.TOP_OFFSET_DP] and this file is deleted
 * (release checklist).
 */
object PillTuning {
    const val MAX_DP = 40
    private const val KEY = "pill_offset_dp"

    /** Called when the slider moves, so a visible pill moves immediately. Same process: a plain callback is enough. */
    @Volatile var onChange: (() -> Unit)? = null

    fun offsetDp(context: Context): Int =
        prefs(context).getInt(KEY, PillOverlay.TOP_OFFSET_DP)

    fun setOffsetDp(context: Context, dp: Int) {
        prefs(context).edit().putInt(KEY, dp.coerceIn(0, MAX_DP)).apply()
        onChange?.invoke()
    }

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("notch_debug", Context.MODE_PRIVATE)
}
