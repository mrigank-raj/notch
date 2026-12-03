package com.mrigank.notch

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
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
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Stats screen, redesign (P69, docs/design/STATS_DESIGN_SPEC.md; Stats4.dc.html). Built in steps: a) layout and copy,
 * b) quarter-hour counts: busiest hours + mood line rules, c) streak + week-over-week, d) Notch off / before data starts.
 * All numbers come from DayStore through [Stats] (L24). Plain Views, no XML.
 * "Stats preview" on the debug screen shows the same screen with built-in sample cases, one per state, for review.
 */
class StatsActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var rangeDays = 7     // P15: default 7
    private var timeMetric = false // Reels / Time pills
    private var selected = -1      // selected bar; -1 = today
    private var sampleCase = SampleCase.BETTER
    private var scroll: ScrollView? = null
    private var weekView: View? = null
    private var sampleDayOffset = 0 // preview only: "Next day's line" shows the next day's rotation
    private lateinit var column: LinearLayout
    private var onFrame: ((Long) -> Unit)? = null  // the eyes (and z's) on this render
    private var onStatic: (() -> Unit)? = null      // their pose with "Remove animations"
    private val sample get() = intent.getBooleanExtra(SAMPLE, false)
    private val density get() = resources.displayMetrics.density

    private val frame = object : Runnable {
        override fun run() {
            onFrame?.invoke(SystemClock.uptimeMillis())
            handler.postDelayed(this, 33)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The launcher (M8): onboarding until it's done once (P76, ends E4)
        if (!sample && !OnboardingActivity.done(this)) { startActivity(Intent(this, OnboardingActivity::class.java)); finish(); return }
        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setContentView(ScrollView(this).also { scroll = it }.apply {
            setBackgroundColor(Color.BLACK)
            addView(column)
            setOnApplyWindowInsetsListener { v, insets ->
                @Suppress("DEPRECATION")
                v.setPadding(dp(28), dp(8) + insets.systemWindowInsetTop, dp(28), dp(40) + insets.systemWindowInsetBottom)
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

    /** System "Remove animations" (P60, E71): static eyes. */
    private fun reducedMotion() = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    private fun render() {
        val today = LocalDate.now()
        val stats = if (sample) sampleStats(today, sampleCase) else DayStore.get(this).let {
            val limit = LimitStore(this).limits(today.toString()).limitOn(today.toString())
            Stats(it.rows(), it.activeDays(), today, DayStore.DATA_STARTS, it.dayLimits(), limit, it.quarterCounts())
        }
        column.removeAllViews(); onFrame = null; onStatic = null
        if (sample) column.addView(samplePicker())
        // Notch is asleep (P39, P69) or might be confused (M7, P73): banner on top in place of the header, sleeping or
        // confused eyes, only Today dims (OQ-40). Asleep wins: a stopped service can't watch anything.
        val asleep = if (sample) sampleCase == SampleCase.ASLEEP else !NotchAccessibilityService.running
        val confused = !asleep && if (sample) sampleCase == SampleCase.CONFUSED else AlertStore(this).active(today.toString())
        column.addView(when {
            asleep -> banner("Notch is asleep", "Reels aren't being counted right now.", "Wake up") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            confused -> banner(AlertStore.TITLE, AlertStore.TEXT, "Send me the details", stacked = true) {
                startActivity(Intent(this, DebugActivity::class.java)) // the debug log (P73)
            }
            else -> header(today)
        })
        askedLater(stats, asleep)
        if (!stats.started) {
            if (asleep) column.addView(asleepBlock())
            else if (confused) column.addView(centred(dp(64), dp(64)).apply { addView(confusedEyes()) })
            else column.addView(beforeStartBlock(today, stats))
            divider(); costSection(stats)             // locked, 0 of 3 days
            divider(); footer(stats.todayLimit)       // the limit can still be set (OQ-40)
        } else {
            todaySection(stats, today, asleep, confused)
            divider(); costSection(stats)
            divider(); weekSection(stats)
            divider(); whenWhereSection(stats, today)
            divider(); footer(stats.todayLimit)
        }
        handler.removeCallbacks(frame)
        if (reducedMotion()) onStatic?.invoke() else if (onFrame != null) handler.post(frame)
    }

    /**
     * Banner (Stats.dc.html, 2nd phone): title, subline, white button. "Notch is asleep" has the button on the right;
     * "Notch might be confused" stacks it under the text so the long copy doesn't wrap to four lines (P74).
     */
    private fun banner(title: String, sub: String, button: String, stacked: Boolean = false, onClick: () -> Unit) = LinearLayout(this).apply {
        if (stacked) orientation = LinearLayout.VERTICAL
        gravity = if (stacked) Gravity.START else Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(14), dp(14), dp(14))
        background = GradientDrawable().apply {
            cornerRadius = dpf(18f); setColor(Color.parseColor("#3A1210")); setStroke(dpf(1.5f).toInt(), RED)
        }
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(title, 15f, 800, PRIMARY))
            addView(text(sub, 13f, 500, Color.parseColor("#F0B4AE")), wrap().apply { topMargin = dp(3) })
        }, if (stacked) LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
           else LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(text(button, 15f, 800, Color.BLACK).apply {
            gravity = Gravity.CENTER; setPadding(dp(18), 0, dp(18), 0)
            background = GradientDrawable().apply { cornerRadius = dpf(20f); setColor(Color.WHITE) }
            isClickable = true; isFocusable = true
            setOnClickListener { onClick() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)).apply { if (stacked) topMargin = dp(12) else marginStart = dp(12) })
    }

    /** Confused eyes (P73): looking around, mismatched brows. */
    private fun confusedEyes() = EyesView(this).apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        val e = this
        onFrame = { t -> e.pose = MoodMotion.confused(t) }
        onStatic = { e.pose = EyePose.CONFUSED }
        onStatic?.invoke()
        layoutParams = LinearLayout.LayoutParams(dp(168), dp(92))
    }

    /** Sleeping eyes with floating z's, "Not watching." and how to fix it. */
    private fun asleepBlock() = centred(dp(56), dp(56)).apply {
        addView(sleepingEyes())
        addView(text("Not watching.", 22f, 900, PRIMARY), wrap().apply { topMargin = dp(18) })
        addView(text("Your phone turned Notch off. Tap Wake up, then switch Notch back on.", 15f, 500, SECONDARY).apply {
            gravity = Gravity.CENTER; maxWidth = dp(280)
        }, wrap().apply { topMargin = dp(10) })
    }

    /** Before DATA_STARTS (3rd phone): relaxed eyes and the start date. */
    private fun beforeStartBlock(today: LocalDate, stats: Stats) = centred(dp(64), dp(64)).apply {
        val e = EyesView(context).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        addView(e, LinearLayout.LayoutParams(dp(168), dp(92)))
        onFrame = { t -> e.pose = EyePose.relaxed(MoodMotion.eyes(Mood.UNBOTHERED, t)) }
        onStatic = { e.pose = EyePose.relaxed(EyePose.static(Mood.UNBOTHERED)) }
        onStatic?.invoke()
        val start = stats.startDate
        val when_ = if (start == today.plusDays(1)) "tomorrow" else "on ${start.format(DAY_MONTH)}"
        addView(text("Your stats start $when_.", 22f, 900, PRIMARY), wrap().apply { topMargin = dp(22) })
        addView(text("Scroll the way you normally do. Don't try to impress me.", 15f, 500, SECONDARY).apply {
            gravity = Gravity.CENTER; maxWidth = dp(290)
        }, wrap().apply { topMargin = dp(10) })
    }

    /** Eyes shut with two z's drifting up and fading (2.4 s, the second 1.2 s later). */
    private fun sleepingEyes() = android.widget.FrameLayout(this).apply {
        clipChildren = false
        addView(EyesView(context).apply { pose = EyePose.SLEEP; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO },
            android.widget.FrameLayout.LayoutParams(dp(168), dp(92), Gravity.CENTER))
        val z = ZzzView(context)
        addView(z, android.widget.FrameLayout.LayoutParams(dp(50), dp(92), Gravity.CENTER).apply { leftMargin = dp(168 / 2 + 2 + 50 / 2) }) // centred, then moved so it starts 2dp right of the eyes
        onFrame = { t -> z.time = t }
        onStatic = { z.time = ZzzView.STATIC_T }
        onStatic?.invoke()
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(92))
    }

    private fun centred(top: Int, bottom: Int) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, top, 0, bottom)
    }

    // --- sections ---

    private fun header(today: LocalDate) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(text("Notch", 18f, 900, PRIMARY).apply {
            // Debug screen: long-press the title (E12)
            setOnLongClickListener { startActivity(Intent(context, DebugActivity::class.java)); true }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(text(today.format(DAY_SHORT), 14f, 600, SECONDARY))
    }

    /** Today: eyes in today's mood, mood line, big count over the limit, bar, minutes (spec §1). */
    private fun todaySection(stats: Stats, today: LocalDate, asleep: Boolean, confused: Boolean) {
        val split = stats.split(today)
        val count = split.values.sumOf { it.count }; val seconds = split.values.sumOf { it.seconds }
        val limit = stats.todayLimit; val over = count > limit
        val mood = moodFor(count, limit)
        val then = stats.byThisTimeYesterday(if (sample) SAMPLE_NOW else LocalTime.now())
        val situation = moodSituation(count, limit, then)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(64), 0, dp(72))
        }
        if (asleep) {
            col.addView(asleepBlock().apply { setPadding(0, 0, 0, 0) })
        } else if (confused) {
            col.addView(confusedEyes()) // the banner says what's wrong; no mood line while counts may be missing
        } else {
            val e = EyesView(this).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
            col.addView(e, LinearLayout.LayoutParams(dp(168), dp(92)))
            onFrame = { t -> e.pose = MoodMotion.eyes(mood, t) }
            onStatic = { e.pose = EyePose.static(mood) }
            onStatic?.invoke()
            col.addView(text(moodLine(situation, count, limit, seconds, today), 19f, 800, if (over) RED_TEXT else PRIMARY).apply {
                gravity = Gravity.CENTER; maxWidth = dp(280); setLineSpacing(0f, 1.3f)
            }, wrap().apply { topMargin = dp(18) })
            if (then != null && situation != MoodSituation.NO_COMPARISON)
                col.addView(text("$count now · $then by this time yesterday", 13f, 600, DIM), wrap().apply { topMargin = dp(6) })
        }
        // Asleep or confused, today's numbers may be incomplete, so they dim (Stats.dc.html, 2nd phone)
        val numbers = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; if (asleep || confused) alpha = .45f }
        col.addView(numbers, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        numbers.addView(LinearLayout(this).apply {
            gravity = Gravity.BOTTOM
            addView(text("$count", 88f, 900, if (over) RED_TEXT else PRIMARY).apply {
                letterSpacing = -0.02f; includeFontPadding = false; fontFeatureSettings = "tnum"
            })
            addView(text("/ $limit", 26f, 800, DIM).apply { includeFontPadding = false; setPadding(dp(8), 0, 0, dp(10)) })
            contentDescription = "$count of $limit reels today"
        }, wrap().apply { topMargin = dp(36) })
        numbers.addView(ProgressBarView(this, (count.toFloat() / limit).coerceIn(0f, 1f), if (over) RED else PRIMARY),
            LinearLayout.LayoutParams(dp(220), dp(6)).apply { topMargin = dp(18) })
        numbers.addView(text("reels today · ${roundMinutes(seconds)} min watched", 15f, 600, SECONDARY), wrap().apply { topMargin = dp(18) })
        numbers.addView(streakBox(stats.streak()), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(40) })
        column.addView(col)
    }

    /** Streak box (spec §1): "{n} days" over the subline, and the last 7 days as dots. */
    private fun streakBox(s: Streak) = LinearLayout(this).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(18), dp(16), dp(18), dp(16))
        background = GradientDrawable().apply { cornerRadius = dpf(20f); setColor(Color.parseColor("#111111")) }
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(s.headline, 26f, 900, PRIMARY).apply { includeFontPadding = false })
            addView(text(s.sub, 12f, 700, SECONDARY).apply { maxWidth = dp(150) }, wrap().apply { topMargin = dp(4) })
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        addView(StreakDots(context, s.dots), LinearLayout.LayoutParams(dp(7 * 14 + 6 * 8), dp(34)))
        contentDescription = "Streak: ${s.headline}, ${s.sub}"
    }

    /** Mood line rules (spec): the situation's line of the day from strings.xml; no yesterday data = the mood's tap line. */
    private fun moodLine(s: MoodSituation, count: Int, limit: Int, seconds: Int, today: LocalDate): String {
        val lines = when (s) {
            MoodSituation.BETTER -> R.array.mood_better; MoodSituation.SAME -> R.array.mood_same
            MoodSituation.WORSE -> R.array.mood_worse; MoodSituation.OVER -> R.array.mood_over
            MoodSituation.NO_COMPARISON -> return peekLines(count, limit, roundMinutes(seconds)).first
        }.let { resources.getStringArray(it) }
        return String.format(Locale.ROOT, lines[lineOfDay(today.toEpochDay() + sampleDayOffset, lines.size)], count, limit)
    }

    /**
     * The cost (spec §2, P77, P78): the average of full days once one has ended ("IF YOU KEEP THIS UP"); before that,
     * "IF EVERY DAY WAS LIKE TODAY" from today's minutes once today has 10 reels. Nothing is locked.
     */
    private fun costSection(stats: Stats) {
        val col = section()
        val p = stats.projection() ?: stats.todayFloor()
        col.addView(label(if (p == null || p.today) "IF EVERY DAY WAS LIKE TODAY" else "IF YOU KEEP THIS UP"))
        if (p == null) {
            col.addView(text("Watch a few reels and I'll do the maths.", 17f, 600, LIGHT).padTop(16))
        } else {
            col.addView(text(p.hours, 64f, 900, PRIMARY).apply { letterSpacing = -0.02f; includeFontPadding = false }.padTop(16))
            col.addView(text("every year", 22f, 800, LIGHT).padTop(4))
            col.addView(text(p.fullDaysLine, 17f, 500, LIGHT).apply { setLineSpacing(0f, 1.5f) }.padTop(24))
            col.addView(text(p.tenYearLine, 17f, 700, RED_TEXT).apply { setLineSpacing(0f, 1.5f) }.padTop(12))
            col.addView(text(p.basedOn, 12f, 500, TERTIARY).apply { setLineSpacing(0f, 1.5f) }.padTop(12))
        }
        column.addView(col)
    }

    /** "This week" / "Last 30 days" (spec §3): range pills, Reels / Time, selected day, one bar chart, legend. */
    private fun weekSection(stats: Stats) {
        val days = stats.trend(rangeDays)
        if (selected !in days.indices) selected = days.lastIndex
        val col = section()
        col.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label(if (rangeDays == 7) "THIS WEEK" else "LAST 30 DAYS"), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(pill("7 days", rangeDays == 7) { if (rangeDays != 7) Haptics.click(it); rangeDays = 7; selected = -1; render() })
            addView(pill("30 days", rangeDays == 30) { if (rangeDays != 30) Haptics.click(it); rangeDays = 30; selected = -1; render() }, wrap().apply { marginStart = dp(4) })
        })
        val w = stats.weekOverWeek()
        if (w == null) col.addView(text("Your week fills in day by day. From next week, I'll tell you if you're doing better.", 15f, 600, SECONDARY)
            .apply { setLineSpacing(0f, 1.4f) }, wrap().apply { topMargin = dp(18) }) // P77
        else run {
            col.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                if (w.percent != 0) addView(ArrowBadge(context, down = w.fewer), LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(10) })
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(text(w.headline, 20f, 900, PRIMARY))
                    w.sub?.let { addView(text(it, 13f, 600, SECONDARY)) }
                })
            }, wrap().apply { topMargin = dp(18) })
        }
        col.addView(LinearLayout(this).apply {
            addView(pill("Reels", !timeMetric) { if (timeMetric) Haptics.click(it); timeMetric = false; render() })
            addView(pill("Time", timeMetric) { if (!timeMetric) Haptics.click(it); timeMetric = true; render() }, wrap().apply { marginStart = dp(4) })
        }, wrap().apply { topMargin = dp(26) })
        val selLine = text(selectedLine(days, selected), 14f, 700, LIGHT)
        col.addView(selLine, wrap().apply { topMargin = dp(18) })
        col.addView(WeekChart(this, days, timeMetric, stats.todayLimit, selected) { i ->
            selected = i; selLine.text = selectedLine(days, i)
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(170)).apply { topMargin = dp(18) })
        // The legend names only the dashed kinds in view (P78, OQ-51)
        val noData = days.any { it.beforeStart }; val off = days.any { it.count == null && !it.beforeStart }
        val dashed = when { noData && off -> "no data yet or Notch was off"; noData -> "no data yet"; else -> "Notch was off" }
        col.addView(text("Red: over your limit · Dashed: $dashed", 12f, 600, TERTIARY).padTop(18))
        weekView = col
        column.addView(col)
    }

    /** Asked-later cards (P77, P78 OQ-48/50): battery, guess reveal, notifications; at most two, under the header. */
    private fun askedLater(stats: Stats, asleep: Boolean) {
        val prefs = getSharedPreferences(OnboardingActivity.PREFS, MODE_PRIVATE)
        val guess = if (sample) 30 else prefs.getInt(OnboardingActivity.GUESS, -1).takeIf { it >= 0 }
        val reveal = if (!sample && prefs.getBoolean(GUESS_DONE, false)) null else stats.guessReveal(guess)
        val exempt = getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        val notifyOk = Build.VERSION.SDK_INT < 33 || checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val cards = askedLaterCards(
            battery = if (sample) sampleCase == SampleCase.CARDS else !exempt && (stats.batteryGap() || asleep),
            guess = if (sample) sampleCase == SampleCase.CARDS else reveal != null,
            notify = if (sample) sampleCase == SampleCase.CARDS_NOTIFY else !notifyOk && !prefs.getBoolean(NOTIFY_ASKED, false) && !stats.firstDataDay,
        )
        cards.forEachIndexed { i, c ->
            column.addView(when (c) {
                AskCard.BATTERY -> card(EyePose.SLEEP, "Keep me awake", "Your phone put me to sleep. One tap stops that.", "Fix it →", null, {
                    if (!sample) requestBatteryExemption()
                }) {}
                AskCard.GUESS -> card(EyePose.static(Mood.SIDE_EYE), reveal!!.title, reveal.line, "See the day →", "Got it", {
                    selectDay(reveal.day)
                }) { if (!sample) prefs.edit().putBoolean(GUESS_DONE, true).apply(); render() }
                AskCard.NOTIFY -> card(EyePose.LOOK, "Want a heads-up?", "If an app update ever confuses me, I can tell you once.", "Allow →", "Not now", {
                    if (!sample && Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
                }) { if (!sample) prefs.edit().putBoolean(NOTIFY_ASKED, true).apply(); render() }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(if (i == 0) 20 else 12) })
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        getSharedPreferences(OnboardingActivity.PREFS, MODE_PRIVATE).edit().putBoolean(NOTIFY_ASKED, true).apply() // answered = never asked again
        render()
    }

    /** One-tap battery exemption dialog (OQ-42 b), the battery list as a fallback. */
    @android.annotation.SuppressLint("BatteryLife")
    private fun requestBatteryExemption() {
        try { startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:$packageName"))) }
        catch (e: android.content.ActivityNotFoundException) { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
    }

    /** "See the day →": select that day in the chart (30 days if it's older than a week) and scroll to it. */
    private fun selectDay(d: LocalDate) {
        val back = java.time.temporal.ChronoUnit.DAYS.between(d, LocalDate.now()).toInt()
        rangeDays = if (back < 7) 7 else 30
        selected = rangeDays - 1 - back.coerceAtMost(rangeDays - 1)
        render()
        weekView?.let { v -> scroll?.post { scroll?.smoothScrollTo(0, v.top) } }
    }

    /** Asked-later card: small eyes, bold title, grey line, "Action →", optional underlined dismiss. */
    private fun card(pose: EyePose, title: String, line: String, action: String, dismiss: String?, onAction: () -> Unit, onDismiss: () -> Unit) =
        LinearLayout(this).apply {
            setPadding(dp(22), dp(20), dp(22), dp(20))
            background = GradientDrawable().apply { cornerRadius = dpf(22f); setColor(Color.parseColor("#111111")) }
            addView(EyesView(context).apply { this.pose = pose; importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO },
                LinearLayout.LayoutParams(dp(64), dp(35)).apply { marginEnd = dp(16) })
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(context).apply {
                    text = title; setTextColor(PRIMARY); setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
                    typeface = Brand.display(context, 800, 20); letterSpacing = -0.02f
                })
                addView(text(line, 14f, 400, Brand.GREY_BODY).apply { setLineSpacing(0f, 1.3f) }, wrap().apply { topMargin = dp(6) })
                addView(LinearLayout(context).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    addView(text(action, 14f, 700, PRIMARY).apply {
                        isClickable = true; isFocusable = true; minHeight = dp(40); gravity = Gravity.CENTER_VERTICAL; setOnClickListener { onAction() }
                    })
                    if (dismiss != null) addView(text(dismiss, 14f, 600, SECONDARY).apply {
                        paintFlags = paintFlags or android.graphics.Paint.UNDERLINE_TEXT_FLAG
                        isClickable = true; isFocusable = true; minHeight = dp(40); gravity = Gravity.CENTER_VERTICAL; setOnClickListener { onDismiss() }
                    }, wrap().apply { marginStart = dp(20) })
                }, wrap().apply { topMargin = dp(2) })
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }

    private fun selectedLine(days: List<DayTotal>, i: Int): String {
        val d = days[i]
        val date = d.date.format(DAY_SHORT) + if (i == days.lastIndex) " (today)" else ""
        return when {
            d.beforeStart -> "$date · no data yet"
            d.count == null -> "$date · Notch was off"
            timeMetric -> "$date · ${formatDuration(d.seconds ?: 0)}"
            else -> "$date · ${reels(d.count)}" + if (d.over) " · ${d.count - d.limit} over" else ""
        }
    }

    /** "When and where" (spec §4): busiest 2 hours with their share (P70), the 24-hour strip, app rows for the week range. */
    private fun whenWhereSection(stats: Stats, today: LocalDate) {
        val col = section()
        col.addView(label("WHEN AND WHERE"))
        val busiest = stats.busiest()
        busiest.headline?.let { col.addView(text(it, 22f, 900, PRIMARY).apply { setLineSpacing(0f, 1.3f) }.padTop(18)) }
        col.addView(HourStrip(this, busiest), LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(34)).apply { topMargin = dp(22) })
        col.addView(LinearLayout(this).apply {
            listOf("12 am", "6 am", "12 pm", "6 pm", "11 pm").forEachIndexed { i, l ->
                if (i > 0) addView(View(context), LinearLayout.LayoutParams(0, 1, 1f))
                addView(text(l, 11f, 600, TERTIARY))
            }
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        stats.split(today.minusDays(rangeDays - 1L)).entries.sortedByDescending { it.value.count }.forEachIndexed { i, (s, t) ->
            col.addView(LinearLayout(this).apply {
                addView(text(APP_NAMES.getValue(s), 15f, 700, PRIMARY), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(text("${reels(t.count)} · ${formatDuration(t.seconds)}", 15f, 600, SECONDARY))
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(if (i == 0) 36 else 12)
            })
        }
        column.addView(col)
    }

    /** "Daily limit: {limit}" outline button and the credits (spec §5). */
    private fun footer(limit: Int) {
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(0, dp(56), 0, dp(8)) }
        col.addView(text("Daily limit: $limit", 15f, 700, PRIMARY).apply {
            gravity = Gravity.CENTER; setPadding(dp(28), 0, dp(28), 0)
            background = GradientDrawable().apply { cornerRadius = dpf(24f); setStroke(dp(1), Color.parseColor("#333333")) }
            isClickable = true; isFocusable = true
            setOnClickListener { startActivity(Intent(context, LimitActivity::class.java)) }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)))
        col.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text("Made with ", 13f, 600, TERTIARY))
            addView(HeartView(this@StatsActivity), LinearLayout.LayoutParams(dp(13), dp(12)))
            addView(text(" by Mrigank, a recovering scroller.", 13f, 600, TERTIARY))
            contentDescription = "Made with love by Mrigank, a recovering scroller."
        }, wrap().apply { topMargin = dp(28) })
        col.addView(text("Now go outside.", 13f, 600, TERTIARY), wrap().apply { topMargin = dp(4) })
        column.addView(col)
    }

    // --- sample preview ---

    private fun samplePicker() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(0, 0, 0, dp(16))
        addView(text("Sample data for design review, not your numbers.", 12f, 600, SECONDARY))
        // Pills wrap into rows so every case is on screen (label-only test taps need them visible)
        val avail = resources.displayMetrics.widthPixels - dp(56)
        var row = LinearLayout(context); var used = 0
        addView(row, wrap().apply { topMargin = dp(8) })
        SampleCase.entries.forEach { c ->
            val p = pill(c.label, c == sampleCase) { sampleCase = c; selected = -1; render() }
            p.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
            if (used > 0 && used + dp(4) + p.measuredWidth > avail) {
                row = LinearLayout(context); used = 0; addView(row, wrap().apply { topMargin = dp(6) })
            }
            row.addView(p, wrap().apply { if (used > 0) marginStart = dp(4) })
            used += p.measuredWidth + if (used > 0) dp(4) else 0
        }
        addView(pill("Next day's line (${lineOfDay(LocalDate.now().toEpochDay() + sampleDayOffset, 3) + 1} of 3)", false) {
            sampleDayOffset++; render()
        }, wrap().apply { topMargin = dp(6) })
    }

    /**
     * The design's own sample month (Stats4.dc.html): 30 days, two days with Notch off, the last week 34, 45, off, 52,
     * 48, yesterday and today. Apps split 58 / 30 / 12 %. Every day's limit is 50. Reels per hour follow the design's
     * late-night pattern; the comparison uses [SAMPLE_NOW] (2:14 pm, as in the design), and yesterday's reels before
     * then are each case's "by this time yesterday" (better 41, same 31, worse 22, over 38; no yesterday: Notch off).
     */
    private fun sampleStats(today: LocalDate, case: SampleCase): Stats {
        val yesterday = when (case) { SampleCase.NO_YESTERDAY -> null; SampleCase.STREAK_BROKEN -> 55; else -> 48 }
        val todayCount = when (case) { SampleCase.OVER -> 51; SampleCase.FEW -> 3; else -> 33 }
        val week = listOf(34, 45, null, 52, 48, yesterday, todayCount)
        val weekMin = listOf(16, 21, null, 25, 23, yesterday?.let { 22 }, Math.round(todayCount * .48f))
        val thenByCase = mapOf(SampleCase.SAME to 31, SampleCase.WORSE to 22, SampleCase.OVER to 38, SampleCase.FEW to 4).withDefault { 41 }
        val nowQuarter = (SAMPLE_NOW.hour * 60 + SAMPLE_NOW.minute) / 15
        val quarters = mutableMapOf<String, IntArray>()
        val rows = mutableListOf<DayRow>(); val active = mutableSetOf<String>(); val limits = mutableMapOf<String, Int>()
        for (i in 0 until 30) {
            val d = today.minusDays(29L - i).toString()
            val (r, m) = when {
                i >= 23 -> week[i - 23] to weekMin[i - 23]
                i == 9 || i == 15 -> null to null
                i in 16..21 && case == SampleCase.WEEK_SAME -> 43 to 21       // the week before (back 8-14): same average
                else -> (28 + (i * 17) % 31).let { if (i in 16..21 && case == SampleCase.WEEK_MORE) it - 20 else it }
                    .let { it to Math.round(it * .48f) }
            }
            limits[d] = 50
            if (r == null || m == null) continue
            active += d
            quarters[d] = when (i) {
                29 -> spread(r, 0 until nowQuarter)                                  // today: all before now
                28 -> thenByCase.getValue(case).let { y -> spread(y, 0 until nowQuarter, spread(r - y, nowQuarter + 1 until 96)) }
                else -> IntArray(96).also { q -> SAMPLE_HOURS.indices.forEach { h -> q[h * 4] = r * SAMPLE_HOURS[h] / SAMPLE_HOURS.sum() } }
            }
            listOf(Surface.YOUTUBE to .58, Surface.CHROME to .30, Surface.INSTAGRAM to .12).forEach { (s, f) ->
                rows += DayRow(d, s, Math.round(r * f).toInt(), Math.round(m * 60 * f).toInt())
            }
        }
        val starts = when (case) {
            SampleCase.LOCKED -> today.minusDays(1); SampleCase.DAY_ONE -> today; SampleCase.BEFORE_START -> today.plusDays(1)
            else -> today.minusDays(29)
        }.toString()
        if (case == SampleCase.DAY_ONE) active.retainAll { it == today.toString() } // installed today: a partial first day
        return Stats(rows, active, today, starts, limits, todayLimit = 50, quarters = quarters)
    }

    /** [n] reels over quarters [range] (added to [into]), weighted by the design's hourly pattern; exact total. */
    private fun spread(n: Int, range: IntRange, into: IntArray = IntArray(96)) = into.also { q ->
        val w = range.map { SAMPLE_HOURS[it / 4] + 0.01 }; val sum = w.sum()
        val base = w.map { (n * it / sum).toInt() }
        val left = n - base.sum()
        val extra = w.indices.sortedByDescending { n * w[it] / sum - base[it] }.take(left).toSet()
        range.forEachIndexed { i, quarter -> q[quarter] += base[i] + if (i in extra) 1 else 0 }
    }

    enum class SampleCase(val label: String) {
        BETTER("Better"), SAME("Same"), WORSE("Worse"), OVER("Over limit"), NO_YESTERDAY("No yesterday"), FEW("Under 5 reels"),
        STREAK_BROKEN("Streak broken"), DAY_ONE("Day 1"), WEEK_MORE("Week: more"), WEEK_SAME("Week: same"), LOCKED("One full day"),
        ASLEEP("Notch is asleep"), CONFUSED("Notch might be confused"), BEFORE_START("Before data starts"),
        CARDS("Cards: battery + guess"), CARDS_NOTIFY("Card: notifications")
    }

    // --- small builders ---

    private fun section() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(64), 0, dp(64)) }

    private fun divider() = column.addView(View(this).apply { setBackgroundColor(DIVIDER) },
        LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)))

    private fun label(s: String) = text(s, 12f, 800, SECONDARY).apply { letterSpacing = .1f }

    /** Spec pill: 30dp tall, white with black text when selected, #161616 with grey text otherwise. */
    private fun pill(s: String, on: Boolean, onClick: (View) -> Unit) = text(s, 12f, 800, if (on) Color.BLACK else SECONDARY).apply {
        gravity = Gravity.CENTER; setPadding(dp(12), 0, dp(12), 0); minHeight = dp(30)
        background = GradientDrawable().apply { cornerRadius = dpf(15f); setColor(if (on) Color.WHITE else Color.parseColor("#161616")) }
        isClickable = true; isFocusable = true; isSelected = on
        contentDescription = if (on) "$s, selected" else s
        setOnClickListener { onClick(it) }
    }

    private fun text(s: String, sp: Float, weight: Int, color: Int) = TextView(this).apply {
        text = s; setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); setTextColor(color); typeface = weight(weight)
    }

    private fun TextView.padTop(v: Int) = apply { setPadding(paddingLeft, dp(v), paddingRight, paddingBottom) }
    private fun wrap() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun dp(v: Int) = (v * density).toInt()
    private fun dpf(v: Float) = v * density
    private fun reels(n: Int) = "$n ${if (n == 1) "reel" else "reels"}"

    companion object {
        const val SAMPLE = "sample"
        private const val GUESS_DONE = "guess_reveal_done"
        private const val NOTIFY_ASKED = "notify_asked"
        private val SAMPLE_NOW: LocalTime = LocalTime.of(14, 14)
        /** The design's sample reels per hour, 12 am to 11 pm (Stats4.dc.html). */
        private val SAMPLE_HOURS = intArrayOf(15, 9, 2, 0, 0, 0, 0, 1, 3, 2, 2, 3, 5, 4, 3, 3, 4, 5, 6, 7, 8, 9, 11, 16)
        private val APP_NAMES = mapOf(Surface.INSTAGRAM to "Instagram", Surface.YOUTUBE to "YouTube", Surface.CHROME to "Chrome")
        private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
        val DAY_SHORT: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
        // Spec colours: white text, grey inks, red; no blue (P69)
        const val PRIMARY = 0xFFFFFFFF.toInt()
        val LIGHT = Color.parseColor("#CFCFCF")
        val SECONDARY = Color.parseColor("#8A8A8A")
        val DIM = Color.parseColor("#6A6A6A")
        val TERTIARY = Color.parseColor("#5E5E5E")
        val RED = Color.parseColor("#FF453A")
        val RED_TEXT = Color.parseColor("#FF6B60")
        val DIVIDER = Color.parseColor("#1E1E1E")
        val TRACK_LOCKED = Color.parseColor("#2A2A2A")

        fun weight(w: Int): Typeface =
            if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, w, false)
            else if (w >= 700) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }
}

