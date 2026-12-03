package com.mrigank.notch

import android.accessibilityservice.AccessibilityService
import android.animation.ValueAnimator
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout

/**
 * Pill v2 (P52-P57): cartoon eyes + count, top-centre, Dynamic Island style. Drawn as TYPE_ACCESSIBILITY_OVERLAY
 * (no overlay permission, L9). Mood animations run in one frame loop at <= 30 fps, only while shown (E62).
 * Step c: the pill's own bounds take taps (P56) and open the peek card for 1.5 s (spec §5); everything outside the
 * window still passes through (FLAG_NOT_TOUCH_MODAL). The transparent margin also catches touches (P59).
 */
class PillOverlay(private val service: AccessibilityService, private val minutesToday: () -> Int) {

    // --- Margins (P59). Position comes from the caller: content top + per-surface gap (P64, DetectionConfig) ---
    private val dp = service.resources.displayMetrics.density
    private val topGap = (6 * dp).toInt()     // transparent room above the pill for the pop and glow; the window sits
                                              // this much above the pill's top edge
    private val marginH = (16 * dp).toInt()   // transparent room: pop (1.15x) + shake (5dp) + glow ring (4dp)
    private val marginBottom = (8 * dp).toInt() // slump (3dp), double take (1.09x), tilt (-3 deg)
    private val cardWidth = minOf((300 * dp).toInt(), screenWidthPx() - (24 * dp).toInt() - 2 * marginH) // spec §5

