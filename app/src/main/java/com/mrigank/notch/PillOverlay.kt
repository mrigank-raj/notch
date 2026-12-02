package com.mrigank.notch

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.TextView

/**
 * The dynamic-island pill: today's total (P3), top-centre in the status bar (P31). Drawn as
 * TYPE_ACCESSIBILITY_OVERLAY, so no "display over other apps" permission (L9). Not touchable: taps go through.
 * Colours and the nudge come in M5; for now it is a black pill with a white number.
 */
class PillOverlay(private val service: AccessibilityService) {

    private val wm = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val dp = service.resources.displayMetrics.density
    private val heightPx = (28 * dp).toInt()
    private var shown = false

    private val view = TextView(service).apply {
        setTextColor(Color.WHITE)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minWidth = (64 * dp).toInt()
        setPadding((14 * dp).toInt(), 0, (14 * dp).toInt(), 0)
        background = GradientDrawable().apply { setColor(Color.BLACK); cornerRadius = heightPx / 2f }
    }

    private val hideNow = Runnable { if (shown) { wm.removeView(view); shown = false } }

    fun show(count: Int) {
        handler.removeCallbacks(hideNow)
        view.text = "$PLAY $count"
        if (!shown) { wm.addView(view, params()); shown = true }
    }

    /** Debounced, so a brief non-reel URL during Chrome page load or a quick settle doesn't make the pill flicker. */
    fun hide() {
        if (shown) { handler.removeCallbacks(hideNow); handler.postDelayed(hideNow, HIDE_DEBOUNCE_MS) }
    }

    fun destroy() { handler.removeCallbacks(hideNow); hideNow.run() }

    private fun params() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, heightPx,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        y = ((statusBarHeightPx() - heightPx) / 2).coerceAtLeast(0) // vertically centred in the status bar
        if (Build.VERSION.SDK_INT >= 28) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun statusBarHeightPx(): Int =
        if (Build.VERSION.SDK_INT >= 30) {
            wm.maximumWindowMetrics.windowInsets.getInsets(WindowInsets.Type.statusBars()).top
        } else {
            // ponytail: framework dimen lookup for API < 30; 24dp default if it's missing.
            service.resources.getIdentifier("status_bar_height", "dimen", "android")
                .takeIf { it != 0 }?.let(service.resources::getDimensionPixelSize) ?: (24 * dp).toInt()
        }

    private companion object {
        const val HIDE_DEBOUNCE_MS = 400L
        /** ▶ + text-presentation selector, so Android draws a plain glyph, not a coloured emoji (P46). */
        const val PLAY = "▶︎"
    }
}