/**
 * 24-hour strip (spec §4): one segment per hour, brighter with more reels; the busiest window in red. Empty hours #161616.
 */
private class HourStrip(context: Context, private val b: Busiest) : View(context) {
    private val dp = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG); private val r = RectF()
    init {
        contentDescription = "Reels by hour, last 7 days. " + b.hours.withIndex().filter { it.value > 0 }
            .joinToString(". ") { "${hourLabel(it.index)}: ${it.value}" }.ifEmpty { "No reels yet." }
    }
    override fun onDraw(c: Canvas) {
        val gap = 2 * dp; val w = (width - gap * 23) / 24; val max = (b.hours.maxOrNull() ?: 0).coerceAtLeast(1)
        b.hours.forEachIndexed { h, v ->
            val inWindow = b.start != null && (h == b.start || h == (b.start + 1) % 24)
            paint.color = when {
                v == 0 -> Color.parseColor("#161616")
                inWindow -> Color.argb(((.35f + .65f * v / max) * 255).toInt(), 255, 107, 96)
                else -> Color.argb(((.12f + .6f * v / max) * 255).toInt(), 255, 255, 255)
            }
            r.set(h * (w + gap), 0f, h * (w + gap) + w, height.toFloat()); c.drawRoundRect(r, 3 * dp, 3 * dp, paint)
        }
    }
}

