package com.mrigank.notch

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Stats (F6, M6): service-off banner, today, 7/30-day trend for count and time, per-app split, projections.
 * Everything comes from DayStore through [Stats] (L24). Plain Views, no XML. Copy flagged for owner review (E74).
 * "Stats preview" on the debug screen opens this with built-in sample rows, clearly labelled, for design review.
 */
class StatsActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var rangeDays = 7 // P15: default 7
    private lateinit var column: LinearLayout
    private val sample get() = intent.getBooleanExtra(SAMPLE, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (16 * resources.displayMetrics.density).toInt()
        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(SURFACE)
            addView(column)
            setOnApplyWindowInsetsListener { v, insets ->
                @Suppress("DEPRECATION")
                v.setPadding(pad, pad + insets.systemWindowInsetTop, pad, pad + insets.systemWindowInsetBottom)
                insets
            }
        })
    }

    override fun onResume() {
        super.onResume()
        render()
        // Opening Notch closes the viewer; the service saves the running time on that event, which may land just after this.
        handler.postDelayed(::render, 600)
    }

    override fun onPause() { super.onPause(); handler.removeCallbacksAndMessages(null) }

    private fun render() {
        val today = LocalDate.now()
        val stats = if (sample) sampleStats(today)
        else DayStore.get(this).let { Stats(it.rows(), it.activeDays(), today, DayStore.DATA_STARTS) }
        column.removeAllViews()
        column.addView(text("Notch", 24f, PRIMARY, bold = true))
        if (sample) column.addView(text("Sample data for design review, not your numbers.", 13f, SECONDARY).padTop(4))
        if (!sample && !NotchAccessibilityService.running) column.addView(serviceOffBanner())

        heading("Today")
        if (!stats.started) {
            column.addView(text("Stats start on ${LocalDate.parse(DayStore.DATA_STARTS).format(DAY_LONG)}.", 15f, SECONDARY))
        } else {
            val split = stats.split(today)
            val count = split.values.sumOf { it.count }; val seconds = split.values.sumOf { it.seconds }
            column.addView(text("$count ${if (count == 1) "reel" else "reels"}", 32f, PRIMARY, bold = true))
            column.addView(text(formatDuration(seconds), 17f, PRIMARY))
            appRows(split)
        }

        heading("Trend")
        column.addView(LinearLayout(this).apply {
            listOf(7, 30).forEach { n ->
                addView(Button(context).apply {
                    text = "$n days"; isAllCaps = false
                    isSelected = n == rangeDays; alpha = if (isSelected) 1f else .45f // the selected range is the bright one
                    if (isSelected) typeface = Typeface.DEFAULT_BOLD
                    contentDescription = if (isSelected) "$n days, selected" else "Show $n days"
                    setOnClickListener { rangeDays = n; render() }
                })
            }
        })
        val days = stats.trend(rangeDays)
        column.addView(text("Reels per day", 15f, PRIMARY, bold = true).padTop(8))
        column.addView(DayBars(this, days, "Reels per day", { it.count }, { "$it" }) { d -> d.count?.let { "$it ${if (it == 1) "reel" else "reels"}" } })
        column.addView(text("Time per day", 15f, PRIMARY, bold = true).padTop(16))
        column.addView(DayBars(this, days, "Time per day", { it.seconds?.let(::roundMinutes) }, { "$it min" }) { d -> d.seconds?.let(::formatDuration) })
        column.addView(text("By app, last $rangeDays days", 15f, PRIMARY, bold = true).padTop(16))
        appRows(stats.split(today.minusDays(rangeDays - 1L)))

        heading("Projections")
        val p = stats.projection()
        if (p == null) column.addView(text("Projections unlock after 3 days", 15f, SECONDARY))
        else {
            column.addView(text(p.yearLine, 17f, PRIMARY))
            column.addView(text(p.tenYearLine, 17f, PRIMARY).padTop(8))
            p.basedOn?.let { column.addView(text(it, 13f, SECONDARY).padTop(8)) }
        }

        column.addView(Button(this).apply {
            text = "Daily limit"; isAllCaps = false
            setOnClickListener { startActivity(Intent(context, LimitActivity::class.java)) }
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(24) })
    }

    /** P39: shown whenever the service isn't running, with a deep link to Accessibility settings. */
    private fun serviceOffBanner() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        setBackgroundColor(Color.parseColor("#3A1414")); setPadding(dp(12), dp(8), dp(8), dp(8))
        addView(text("Notch is off. Reels aren't being counted.", 15f, PRIMARY), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(Button(context).apply {
            text = "Fix"; isAllCaps = false
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
    }

    /** Per-app split (P18): one row per app, count and time. */
    private fun appRows(split: Map<Surface, AppTotal>) = split.forEach { (s, t) ->
        column.addView(LinearLayout(this).apply {
            addView(text(APP_NAMES.getValue(s), 15f, SECONDARY), LinearLayout.LayoutParams(dp(110), LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(text("${t.count} ${if (t.count == 1) "reel" else "reels"} · ${formatDuration(t.seconds)}", 15f, PRIMARY))
            setPadding(0, dp(4), 0, 0)
        })
    }

    private fun heading(s: String) = column.addView(text(s, 20f, PRIMARY, bold = true).padTop(28))

    private fun text(s: String, sp: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = sp; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun TextView.padTop(dpTop: Int) = apply { setPadding(0, dp(dpTop), 0, 0) }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /** Fixed sample rows for the preview: 30 days with a gap before "data starts", one day without a heartbeat, today. */
    private fun sampleStats(today: LocalDate): Stats {
        val counts = listOf(41, 63, 38, 0, 55, 72, 48, 30, 66, 51, 44, 39, 58, 61, 35, 47, 0, 52, 49, 37, 33)
        val rows = mutableListOf<DayRow>(); val active = mutableSetOf<String>()
        counts.forEachIndexed { i, c ->
            val back = counts.size - 1 - i
            if (back == 9) return@forEachIndexed // no heartbeat that day: a gap, not a zero
            val d = today.minusDays(back.toLong()).toString(); active += d
            if (c > 0) {
                rows += DayRow(d, Surface.YOUTUBE, c * 6 / 10, c * 6 / 10 * 31)
                rows += DayRow(d, Surface.INSTAGRAM, c * 3 / 10, c * 3 / 10 * 26)
                rows += DayRow(d, Surface.CHROME, c - c * 6 / 10 - c * 3 / 10, (c - c * 6 / 10 - c * 3 / 10) * 22)
            }
        }
        return Stats(rows, active, today, today.minusDays(counts.size - 1L).toString())
    }

    companion object {
        const val SAMPLE = "sample"
        private val APP_NAMES = mapOf(Surface.INSTAGRAM to "Instagram", Surface.YOUTUBE to "YouTube", Surface.CHROME to "Chrome")
        private val DAY_LONG = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
        // Dark surface and text inks; the one bar colour is the reference palette's dark slot 1, validated on #000 (dataviz)
        const val SURFACE = 0xFF000000.toInt()
        const val PRIMARY = 0xFFEFEFEF.toInt()
        const val SECONDARY = 0xFF9C9C9C.toInt()
    }
}

/**
 * One series of day bars: thin bars with 4dp rounded tops on a baseline, 2dp gaps, a recessive max line, no legend
 * (the heading names it). Tapping a day selects it and the caption shows its value; the newest day starts selected.
 * Only taps: a drag belongs to the page scroll.
 * The content description lists every day, so the numbers are readable without the chart.
 */
private class DayBars(
    context: Context,
    private val days: List<DayTotal>,
    title: String,
    private val value: (DayTotal) -> Int?,
    private val axisLabel: (Int) -> String,
    private val label: (DayTotal) -> String?,
) : View(context) {
    private val dp = resources.displayMetrics.density
    private var selected = days.lastIndex
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#338CED") }
    private val axis = Paint().apply { color = Color.parseColor("#3A3A3A"); strokeWidth = dp }
    private val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = StatsActivity.PRIMARY; textSize = 14 * dp }
    private val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = StatsActivity.SECONDARY; textSize = 11 * dp }
    private val smallSelected = Paint(small).apply { color = StatsActivity.PRIMARY; typeface = Typeface.DEFAULT_BOLD }
    private val r = RectF()

    init {
        contentDescription = "$title. " + days.joinToString(". ") { "${it.date.format(SHORT)}: ${label(it) ?: "no data"}" }
        minimumHeight = (180 * dp).toInt()
    }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (180 * dp).toInt())

    private fun slot() = width.toFloat() / days.size

    override fun onDraw(c: Canvas) {
        if (days.isEmpty()) return
        val top = 44 * dp; val base = height - 24 * dp
        val d = days[selected]
        c.drawText("${d.date.format(SHORT)} · ${label(d) ?: "no data"}", 0f, 16 * dp, caption)
        val max = days.mapNotNull(value).maxOrNull() ?: 0
        if (max > 0) { // one recessive reference line at the max, labelled
            c.drawLine(0f, top, width.toFloat(), top, axis.apply { alpha = 110 })
            c.drawText(axisLabel(max), 0f, top - 4 * dp, small)
            axis.alpha = 255
        }
        c.drawLine(0f, base, width.toFloat(), base, axis)
        val slot = slot(); val gap = 2 * dp
        val w = minOf(slot - gap, 28 * dp)
        days.forEachIndexed { i, day ->
            val cx = slot * i + slot / 2
            val v = value(day)
            if (v != null && v > 0 && max > 0) {
                val h = (base - top) * v / max
                val rad = minOf(4 * dp, h, w / 2)
                r.set(cx - w / 2, base - h, cx + w / 2, base)
                c.drawRoundRect(r, rad, rad, bar)
                c.drawRect(r.left, base - h + rad, r.right, base, bar) // square bottom: anchored to the baseline
            }
            val showLabel = days.size <= 7 || (days.lastIndex - i) % 7 == 0 || i == selected
            if (showLabel) {
                val text = if (days.size <= 7) day.date.format(DOW) else day.date.format(DAY)
                val p = if (i == selected) smallSelected else small
                val tw = p.measureText(text)
                c.drawText(text, (cx - tw / 2).coerceIn(0f, width - tw), height - 6 * dp, p)
            }
        }
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.action == MotionEvent.ACTION_UP) { // a scroll sends CANCEL instead, so only a tap gets here
            val i = (e.x / slot()).toInt().coerceIn(0, days.lastIndex)
            if (i != selected) { selected = i; invalidate() }
            performClick()
        }
        return true // keep the gesture so the UP arrives
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    companion object {
        private val SHORT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
        private val DOW = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
        private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
    }
}
