package com.mrigank.notch

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Shared style for the onboarding and limit screens (P77; docs/design/ONBOARDING_LIMIT_DAYONE_SPEC.md "Visual style"):
 * black, left-aligned, type-led; Bricolage Grotesque headlines and big numbers (bundled, OFL); the pill's eyes peeking
 * in from the right edge; an arrow action row instead of pill buttons; underlined text actions; "*" asides; a ruler
 * picker for numbers. Body text is the system sans.
 */
object Brand {
    val GREY_BODY = Color.parseColor("#A8A8A8")
    val GREY = Color.parseColor("#8A8A8A")
    val GREY_DIM = Color.parseColor("#6A6A6A")
    val GREY_LABEL = Color.parseColor("#5E5E5E")
    val DISABLED = Color.parseColor("#4A4A4A")
    val RED = Color.parseColor("#FF453A")
    val RED_TEXT = Color.parseColor("#FF6B60")
    val HAIRLINE = Color.parseColor("#1E1E1E")

    private val cache = HashMap<String, Typeface>()

    /** Bricolage Grotesque at a weight and optical size (variable font axes wght 200-800, opsz 12-96). */
    fun display(c: Context, weight: Int = 800, opsz: Int = 96): Typeface = cache.getOrPut("$weight/$opsz") {
        Typeface.Builder(c.assets, "fonts/BricolageGrotesque.ttf").setFontVariationSettings("'wght' $weight, 'opsz' $opsz").build()
            ?: Typeface.DEFAULT_BOLD
    }
}

/** Base for screens in the P77 style: root with peeking eyes, a scrolling full-height column, the eye animation loop. */
abstract class StyledActivity : Activity() {
    protected val handler = Handler(Looper.getMainLooper())
    protected lateinit var column: LinearLayout
    private lateinit var root: FrameLayout
    private val eyes by lazy { EyesView(this).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO } }
    private var pose: (Long) -> EyePose = { EyePose.static(Mood.SIDE_EYE) }
    private var staticPose = EyePose.static(Mood.SIDE_EYE)
    private var topInset = 0
    private val overlays = mutableListOf<Pair<View, Int>>() // decorations placed like the eyes, with their top offset
    /** Extra per-frame animation for the current screen (e.g. a spinner); also called once with t = 0 when still. */
    protected var extraFrame: ((Long) -> Unit)? = null
    protected val density get() = resources.displayMetrics.density

    private val frame = object : Runnable {
        override fun run() {
            val t = SystemClock.uptimeMillis()
            if (eyes.visibility == View.VISIBLE) eyes.pose = pose(t)
            extraFrame?.invoke(t)
            handler.postDelayed(this, 33)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(column) }
        root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(scroll)
            // Eyes peek in from the right edge, ~190dp wide, partly off-screen (the root clips them)
            addView(eyes, FrameLayout.LayoutParams(dp(190), dp(104), Gravity.TOP or Gravity.END))
            eyes.translationX = 34 * density
            setOnApplyWindowInsetsListener { _, insets ->
                @Suppress("DEPRECATION") val top = insets.systemWindowInsetTop
                @Suppress("DEPRECATION") val bottom = insets.systemWindowInsetBottom
                topInset = top
                scroll.setPadding(dp(28), top + dp(16), dp(28), bottom + dp(34))
                (eyes.layoutParams as FrameLayout.LayoutParams).topMargin = top + dp(64); eyes.requestLayout()
                overlays.forEach { (v, t) -> (v.layoutParams as FrameLayout.LayoutParams).topMargin = top + dp(t); v.requestLayout() }
                insets
            }
        }
        setContentView(root)
    }

    override fun onResume() { super.onResume(); startEyes() }
    override fun onPause() { super.onPause(); handler.removeCallbacksAndMessages(null) }

    /** The peeking eyes' pose: animated, or [still] with Remove animations (P60). Null [still] hides them. */
    protected fun peek(still: EyePose?, animated: ((Long) -> EyePose)? = null) {
        eyes.visibility = if (still == null) View.GONE else View.VISIBLE
        if (still != null) { staticPose = still; pose = animated ?: { still } }
        startEyes()
    }

    /** A decoration at the top right, like the eyes ([endDp] from the right edge, [topDp] below the status bar). */
    protected fun overlay(v: View, wDp: Int, hDp: Int, topDp: Int, endDp: Int) {
        root.addView(v, FrameLayout.LayoutParams(dp(wDp), dp(hDp), Gravity.TOP or Gravity.END).apply {
            topMargin = topInset + dp(topDp); marginEnd = dp(endDp)
        })
        overlays += v to topDp
    }

    protected fun clearOverlays() { overlays.forEach { root.removeView(it.first) }; overlays.clear() }

    private fun startEyes() {
        handler.removeCallbacks(frame)
        if (Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) {
            eyes.pose = staticPose; extraFrame?.invoke(0L)
        } else handler.post(frame)
    }

    // --- building blocks ---

    /** "notch" wordmark, with "←" before it ([onBack]) and a step count on the right ([step], e.g. "1/3"). */
    protected fun topBar(onBack: (() -> Unit)? = null, step: String? = null) = column.addView(LinearLayout(this).apply {
        gravity = Gravity.BOTTOM
        if (onBack != null) addView(display("←", 24f, 800).apply {
            contentDescription = "Back"; isClickable = true; isFocusable = true; setOnClickListener { onBack() }
            setPadding(0, 0, dp(12), 0)
        })
        addView(display("notch", 20f, 800, opsz = 20).apply { letterSpacing = -0.025f }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (step != null) addView(display(step, 15f, 600, Brand.GREY_DIM, opsz = 15))
    })

    /** Big two-line headline: Bricolage 800, tight tracking and leading. */
    protected fun headline(s: String, sp: Float = 46f, topDp: Int = 170) = column.addView(display(s, sp, 800).apply {
        letterSpacing = -1.6f / 46f
        if (Build.VERSION.SDK_INT >= 28) lineHeight = (sp * .98f * resources.displayMetrics.scaledDensity).roundToInt()
        else setLineSpacing(0f, .85f)
    }, lp(top = topDp))

    protected fun body(s: String, topDp: Int = 16) = column.addView(sans(s, 17f, 500, Brand.GREY_BODY).apply {
        setLineSpacing(0f, 1.3f); maxWidth = dp(300)
    }, lp(top = topDp))

    /** "*" aside: italic grey, no boxes or icons. */
    protected fun aside(s: String, topDp: Int = 12) = column.addView(sans(s, 14f, 400, Brand.GREY_DIM).apply {
        setTypeface(typeface, Typeface.ITALIC); setLineSpacing(0f, 1.3f); maxWidth = dp(300)
    }, lp(top = topDp))

    /** Pushes what follows to the bottom of the screen. */
    protected fun spacer() = column.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))

    protected fun hairline(topDp: Int) = column.addView(View(this).apply { setBackgroundColor(Brand.HAIRLINE) },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply { topMargin = dp(topDp) })

    protected fun underlined(s: String, color: Int = Brand.GREY, weight: Int = 600, onClick: () -> Unit) = sans(s, 15f, weight, color).apply {
        paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
        isClickable = true; isFocusable = true; minHeight = dp(40); gravity = Gravity.CENTER_VERTICAL
        setOnClickListener { onClick() }
    }

    protected fun display(s: String, sp: Float, weight: Int, color: Int = Color.WHITE, opsz: Int = 96) = TextView(this).apply {
        text = s; setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); setTextColor(color)
        typeface = Brand.display(this@StyledActivity, weight, opsz.coerceIn(12, 96)); includeFontPadding = false
    }

    protected fun sans(s: String, sp: Float, weight: Int, color: Int) = TextView(this).apply {
        text = s; setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); setTextColor(color); typeface = StatsActivity.weight(weight)
    }

    protected fun lp(top: Int = 0, width: Int = ViewGroup.LayoutParams.WRAP_CONTENT) =
        LinearLayout.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(top) }
    protected fun dp(v: Int) = (v * density).toInt()
}