/** Two z's floating up and fading out (Stats.dc.html keyframes "zz": 2.4 s ease-out, the second 1.2 s behind). */
private class ZzzView(context: Context) : View(context) {
    var time = 0L; set(v) { field = v; invalidate() }
    private val dp = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#9A9A9A"); typeface = StatsActivity.weight(800) }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(c: Canvas) {
        z(c, time, 18f, 0f, 40f); z(c, time - 1200, 14f, 12f, 34f)
    }
    /** Keyframes: 0% at rest and invisible, 20% fully visible, 100% moved (+14, -26) and gone. */
    private fun z(c: Canvas, t: Long, sp: Float, x: Float, y: Float) {
        val f = Math.floorMod(t, 2400L) / 2400f
        val move = Bezier.EASE_OUT.at(f)
        paint.alpha = ((if (f < .2f) f / .2f else 1f - (f - .2f) / .8f) * 255).toInt().coerceIn(0, 255)
        paint.textSize = sp * dp
        c.drawText("z", (x + 14 * move) * dp, (y - 26 * move) * dp, paint)
    }
    companion object { const val STATIC_T = 700L } // with Remove animations: both z's visible, part-way up
}

/** Streak dots (spec §1): white = under, red = over, dashed = Notch off / no data, ring = today; day letters under. */
private class StreakDots(context: Context, private val dots: List<Pair<LocalDate, StreakDot>>) : View(context) {
    private val dp = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val letter = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10 * dp; textAlign = Paint.Align.CENTER; typeface = StatsActivity.weight(800) }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO } // the box's description covers it
    override fun onDraw(c: Canvas) {
        val r = 7 * dp
        dots.forEachIndexed { i, (date, state) ->
            val cx = i * 22 * dp + r; val cy = r
            when (state) {
                StreakDot.UNDER -> { fill.color = Color.WHITE; c.drawCircle(cx, cy, r, fill) }
                StreakDot.OVER -> { fill.color = StatsActivity.RED; c.drawCircle(cx, cy, r, fill) }
                StreakDot.OFF -> {
                    ring.strokeWidth = 1.5f * dp; ring.color = Color.parseColor("#555555"); ring.pathEffect = DashPathEffect(floatArrayOf(2 * dp, 2 * dp), 0f)
                    c.drawCircle(cx, cy, r - .75f * dp, ring)
                }
                StreakDot.TODAY -> { ring.strokeWidth = 2 * dp; ring.color = Color.WHITE; ring.pathEffect = null; c.drawCircle(cx, cy, r - dp, ring) }
            }
            letter.color = if (state == StreakDot.TODAY) Color.WHITE else StatsActivity.TERTIARY
            c.drawText(date.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, Locale.ENGLISH), cx, 2 * r + 6 * dp + 10 * dp, letter)
        }
    }
}

