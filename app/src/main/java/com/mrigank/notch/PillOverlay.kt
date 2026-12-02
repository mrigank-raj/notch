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
 * Background = state colour (P47, L16): green / yellow / red against today's limit. Nudge: expands with a message (P13).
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
    private var nudging = false
    private val maxPillWidth = (120 * dp).toInt()
    private val bg = GradientDrawable()

    private val pill = TextView(service).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        minWidth = (72 * dp).toInt()
        maxWidth = maxPillWidth // keeps clear of the clock and status icons (E57); lifted during a nudge
        maxLines = 1
        setPadding((16 * dp).toInt(), 0, (16 * dp).toInt(), 0)
        background = bg.apply { cornerRadius = pillHeight / 2f }
    }

    private val window = FrameLayout(service).apply {
        setPadding(popPadH, popPadV, popPadH, popPadV)
        addView(pill, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, pillHeight))
    }

    private val hideNow = Runnable { if (shown) { wm.removeView(window); shown = false } }

    fun show(count: Int, colour: PillColour) {
        handler.removeCallbacks(hideNow)
        applyColour(colour)
        if (!nudging) pill.text = "$PLAY $count"
        if (!shown) {
            wm.addView(window, params()); shown = true
        } else if (count > lastCount && lastCount >= 0 && !nudging) {
            pop()
        }
        lastCount = count
    }

    /** Limit crossed (P13): expand with the message for 4 s, then back to the count. Caller vibrates. */
    fun nudge(count: Int, colour: PillColour) {
        show(count, colour)
        nudging = true
        pill.maxWidth = Int.MAX_VALUE
        pill.text = service.getString(R.string.nudge_message, count)
        pop()
        handler.removeCallbacks(endNudge)
        handler.postDelayed(endNudge, LimitRules.NUDGE_MS)
    }

    private val endNudge = Runnable {
        nudging = false
        pill.maxWidth = maxPillWidth
        pill.text = "$PLAY $lastCount"
    }

    private fun applyColour(c: PillColour) {
        val (fill, edge, text) = when (c) {
            PillColour.GREEN -> Triple(GREEN, GREEN_EDGE, DARK_TEXT)
            PillColour.YELLOW -> Triple(YELLOW, YELLOW_EDGE, DARK_TEXT)
            PillColour.RED -> Triple(RED, RED_EDGE, Color.WHITE)
        }
        bg.setColor(fill); bg.setStroke((1 * dp).toInt().coerceAtLeast(1), edge); pill.setTextColor(text)
    }

    /** Debounced, so a brief non-reel URL during Chrome page load or a quick settle doesn't make the pill flicker. */
    fun hide() {
        if (shown) { handler.removeCallbacks(hideNow); handler.postDelayed(hideNow, HIDE_DEBOUNCE_MS) }
    }

    fun destroy() { handler.removeCallbacks(hideNow); handler.removeCallbacks(endNudge); hideNow.run() }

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
        // State colours (P47, E59). Outline keeps the edge visible on light status bars.
        val GREEN = Color.parseColor("#34C759"); val GREEN_EDGE = Color.parseColor("#1E8E3E")
        val YELLOW = Color.parseColor("#FFCC00"); val YELLOW_EDGE = Color.parseColor("#B38F00")
        val RED = Color.parseColor("#D93025"); val RED_EDGE = Color.parseColor("#A50E0E")
        val DARK_TEXT = Color.parseColor("#062B12") // ~7:1 on green, ~12:1 on yellow; white on red (~4.6:1)
    }
}