    private val wm = service.getSystemService(WindowManager::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private var shown = false
    private var lastCount = -1
    private var lastMood: Mood? = null
    private var lastLimit = LimitRules.DEFAULT
    private var nudging = false
    private var expanded = false
    private var expandAnim: ValueAnimator? = null
    private var pillTopPx = 0
    private var animating = false // the frame loop is running

    private val pill = PillView(service).apply { setOnClickListener { peek() } }
    private val card = PeekCard(service).apply { visibility = View.GONE; setOnClickListener { peek() } }
    private val popLayer = FrameLayout(service).apply {   // pop and expand scale this; mood motion moves the content
        clipChildren = false; clipToPadding = false
        addView(pill, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (PillView.HEIGHT_DP * dp).toInt()))
        addView(card, FrameLayout.LayoutParams(cardWidth, ViewGroup.LayoutParams.WRAP_CONTENT))
    }
    private val window = FrameLayout(service).apply {
        setPadding(marginH, topGap, marginH, marginBottom)
        clipChildren = false; clipToPadding = false
        addView(popLayer, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    /** The only animation clock: runs while shown, stops on hide (battery, E62). */
    private val frame = object : Runnable {
        override fun run() {
            val now = SystemClock.uptimeMillis()
            if (expanded) card.tick(now) else pill.tick(now)
            handler.postDelayed(this, FRAME_MS)
        }
    }

    /**
     * System "Remove animations" sets the animator duration scale to 0: static poses, no loops, no pop, instant cards
     * (spec §8, P60, P67). Read from the setting itself: ValueAnimator.areAnimatorsEnabled() didn't update in this
     * service process when the setting changed (E71).
     */
    private fun reducedMotion() =
        android.provider.Settings.Global.getFloat(service.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    /** Start or stop the frame loop to match the current motion setting; re-read on every update. */
    private fun syncMotion() {
        if (reducedMotion()) {
            if (animating) { handler.removeCallbacks(frame); animating = false }
            pill.showStatic(); card.showStatic()
        } else if (!animating) {
            animating = true; handler.removeCallbacks(frame); handler.post(frame)
        }
    }

    private val hideNow = Runnable {
        handler.removeCallbacks(frame); animating = false
        handler.removeCallbacks(endNudge); nudging = false
        collapseNow()
        if (shown) { wm.removeView(window); shown = false }
    }

    /** [topPx]: where the pill's top edge goes on screen (content top + gap, P64). */
    fun show(count: Int, limit: Int, topPx: Int) {
        handler.removeCallbacks(hideNow)
        val moved = topPx != pillTopPx
        pillTopPx = topPx
        val mood = moodFor(count, limit)
        val now = SystemClock.uptimeMillis()
        if (shown && lastMood != null && mood != lastMood) Haptics.moodTick(pill) // very faint (P81; DetectionConfig.HAPTIC_MOOD_TICK)
        lastMood = mood
        pill.setMood(mood, now)
        if (!nudging) card.setMood(mood, now) // the limit-crossed card keeps its Eye-roll eyes
        pill.count.text = count.toString()
        pill.contentDescription = "Notch: $count reels today. Tap to see details." // spec §8
        if (expanded && !nudging) card.bind(count, limit, minutesToday())
        val wasShown = shown
        if (!shown) {
            wm.addView(window, params()); shown = true
        } else if (moved) {
            wm.updateViewLayout(window, params())
        }
        syncMotion()
        if (wasShown && count > lastCount && lastCount >= 0 && !nudging && !expanded) {
            pop()
        }
        lastCount = count; lastLimit = limit
    }

    /**
     * Limit crossed (spec §6, P55): the card opens by itself for 4 s with a 2dp white border, Eye-roll eyes,
     * "{count}. You said {limit}." / "Wow." and a full bar. The caller vibrates once (300 ms). Taps don't change it.
     */
    fun nudge(count: Int, limit: Int) {
        collapseNow()
        show(count, limit, pillTopPx)
        nudging = true
        expanded = true
        card.bindLimitCrossed(count, limit, minutesToday())
        card.setMood(Mood.EYE_ROLL, SystemClock.uptimeMillis())
        if (reducedMotion()) card.showStatic() else card.tick(SystemClock.uptimeMillis())
        pill.visibility = View.GONE; card.visibility = View.VISIBLE
        springOpen()
        handler.removeCallbacks(endNudge)
        handler.postDelayed(endNudge, LimitRules.NUDGE_MS)
    }

    private val endNudge = Runnable {
        nudging = false
        collapseNow()
        card.setMood(moodFor(lastCount, lastLimit), SystemClock.uptimeMillis())
    }

    /** Tap to peek (spec §5): spring open, stay 1.5 s; tapping again while open restarts the 1.5 s. */
    private fun peek() {
        if (nudging || lastCount < 0) return
        handler.removeCallbacks(collapse)
        if (!expanded) {
            expanded = true
            Haptics.click(pill) // tap-to-peek opens (P81)
            card.bind(lastCount, lastLimit, minutesToday())
            if (reducedMotion()) card.showStatic() else card.tick(SystemClock.uptimeMillis())
            pill.visibility = View.GONE; card.visibility = View.VISIBLE
            springOpen()
        }
        handler.postDelayed(collapse, PEEK_MS)
    }

    private val collapse = Runnable { collapseNow() }

    private fun collapseNow() {
        handler.removeCallbacks(collapse)
        if (!expanded) return
        expanded = false
        expandAnim?.cancel()
        popLayer.scaleX = 1f; popLayer.scaleY = 1f; popLayer.alpha = 1f
        card.visibility = View.GONE; pill.visibility = View.VISIBLE
    }

    /** 380 ms spring from the pill (spec §5, Peek.dc.html "grow"): scale (.4,.5) -> 1.04 -> 1, opacity .5 -> 1, top-centre. */
    private fun springOpen() {
        expandAnim?.cancel()
        popLayer.animate().cancel()
        if (reducedMotion()) { popLayer.scaleX = 1f; popLayer.scaleY = 1f; popLayer.alpha = 1f; return } // instant (P60)
        expandAnim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = EXPAND_MS
            interpolator = null // the tracks carry the easing
            addUpdateListener {
                val ms = (it.animatedFraction * (EXPAND_MS - 1)).toLong()
                popLayer.pivotX = popLayer.width / 2f; popLayer.pivotY = 0f
                popLayer.scaleX = growX.at(ms); popLayer.scaleY = growY.at(ms); popLayer.alpha = growA.at(ms)
            }
            start()
        }
    }

    /** Debounced, so a brief non-reel URL during Chrome page load or a quick settle doesn't make the pill flicker. */
    fun hide() {
        if (shown) { handler.removeCallbacks(hideNow); handler.postDelayed(hideNow, HIDE_DEBOUNCE_MS) }
    }

    fun destroy() { handler.removeCallbacks(hideNow); handler.removeCallbacks(endNudge); nudging = false; hideNow.run() }

    /** Count went up: scale up ~15% and back over ~200 ms (P47, kept by spec §4). */
    private fun pop() {
        if (reducedMotion()) return // no pop with "Remove animations" (P60)
        popLayer.animate().cancel()
        popLayer.pivotX = popLayer.width / 2f; popLayer.pivotY = 0f
        popLayer.animate().scaleX(POP_SCALE).scaleY(POP_SCALE).setDuration(POP_MS / 2).withEndAction {
            popLayer.animate().scaleX(1f).scaleY(1f).setDuration(POP_MS / 2)
        }
    }

    private fun params() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        // Touchable for tap-to-peek (P56); NOT_TOUCH_MODAL lets every touch outside this window reach the app below.
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        y = pillTopPx - topGap // the window's top padding (topGap) sits above the pill's top edge
        if (Build.VERSION.SDK_INT >= 28) {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun screenWidthPx(): Int =
        if (Build.VERSION.SDK_INT >= 30) service.getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            .let { minOf(it.width(), it.height()) }
        else service.resources.displayMetrics.let { minOf(it.widthPixels, it.heightPixels) }

    companion object {
        private const val HIDE_DEBOUNCE_MS = 400L
        private const val POP_MS = 200L
        private const val POP_SCALE = 1.15f
        private const val FRAME_MS = 33L // ~30 fps cap (E62)
        private const val PEEK_MS = 1500L   // spec §5
        private const val EXPAND_MS = 380L  // spec §5

        // Peek.dc.html "grow": 0% scale(.4,.5) opacity .5 / 60% scale 1.04 opacity 1 / 100% scale 1; cubic-bezier(.3,1.4,.5,1)
        private val SPRING = Bezier(.3f, 1.4f, .5f, 1f)
        private val growX = Track(EXPAND_MS, SPRING, 0f to .4f, .6f to 1.04f, 1f to 1f)
        private val growY = Track(EXPAND_MS, SPRING, 0f to .5f, .6f to 1.04f, 1f to 1f)
        private val growA = Track(EXPAND_MS, SPRING, 0f to .5f, .6f to 1f, 1f to 1f)
    }
}