/** Week-over-week badge (spec §3): #1A1A1A circle with a white arrow, down = fewer. */
private class ArrowBadge(context: Context, private val down: Boolean) : View(context) {
    private val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1A1A1A") }
    private val arrow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 2f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
    }
    private val path = Path().apply { moveTo(8f, 3f); lineTo(8f, 13f); moveTo(3.5f, 8.5f); lineTo(8f, 13f); lineTo(12.5f, 8.5f) }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(c: Canvas) {
        c.drawCircle(width / 2f, height / 2f, width / 2f, bg)
        val s = resources.displayMetrics.density
        c.save(); c.translate(width / 2f - 8 * s, height / 2f - 8 * s); c.scale(s, s)
        if (!down) c.scale(1f, -1f, 8f, 8f)
        c.drawPath(path, arrow); c.restore()
    }
}

/** Rounded progress bar: track #222 (or [track]), fill [fraction] in [color]. */
private class ProgressBarView(context: Context, private val fraction: Float, color: Int, track: Int = Color.parseColor("#222222")) : View(context) {
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = track }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private val r = RectF()
    override fun onDraw(c: Canvas) {
        val rad = height / 2f
        r.set(0f, 0f, width.toFloat(), height.toFloat()); c.drawRoundRect(r, rad, rad, trackPaint)
        if (fraction > 0f) { r.right = width * fraction; c.drawRoundRect(r, rad, rad, fillPaint) }
    }
}

