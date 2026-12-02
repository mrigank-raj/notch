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
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView

/**
 * The dynamic-island pill: "▶ count" for today (P3, P46), top-centre in the status bar (P31). Drawn as
 * TYPE_ACCESSIBILITY_OVERLAY, so no "display over other apps" permission (L9). Not touchable: taps go through.
 * Background = state colour (P47): green for now; yellow/red arrive with the limit in M5.
 */
class PillOverlay(private val service: AccessibilityService) {

    private val wm = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val dp = service.resources.displayMetrics.density
    private val pillHeight = (30 * dp).toInt()
    private val popPadH = (10 * dp).toInt() // transparent room around the pill so the 15% pop isn't clipped
    private val popPadV = (3 * dp).toInt()
    private var shown = false
    private var lastCount = -1

    private val pill = TextView(service).apply {
        setTextColor(TEXT)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minWidth = (72 * dp).toInt()
        maxWidth = (120 * dp).toInt() // keeps clear of the clock and status icons (E57)
        maxLines = 1
        setPadding((16 * dp).toInt(), 0, (16 * dp).toInt(), 0)
        background = GradientDrawable().apply {
            setColor(GREEN); cornerRadius = pillHeight / 2f
            setStroke((1 * dp).toInt().coerceAtLeast(1), GREEN_EDGE) // edge stays visible on a light status bar
        }
    }

    private val window = FrameLayout(service).apply {
        setPadding(popPadH, popPadV, popPadH, popPadV)
        addView(pill, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, pillHeight))
    }

    private val hideNow = Runnable { if (shown) { wm.removeView(window); shown = false } }

    fun show(count: Int) {
        handler.removeCallbacks(hideNow)
        pill.text = "$PLAY $count"
        if (!shown) {
            wm.addView(window, params()); shown = true
        } else if (count > lastCount && lastCount >= 0) {
            pop()
        }
        lastCount = count
    }

    /** Debounced, so a brief non-reel URL during Chrome page load or a quick settle doesn't make the pill flicker. */
    fun hide() {
        if (shown) { handler.removeCallbacks(hideNow); handler.postDelayed(hideNow, HIDE_DEBOUNCE_MS) }
    }

    fun destroy() { handler.removeCallbacks(hideNow); hideNow.run() }

    /** Count went up: scale up ~15% and back over ~200 ms (P47). No sound, no vibration. */
    private fun pop() {
        pill.animate().cancel()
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
        y = ((statusBarHeightPx() - pillHeight) / 2 - popPadV).coerceAtLeast(0) // pill centred in the status bar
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
        const val POP_MS = 200L
        const val POP_SCALE = 1.15f
        /** ▶ + text-presentation selector, so Android draws a plain glyph, not a coloured emoji (P46). */
        const val PLAY = "▶︎"
        val GREEN = Color.parseColor("#34C759")      // state colour: under 75% of the limit (P47)
        val GREEN_EDGE = Color.parseColor("#1E8E3E") // thin outline for light status bars
        val TEXT = Color.parseColor("#062B12")       // ~7:1 contrast on GREEN
    }
}
