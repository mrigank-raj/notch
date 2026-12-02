package com.mrigank.notch

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout

/**
 * Pill v2 (P52-P57): cartoon eyes + count, top-centre in the status bar, Dynamic Island style. Drawn as
 * TYPE_ACCESSIBILITY_OVERLAY (no overlay permission, L9). Step a: static mood poses; touches still pass through
 * (tap-to-peek arrives in step c).
 */
class PillOverlay(private val service: AccessibilityService) {

    // --- Position and margins: the only values to tune (P57, P59) ---
    private val dp = service.resources.displayMetrics.density
    private val topGap = (3 * dp).toInt()     // pill top edge, from the top of the screen (spec §3)
    private val marginH = (12 * dp).toInt()   // transparent room so the pop isn't clipped
    private val marginBottom = (6 * dp).toInt()

    private val wm = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var shown = false
    private var lastCount = -1
    private var nudging = false

    private val pill = PillView(service)
    private val window = FrameLayout(service).apply {
        setPadding(marginH, topGap, marginH, marginBottom)
        clipChildren = false
        addView(pill, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (PillView.HEIGHT_DP * dp).toInt()))
    }

    private val hideNow = Runnable { if (shown) { wm.removeView(window); shown = false } }

    fun show(count: Int, mood: Mood) {
        handler.removeCallbacks(hideNow)
        if (nudging) pill.eyes.pose = EyePose.rest(mood) else pill.show(count, mood)
        if (!shown) {
            wm.addView(window, params()); shown = true
        } else if (count > lastCount && lastCount >= 0 && !nudging) {
            pop()
        }
        lastCount = count
    }

    /** Limit crossed (P13). Temporary until step d replaces it with the limit-crossed card (P55). Caller vibrates. */
    fun nudge(count: Int, mood: Mood) {
        show(count, mood)
        nudging = true
        pill.count.text = service.getString(R.string.nudge_message, count)
        pop()
        handler.removeCallbacks(endNudge)
        handler.postDelayed(endNudge, LimitRules.NUDGE_MS)
    }

    private val endNudge = Runnable { nudging = false; pill.count.text = lastCount.toString() }

    /** Debounced, so a brief non-reel URL during Chrome page load or a quick settle doesn't make the pill flicker. */
    fun hide() {
        if (shown) { handler.removeCallbacks(hideNow); handler.postDelayed(hideNow, HIDE_DEBOUNCE_MS) }
    }

    fun destroy() { handler.removeCallbacks(hideNow); handler.removeCallbacks(endNudge); hideNow.run() }

    /** Count went up: scale up ~15% and back over ~200 ms (P47, kept by spec §4). */
    private fun pop() {
        pill.animate().cancel()
        pill.pivotY = 0f
        pill.animate().scaleX(POP_SCALE).scaleY(POP_SCALE).setDuration(POP_MS / 2).withEndAction {
            pill.animate().scaleX(1f).scaleY(1f).setDuration(POP_MS / 2)
        }
    }

    private fun params() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        y = 0 // the window's top padding puts the pill 3dp from the top
        if (Build.VERSION.SDK_INT >= 28) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private companion object {
        const val HIDE_DEBOUNCE_MS = 400L
        const val POP_MS = 200L
        const val POP_SCALE = 1.15f
    }
}