/** The small red heart in the credits (the spec's SVG path, viewBox 24×22), drawn, not an emoji. */
private class HeartView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = StatsActivity.RED }
    private val path = Path().apply {
        moveTo(12f, 21f); cubicTo(5f, 15.5f, 1f, 12f, 1f, 7f); cubicTo(1f, 3.7f, 3.6f, 1f, 6.8f, 1f)
        cubicTo(9f, 1f, 10.9f, 2.3f, 12f, 4.1f); cubicTo(13.1f, 2.3f, 15f, 1f, 17.2f, 1f)
        cubicTo(20.4f, 1f, 23f, 3.7f, 23f, 7f); cubicTo(23f, 12f, 19f, 15.5f, 12f, 21f); close()
    }
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(c: Canvas) { c.save(); c.scale(width / 24f, height / 22f); c.drawPath(path, paint); c.restore() }
}

/**
 * One bar chart (spec §3): light bars, red when over that day's limit, dashed outline for no-data days, a thin dashed
 * red line at today's limit in Reels mode (OQ-39), non-selected bars dimmed, tap to select (drags scroll the page).
 * A zero day gets a 4dp stub, so it differs from a no-data day. 30-day view labels every 5th day.
 */
private class WeekChart(
    context: Context,
    private val days: List<DayTotal>,
    private val time: Boolean,
    private val limit: Int,
    private var selected: Int,
    private val onSelect: (Int) -> Unit,
) : View(context) {
    private val dp = resources.displayMetrics.density
    private val wide = days.size <= 7
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val off = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp; color = Color.parseColor("#444444"); pathEffect = DashPathEffect(floatArrayOf(3 * dp, 3 * dp), 0f)
    }
    private val limitPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = dp; color = StatsActivity.RED_TEXT; pathEffect = DashPathEffect(floatArrayOf(4 * dp, 3 * dp), 0f)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11 * dp; textAlign = Paint.Align.CENTER }
    private val path = Path(); private val r = RectF()

    init {
        contentDescription = days.joinToString(". ") { d ->
            d.date.format(StatsActivity.DAY_SHORT) + ": " + when {
                d.count == null -> if (d.beforeStart) "no data" else "Notch was off"
                time -> formatDuration(d.seconds ?: 0)
                else -> "${d.count} reels" + if (d.over) ", over the limit" else ""
            }
        }
    }

    private fun value(d: DayTotal): Float? = if (time) d.seconds?.let { it / 60f } else d.count?.toFloat()

    override fun onDraw(c: Canvas) {
        val chartH = 150 * dp; val base = chartH
        val max = maxOf(days.mapNotNull(::value).maxOrNull() ?: 0f, if (time) 0f else limit.toFloat()).coerceAtLeast(1f) * 1.08f
        val gap = (if (wide) 12 else 3) * dp
        val w = (width - gap * (days.size - 1)) / days.size
        val top = (if (wide) 6 else 2) * dp; val bottom = 2 * dp
        days.forEachIndexed { i, d ->
            val x = i * (w + gap)
            val alpha = if (i == selected) 255 else 115
            val v = value(d)
            if (v == null) {
                r.set(x + dp / 2, base - 54 * dp, x + w - dp / 2, base - dp / 2)
                off.alpha = alpha; c.drawRoundRect(r, top, top, off)
            } else {
                val h = maxOf(4 * dp, v / max * chartH)
                r.set(x, base - h, x + w, base)
                path.reset(); path.addRoundRect(r, floatArrayOf(top, top, top, top, bottom, bottom, bottom, bottom), Path.Direction.CW)
                bar.color = if (d.over) StatsActivity.RED else Color.parseColor("#E8E8E8"); bar.alpha = alpha
                c.drawPath(path, bar)
            }
            val label = if (wide) d.date.format(DOW) else if (i % 5 == 4 || i == days.lastIndex) d.date.dayOfMonth.toString() else null
            if (label != null) {
                labelPaint.color = if (i == selected) Color.WHITE else StatsActivity.TERTIARY
                labelPaint.typeface = StatsActivity.weight(if (i == selected) 800 else 500)
                c.drawText(label, x + w / 2, height - 3 * dp, labelPaint)
            }
        }
        if (!time) {
            val y = base - limit / max * chartH
            path.reset(); path.moveTo(0f, y); path.lineTo(width.toFloat(), y); c.drawPath(path, limitPaint)
        }
    }

    private var downX = 0f; private var downY = 0f; private var sliding = false
    private val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop

    /**
     * Tap a day, or slide sideways across days (P81: a light tick per day). A vertical drag stays a page scroll:
     * the scroll view takes it (CANCEL) unless the finger first moved sideways.
     */
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; sliding = false }
            MotionEvent.ACTION_MOVE -> {
                if (!sliding && kotlin.math.abs(e.x - downX) > slop && kotlin.math.abs(e.x - downX) > kotlin.math.abs(e.y - downY)) {
                    sliding = true; parent.requestDisallowInterceptTouchEvent(true)
                }
                if (sliding) select(e.x)
            }
            MotionEvent.ACTION_UP -> { if (!sliding) select(e.x); performClick() }
        }
        return true
    }

    private fun select(x: Float) {
        val i = (x / (width.toFloat() / days.size)).toInt().coerceIn(0, days.lastIndex)
        if (i != selected) { selected = i; onSelect(i); invalidate(); Haptics.tick(this) }
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    private companion object { val DOW: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH) }
}