/** Main action (spec): big label (24sp, 800) with an optional grey line under it, and a 64dp white circle with an arrow. */
class ArrowAction(context: Context) : LinearLayout(context) {
    private val dp = resources.displayMetrics.density
    private val label = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f); typeface = Brand.display(context, 800, 24); letterSpacing = -0.025f; includeFontPadding = false
    }
    private val sub = TextView(context).apply { setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f); setTextColor(Brand.GREY_DIM); typeface = StatsActivity.weight(500) }
    private val circle = ArrowCircle(context)

    init {
        gravity = Gravity.CENTER_VERTICAL
        addView(LinearLayout(context).apply {
            orientation = VERTICAL
            addView(label); addView(sub, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = (4 * dp).toInt() })
        }, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        addView(circle, LayoutParams((64 * dp).toInt(), (64 * dp).toInt()))
        isClickable = true; isFocusable = true
    }

    fun set(text: String, line: String? = null, enabled: Boolean = true) {
        label.text = text; label.setTextColor(if (enabled) Color.WHITE else Brand.DISABLED)
        sub.text = line ?: ""; sub.visibility = if (line == null) GONE else VISIBLE
        circle.on = enabled; isEnabled = enabled
        contentDescription = text + (line?.let { ". $it" } ?: "")
    }
}

