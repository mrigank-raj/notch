package com.mrigank.notch

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate

/**
 * First-run onboarding (M8; P21, P76; docs/ONBOARDING_PLAN.md). Same look as the stats screen: black, the pill's eyes,
 * one title, one grey line, one white button. Progress lives in the settings file, so leaving for Android's settings
 * (or the process dying there) picks up at the same step. Done once = never shown again (unless "Show onboarding").
 */
class OnboardingActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: android.content.SharedPreferences
    private lateinit var column: LinearLayout
    private var eyes: EyesView? = null
    private var mood = Mood.UNBOTHERED
    private var limit = LimitRules.DEFAULT
    private val density get() = resources.displayMetrics.density

    private val frame = object : Runnable {
        override fun run() { eyes?.pose = MoodMotion.eyes(mood, SystemClock.uptimeMillis()); handler.postDelayed(this, 33) }
    }
    private val poll = object : Runnable { // the test step: wait for the pill
        override fun run() { if (step() == OnboardingStep.TEST) render(); handler.postDelayed(this, 1000) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(PLAN, null) == null) start()
        limit = LimitStore(this).limits(LocalDate.now().toString()).let { it.pending ?: it.standing } // the every-day limit, incl. a pending raise
        column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.BLACK); isFillViewport = true
            addView(column)
            setOnApplyWindowInsetsListener { v, insets ->
                @Suppress("DEPRECATION")
                v.setPadding(dp(28), dp(16) + insets.systemWindowInsetTop, dp(28), dp(32) + insets.systemWindowInsetBottom)
                insets
            }
        })
    }

    override fun onResume() {
        super.onResume()
        // Coming back from Android's settings: move on if the thing is done (P76)
        when (step()) {
            OnboardingStep.ACCESSIBILITY, OnboardingStep.BLOCKED ->
                when (val s = afterAccessibility(serviceOn(), prefs.getBoolean(WENT_TO_SETTINGS, false), Build.VERSION.SDK_INT)) {
                    null -> next(OnboardingStep.ACCESSIBILITY)
                    OnboardingStep.BLOCKED -> go(s)
                    else -> {}
                }
            OnboardingStep.BATTERY -> if (batteryExempt()) next(OnboardingStep.BATTERY)
            else -> {}
        }
        render()
        handler.post(poll)
    }

    override fun onPause() { super.onPause(); handler.removeCallbacksAndMessages(null) }

    // --- progress ---

    private fun start() {
        val plan = onboardingPlan(serviceOn(), batteryExempt(), askNotify())
        prefs.edit().putString(PLAN, plan.joinToString(",")).putString(STEP, plan.first().name)
            .remove(WENT_TO_SETTINGS).remove(TEST_SINCE).apply()
    }

    private fun plan() = prefs.getString(PLAN, "")!!.split(",").filter { it.isNotEmpty() }.map(OnboardingStep::valueOf)
    private fun step() = OnboardingStep.valueOf(prefs.getString(STEP, OnboardingStep.WELCOME.name)!!)
    private fun go(s: OnboardingStep) {
        prefs.edit().putString(STEP, s.name).apply()
        if (s == OnboardingStep.TEST && !prefs.contains(TEST_SINCE)) prefs.edit().putLong(TEST_SINCE, System.currentTimeMillis()).apply()
    }
    /** The step after [from] in the plan (BLOCKED continues like ACCESSIBILITY). */
    private fun next(from: OnboardingStep) {
        val p = plan(); val i = p.indexOf(if (from == OnboardingStep.BLOCKED) OnboardingStep.ACCESSIBILITY else from)
        go(p.getOrElse(i + 1) { OnboardingStep.TEST })
        render()
    }

    private fun serviceOn() = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        ?.split(':')?.any { it.startsWith("$packageName/") } == true
    private fun batteryExempt() = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
    private fun askNotify() = Build.VERSION.SDK_INT >= 33 && !prefs.getBoolean(NOTIFY_ASKED, false) &&
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    /** The service records when the pill last appeared (P76); the test passes once it appears after the test began. */
    private fun pillSeen() = prefs.getLong(PILL_SHOWN_AT, 0) > prefs.getLong(TEST_SINCE, Long.MAX_VALUE)

    // --- screens (copy approved in P76) ---

    private fun render() {
        column.removeAllViews()
        val s = step(); val p = plan()
        val n = p.indexOf(if (s == OnboardingStep.BLOCKED) OnboardingStep.ACCESSIBILITY else s) + 1
        column.addView(text("Step $n of ${p.size}", 13f, 600, StatsActivity.SECONDARY).apply { gravity = Gravity.START },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        when (s) {
            OnboardingStep.WELCOME -> screen(Mood.SIDE_EYE, "Hi. I'm Notch.",
                "I count every reel and short you swipe, and sit at the top of your screen while you do. Nothing leaves your phone.") {
                button("Let's go") { next(s) }
            }
            OnboardingStep.LIMIT -> screen(Mood.UNBOTHERED, "How many reels a day?",
                "Pick a number you'd be fine with. I'll start giving you looks as you get close, and tell you when you're over.") {
                limitPicker()
                small("You can change it later. Lowering applies right away; raising waits until tomorrow.")
                button("Set limit") { saveLimit(); next(s) }
            }
            OnboardingStep.ACCESSIBILITY -> screen(Mood.SIDE_EYE, "Let me see the screen",
                "Notch uses Android's accessibility access to notice when a reel changes. It doesn't read your messages, collect personal data or send anything anywhere.") {
                small("Tap Open settings, find Notch, and turn it on.")
                small("Android will warn you that Notch can see your screen. That's how I notice a reel changing. I only look at Instagram, YouTube and Chrome.")
                button("Open settings") { openAccessibility() }
            }
            OnboardingStep.BLOCKED -> screen(Mood.REALLY, "Android blocked it? Here's the fix",
                "Notch didn't come from the Play Store, so Android hides one switch until you allow it.") {
                guide(listOf("Tap Open App info.", "Tap ⋮ in the top-right corner, then Allow restricted settings.",
                    "Come back and tap Open settings to turn Notch on."))
                button("Open App info") {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                }
                quiet("Open settings") { openAccessibility() }
            }
            OnboardingStep.BATTERY -> screen(Mood.EYE_ROLL, "Don't let your phone put me to sleep",
                "Some phones switch off apps like Notch to save battery, and then nothing gets counted.") {
                small("On Xiaomi, Realme, Oppo and similar phones, also turn on Autostart for Notch in Settings.")
                button("Keep Notch running") { requestBatteryExemption() }
                quiet("Not now") { next(s) }
            }
            OnboardingStep.NOTIFY -> screen(Mood.UNBOTHERED, "One notification. Only if I'm confused.",
                "If an app update stops me from counting, I'll tell you once that day. That's the only notification I send.") {
                button("Allow") { if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1) else next(s) }
                quiet("No thanks") { prefs.edit().putBoolean(NOTIFY_ASKED, true).apply(); next(s) }
            }
            OnboardingStep.TEST -> if (pillSeen()) screen(Mood.SIDE_EYE, "There you are.", "That's me. I'll be counting.") {
                small("Tip: tap me anytime to see today's numbers.")
                button("See my stats") { finishOnboarding() }
            } else screen(Mood.UNBOTHERED, "Now open a reel",
                "Open Reels in Instagram, Shorts in YouTube, or a reel in Chrome. When you see me at the top of the screen, you're done.") {
                small("Waiting for your first reel…")
                small("Don't see me? Check that Notch is on in Accessibility.")
                quiet("Open settings") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }
        }
        handler.removeCallbacks(frame)
        if (Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) eyes?.pose = EyePose.static(mood)
        else handler.post(frame)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        prefs.edit().putBoolean(NOTIFY_ASKED, true).apply() // asked once, whatever the answer (E25)
        if (step() == OnboardingStep.NOTIFY) next(OnboardingStep.NOTIFY)
    }

    private fun openAccessibility() {
        prefs.edit().putBoolean(WENT_TO_SETTINGS, true).apply()
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    /** One-tap system dialog (P76, OQ-42 b). Falls back to the battery list if a phone doesn't support it. */
    @SuppressLint("BatteryLife")
    private fun requestBatteryExemption() {
        try {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        } catch (e: android.content.ActivityNotFoundException) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    /** First limit applies now; on a phone that already had one, the usual rules apply (raising waits, P11). */
    private fun saveLimit() {
        val store = LimitStore(this); val d = LocalDate.now().toString()
        store.save(if (store.hasLimit()) store.limits(d).setStanding(limit, d) else LimitState(standing = limit))
    }

    private fun finishOnboarding() {
        prefs.edit().putBoolean(DONE, true).remove(STEP).remove(PLAN).remove(WENT_TO_SETTINGS).remove(TEST_SINCE).apply()
        startActivity(Intent(this, StatsActivity::class.java)); finish()
    }

    // --- building blocks ---

    private fun screen(m: Mood, title: String, body: String, rest: LinearLayout.() -> Unit) {
        mood = m
        val e = EyesView(this).apply { pose = EyePose.static(m); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
        eyes = e
        column.addView(e, LinearLayout.LayoutParams(dp(168), dp(92)).apply { topMargin = dp(72) })
        column.addView(text(title, 24f, 900, StatsActivity.PRIMARY).apply { gravity = Gravity.CENTER }, wrapW().apply { topMargin = dp(28) })
        column.addView(text(body, 15f, 500, StatsActivity.SECONDARY).apply { gravity = Gravity.CENTER; setLineSpacing(0f, 1.3f) },
            wrapW().apply { topMargin = dp(12) })
        column.rest()
    }

    private fun LinearLayout.small(s: String) = addView(text(s, 13f, 500, StatsActivity.SECONDARY).apply {
        gravity = Gravity.CENTER; setLineSpacing(0f, 1.3f)
    }, wrapW().apply { topMargin = dp(16) })

    private fun LinearLayout.button(s: String, onClick: () -> Unit) = addView(text(s, 16f, 800, Color.BLACK).apply {
        gravity = Gravity.CENTER; setPadding(dp(28), 0, dp(28), 0)
        background = GradientDrawable().apply { cornerRadius = 24 * density; setColor(Color.WHITE) }
        isClickable = true; isFocusable = true; setOnClickListener { onClick() }
    }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)).apply { topMargin = dp(32) })

    private fun LinearLayout.quiet(s: String, onClick: () -> Unit) = addView(text(s, 15f, 700, StatsActivity.SECONDARY).apply {
        gravity = Gravity.CENTER; setPadding(dp(16), 0, dp(16), 0)
        isClickable = true; isFocusable = true; setOnClickListener { onClick() }
    }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(44)).apply { topMargin = dp(8) })

    /** The restricted-settings guide: numbered rows. */
    private fun LinearLayout.guide(steps: List<String>) = steps.forEachIndexed { i, s ->
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text("${i + 1}", 13f, 900, Color.BLACK).apply {
                gravity = Gravity.CENTER
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
            }, LinearLayout.LayoutParams(dp(24), dp(24)))
            addView(text(s, 15f, 600, StatsActivity.LIGHT), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(12) })
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply { cornerRadius = 16 * density; setColor(Color.parseColor("#111111")) }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(if (i == 0) 24 else 8) })
    }

    /** − {limit} + in steps of 5 (P10 range). */
    private fun LinearLayout.limitPicker() = addView(LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        val value = text("$limit", 64f, 900, StatsActivity.PRIMARY).apply { gravity = Gravity.CENTER; minWidth = dp(140) }
        fun round(label: String, up: Boolean) = text(label, 26f, 800, StatsActivity.PRIMARY).apply {
            gravity = Gravity.CENTER; contentDescription = if (up) "More reels" else "Fewer reels"
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.parseColor("#1A1A1A")) }
            isClickable = true; isFocusable = true
            setOnClickListener { limit = nudgeLimit(limit, up); value.text = "$limit"; value.contentDescription = "$limit reels a day" }
        }
        addView(round("−", false), LinearLayout.LayoutParams(dp(52), dp(52)))
        addView(value, wrapW())
        addView(round("+", true), LinearLayout.LayoutParams(dp(52), dp(52)))
    }, wrapW().apply { topMargin = dp(28) })

    private fun text(s: String, sp: Float, weight: Int, color: Int) = TextView(this).apply {
        text = s; setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); setTextColor(color); typeface = StatsActivity.weight(weight)
    }
    private fun wrapW() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun dp(v: Int) = (v * density).toInt()

    companion object {
        const val PREFS = "notch_settings"
        const val DONE = "onboarding_done"
        const val PILL_SHOWN_AT = "pill_shown_at"
        private const val STEP = "onboarding_step"
        private const val PLAN = "onboarding_plan"
        private const val WENT_TO_SETTINGS = "onboarding_went_to_settings"
        private const val TEST_SINCE = "onboarding_test_since"
        private const val NOTIFY_ASKED = "notify_asked"

        fun done(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(DONE, false)

        /** Debug "Show onboarding" (P76): start over from step 1. */
        fun restart(c: Context) {
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(DONE).remove(STEP).remove(PLAN)
                .remove(WENT_TO_SETTINGS).remove(TEST_SINCE).apply()
            c.startActivity(Intent(c, OnboardingActivity::class.java))
        }
    }
}
