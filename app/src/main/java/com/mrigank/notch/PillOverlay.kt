package com.mrigank.notch

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout

/**
 * Pill v2 (P52-P57): cartoon eyes + count, top-centre in the status bar, Dynamic Island style. Drawn as
 * TYPE_ACCESSIBILITY_OVERLAY (no overlay permission, L9). Step b: mood animations, one frame loop at <= 30 fps that
 * runs only while the pill is shown (E62). Touches still pass through until tap-to-peek (step c).
 */
class PillOverlay(private val service: AccessibilityService) {

    // --- Position and margins: the only values to tune (P57, P59, P63) ---
    private val dp = service.resources.displayMetrics.density
    private val topGap = (6 * dp).toInt()     // transparent room above the pill for the pop and glow; the window sits
                                              // this much above the pill's top edge
    private val marginH = (16 * dp).toInt()   // transparent room: pop (1.15x) + shake (5dp) + glow ring (4dp)
    private val marginBottom = (8 * dp).toInt() // slump (3dp), double take (1.09x), tilt (-3 deg)

    private val wm = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var shown = false
    private var lastCount = -1
    private var nudging = false

    private val pill = PillView(service)
    private val popLayer = FrameLayout(service).apply {   // the count pop scales this; mood motion moves the pill inside it
        clipChildren = false; clipToPadding = false
        addView(pill, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (PillView.HEIGHT_DP * dp).toInt()))
    }
    private val window = FrameLayout(service).apply {
        setPadding(marginH, topGap, marginH, marginBottom)
        clipChildren = false; clipToPadding = false
        addView(popLayer, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    /** The only animation clock: runs while shown, stops on hide (battery, E62). */
    private val frame = object : Runnable {
        override fun run() {
            pill.tick(SystemClock.uptimeMillis())
            handler.postDelayed(this, FRAME_MS)
        }
    }

    init {
        // TEMPORARY (P63): the debug slider moves a visible pill immediately.
        PillTuning.onChange = { handler.post { if (shown) wm.updateViewLayout(window, params()) } }
    }

    private val hideNow = Runnable {
        handler.removeCallbacks(frame)
        if (shown) { wm.removeView(window); shown = false }
    }

    fun show(count: Int, mood: Mood) {
        handler.removeCallbacks(hideNow)
        pill.setMood(mood, SystemClock.uptimeMillis())
        if (!nudging) pill.count.text = count.toString()
        if (!shown) {
            wm.addView(window, params()); shown = true
            handler.removeCallbacks(frame); handler.post(frame)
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
        popLayer.animate().cancel()
        popLayer.pivotX = popLayer.width / 2f; popLayer.pivotY = 0f
        popLayer.animate().scaleX(POP_SCALE).scaleY(POP_SCALE).setDuration(POP_MS / 2).withEndAction {
            popLayer.animate().scaleX(1f).scaleY(1f).setDuration(POP_MS / 2)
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
        // Pill top edge = offset from the top of the screen (TOP_OFFSET_DP, tuned via the debug slider for now, P63).
        y = (PillTuning.offsetDp(service) * dp).toInt() - topGap
        if (Build.VERSION.SDK_INT >= 28) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    companion object {
        /** Pill top edge from the top of the screen. Spec says 3dp; owner is tuning it by eye (P63). */
        const val TOP_OFFSET_DP = 10
        private const val HIDE_DEBOUNCE_MS = 400L
        private const val POP_MS = 200L
        private const val POP_SCALE = 1.15f
        private const val FRAME_MS = 33L // ~30 fps cap (E62)
    }
}