private class ArrowCircle(context: Context) : View(context) {
    var on = true; set(v) { field = v; invalidate() }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.6f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val arrow = Path().apply { moveTo(4f, 12f); lineTo(19f, 12f); moveTo(13f, 6f); lineTo(19f, 12f); lineTo(13f, 18f) }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(c: Canvas) {
        fill.color = if (on) Color.WHITE else Color.parseColor("#1A1A1A")
        stroke.color = if (on) Color.BLACK else Brand.DISABLED
        c.drawCircle(width / 2f, height / 2f, width / 2f, fill)
        val s = resources.displayMetrics.density
        c.save(); c.translate(width / 2f - 12 * s, height / 2f - 12 * s); c.scale(s, s); c.drawPath(arrow, stroke); c.restore()
    }
}

/**
 * Ruler picker (spec): tick marks under the big number, a white centre marker, the window's ends labelled. Tap the
 * left or right half for -/+[step]; drag to move by a step per tick pair. Accessibility: scroll actions change it.
 */
class RulerPicker(context: Context, private val min: Int, private val max: Int, start: Int, private val onChange: (Int) -> Unit) : View(context) {
    var value = start.coerceIn(min, max); private set
    /** Spoken label for the value; applied at once (it was set after construction and never shown, found on NP1). */
    var describe: (Int) -> String = { "$it" }
        set(v) { field = v; updateDescription() }
    private val step = 5
    private val dp = resources.displayMetrics.density
    private val tick = Paint(Paint.ANTI_ALIAS_FLAG)
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12 * dp; color = Brand.GREY_LABEL; typeface = StatsActivity.weight(600) }
    private val r = RectF()
    private var downX = 0f; private var dragged = false; private var dragStart = 0

    init { isFocusable = true; updateDescription() }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (56 * dp).toInt())

    override fun onDraw(c: Canvas) {
        val n = 41; val gap = (width - 2 * dp) / (n - 1)
        for (i in 0 until n) {
            val centre = i == 20; val major = i % 4 == 0
            val w = if (centre) 3 * dp else 2 * dp
            val h = (if (centre) 30 else if (major) 18 else 10) * dp
            tick.color = if (centre) Color.WHITE else if (major) Color.parseColor("#555555") else Color.parseColor("#333333")
            val x = i * gap + dp
            r.set(x - w / 2, 30 * dp - h, x + w / 2, 30 * dp); c.drawRoundRect(r, dp, dp, tick)
        }
        val lo = maxOf(min, value - 50).toString(); val hi = minOf(max, value + 50).toString()
        c.drawText(lo, 0f, 38 * dp + 12 * dp, label)
        c.drawText(hi, width - label.measureText(hi), 38 * dp + 12 * dp, label)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.action) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; dragged = false; dragStart = value; parent.requestDisallowInterceptTouchEvent(true) }
            MotionEvent.ACTION_MOVE -> {
                val perStep = width / 20f
                if (abs(e.x - downX) > perStep / 2) dragged = true
                if (dragged) set(dragStart + ((e.x - downX) / perStep).roundToInt() * step)
            }
            MotionEvent.ACTION_UP -> { if (!dragged) set(value + if (e.x < width / 2f) -step else step); performClick() }
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    fun set(v: Int) {
        val nv = v.coerceIn(min, max)
        if (nv == value) return
        value = nv; invalidate(); updateDescription(); onChange(nv)
    }

    private fun updateDescription() { contentDescription = describe(value) + ". Tap the left side for less, the right side for more." }

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.isScrollable = true
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
    }

    override fun performAccessibilityAction(action: Int, args: Bundle?): Boolean = when (action) {
        AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> { set(value + step); true }
        AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> { set(value - step); true }
        else -> super.performAccessibilityAction(action, args)
    }
}

/** Countdown ring (raise-today wait): track #1A1A1A, white arc for the time left, seconds in the middle. */
class CountdownRing(context: Context) : View(context) {
    /** Spoken label changes only with the seconds: setting it in onDraw flooded accessibility events (E89). */
    var secondsLeft = 30; set(v) { if (v != field) { field = v; contentDescription = "$v seconds"; invalidate() } }
    var total = 30
    private val dp = resources.displayMetrics.density
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 6 * dp; color = Color.parseColor("#1A1A1A") }
    private val arc = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 6 * dp; color = Color.WHITE; strokeCap = Paint.Cap.ROUND }
    private val num = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; textSize = 56 * dp; typeface = Brand.display(context, 800, 56); letterSpacing = -0.035f }
    private val unit = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Brand.GREY_DIM; textAlign = Paint.Align.CENTER; textSize = 12 * dp; typeface = StatsActivity.weight(600) }
    private val r = RectF()
    override fun onDraw(c: Canvas) {
        val pad = 3 * dp + 4 * dp; r.set(pad, pad, width - pad, height - pad)
        c.drawOval(r, track)
        if (secondsLeft > 0) c.drawArc(r, -90f, 360f * secondsLeft / total, false, arc)
        c.drawText("$secondsLeft", width / 2f, height / 2f + 14 * dp, num)
        c.drawText("seconds", width / 2f, height / 2f + 34 * dp, unit)
    }
}
