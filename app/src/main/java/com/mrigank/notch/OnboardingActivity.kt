package com.mrigank.notch

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.time.LocalDate

/**
 * Onboarding (P77, P78; ONBOARDING_LIMIT_DAYONE_SPEC.md, Onboarding.dc.html): 3 screens and one permission.
 * 1/3 the hook (guess yesterday), 2/3 accessibility (with the "Android blocked me." detour), 3/3 wait for the pill,
 * then Done. Progress is kept in the settings file, so leaving for Android's settings resumes at the same screen.
 * [PREVIEW] (debug "Onboarding preview") walks every screen in order with no side effects: nothing stored, no settings.
 */
class OnboardingActivity : StyledActivity() {

    private lateinit var prefs: android.content.SharedPreferences
    private val preview get() = intent.getBooleanExtra(PREVIEW, false)
    private var previewStep = OnboardingStep.HOOK
    private var guess = GUESS_START
    private var showHelp = false

    private val poll = object : Runnable { // 3/3: wait for the pill
        override fun run() {
            if (!preview && step() == OnboardingStep.TEST && pillSeen()) { go(OnboardingStep.DONE); render(); Haptics.success(this@OnboardingActivity) }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!preview && prefs.getString(STEP, null).let { it == null || runCatching { OnboardingStep.valueOf(it) }.isFailure }) {
            go(OnboardingStep.HOOK) // fresh, or a step name left over from the old 6-step flow
        }
    }

    override fun onResume() {
        super.onResume()
        if (!preview) when (step()) {
            OnboardingStep.ACCESS, OnboardingStep.BLOCKED ->
                when (val s = afterAccessibility(serviceOn(), prefs.getBoolean(WENT_TO_SETTINGS, false), Build.VERSION.SDK_INT)) {
                    null -> go(nextStep(step(), true))
                    OnboardingStep.BLOCKED -> go(s)
                    else -> {}
                }
            OnboardingStep.TEST -> if (pillSeen()) { go(OnboardingStep.DONE); Haptics.success(this) } // "There you are." (P81)
            else -> {}
        }
        render()
        handler.post(poll)
    }

    // --- progress ---

    private fun step() = if (preview) previewStep else OnboardingStep.valueOf(prefs.getString(STEP, OnboardingStep.HOOK.name)!!)
    private fun go(s: OnboardingStep) {
        if (preview) { previewStep = s; return }
        prefs.edit().putString(STEP, s.name).apply()
        if (s == OnboardingStep.TEST && !prefs.contains(TEST_SINCE)) prefs.edit().putLong(TEST_SINCE, System.currentTimeMillis()).apply()
    }
    private fun advance(from: OnboardingStep) {
        go(if (preview) PREVIEW_ORDER.getOrElse(PREVIEW_ORDER.indexOf(from) + 1) { OnboardingStep.DONE } else nextStep(from, serviceOn()))
        showHelp = false; render()
    }

    private fun serviceOn() = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
        ?.split(':')?.any { it.startsWith("$packageName/") } == true
    /** The service records when the pill appears (E85); 3/3 passes once it appeared after 3/3 began. */
    private fun pillSeen() = prefs.getLong(PILL_SHOWN_AT, 0) > prefs.getLong(TEST_SINCE, Long.MAX_VALUE)

    // --- screens (copy: P77 spec, P78) ---

    private fun render() {
        column.removeAllViews(); clearOverlays(); extraFrame = null
        val s = step()
        topBar(step = s.number?.let { "$it/3" })
        when (s) {
            OnboardingStep.HOOK -> hook()
            OnboardingStep.ACCESS -> access()
            OnboardingStep.BLOCKED -> blocked()
            OnboardingStep.TEST -> test()
            OnboardingStep.DONE -> done()
        }
    }

    /** 1/3: guess yesterday. Stores one number (P77). */
    private fun hook() {
        peek(EyePose.static(Mood.SIDE_EYE)) { t -> MoodMotion.eyes(Mood.SIDE_EYE, t) }
        headline("Quick\nquestion.")
        body("How many reels and shorts do you think you watched yesterday?")
        val number = display("$guess", 96f, 800).apply { letterSpacing = -4f / 96f }
        val note = sans(guessReaction(guess), 15f, 600, Brand.GREY)
        column.addView(LinearLayout(this).apply {
            gravity = Gravity.BOTTOM
            addView(number); addView(note, lp().apply { marginStart = dp(12); bottomMargin = dp(10) })
        }, lp(top = 34))
        column.addView(RulerPicker(this, GUESS_MIN, GUESS_MAX, guess) { guess = it; number.text = "$it"; note.text = guessReaction(it) }.apply {
            describe = { "Your guess, $it reels yesterday" }
        }, lp(top = 18, width = ViewGroup.LayoutParams.MATCH_PARENT))
        spacer()
        action("Lock it in", "I'll tell you the real number tomorrow.") {
            Haptics.confirm(column) // P81
            if (!preview) prefs.edit().putInt(GUESS, guess).apply()
            advance(OnboardingStep.HOOK)
        }
    }

    /** 2/3: the one ask. A tilted mock of the pill on a reel instead of the eyes. */
    private fun access() {
        peek(null)
        val mock = PillMock(this)
        overlay(mock, 170, 112, 92, 22)
        extraFrame = { t -> mock.tick(t) }
        headline("Let me watch\nwith you.", topDp = 200)
        body("To spot each new reel I need Android's accessibility access. I only look at Instagram, YouTube and Chrome. Nothing leaves your phone.")
        aside("* Android will warn you that I can see your screen. Sounds scary, it's normal for apps like me.", topDp = 22)
        spacer()
        action("Turn me on", "Takes about 20 seconds.") { if (preview) advance(OnboardingStep.ACCESS) else openAccessibility() }
    }

    /** 2/3 detour: shown when the user comes back and Notch still isn't on. */
    private fun blocked() {
        peek(EyePose.static(Mood.EYE_ROLL))
        headline("Android\nblocked me.")
        body("It does that to apps from outside the Play Store. Two taps fix it.")
        val first = SpannableStringBuilder("Open App info, tap ").apply {
            bold("⋮"); append(" at the top right, then "); bold("Allow restricted settings"); append(".")
        }
        numbered(1, first, top = 30)
        numbered(2, "Come back and try again.", top = 18)
        spacer()
        action("Open App info") {
            if (preview) advance(OnboardingStep.BLOCKED)
            else startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
        column.addView(underlined("Try again") { if (!preview) openAccessibility() }, lp(top = 18))
    }

    /** 3/3: the magic moment. Moves on by itself when the pill first shows. */
    private fun test() {
        peek(EyePose.LOOK) { t -> MoodMotion.lookAround(t) }
        headline("Now open\nany reel.")
        body("I'll pop up at the top of your screen. That's how you'll know it worked.")
        listOf("Instagram Reels", "YouTube Shorts", "Reels in Chrome").forEachIndexed { i, s ->
            column.addView(display(s, 24f, 600, Brand.GREY_LABEL, opsz = 24).apply { letterSpacing = -0.017f }, lp(top = if (i == 0) 30 else 6))
        }
        spacer()
        val spinner = Spinner(this)
        extraFrame = { t -> spinner.angle = (t % 900) * 360f / 900 }
        column.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(spinner, LinearLayout.LayoutParams(dp(16), dp(16)))
            addView(sans("Waiting for your first reel", 15f, 600, Brand.GREY), lp().apply { marginStart = dp(12) })
        }, lp(top = 24))
        if (showHelp) {
            column.addView(sans("Check that Notch is on in Accessibility.", 15f, 500, Brand.GREY_BODY), lp(top = 18))
            column.addView(underlined("Open settings") { if (!preview) startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }, lp(top = 4))
        } else {
            column.addView(underlined("I don't see it") { showHelp = true; render() }, lp(top = 18))
        }
        if (preview) column.addView(underlined("Next screen (preview)") { advance(OnboardingStep.TEST); Haptics.success(this) }, lp(top = 4))
    }

    /** Done: default limit with Change, and tomorrow's payoff. */
    private fun done() {
        peek(EyePose.static(Mood.SIDE_EYE)) { t -> MoodMotion.eyes(Mood.SIDE_EYE, t) }
        headline("There\nyou are.", sp = 54f)
        body("I'll count every reel from now on. Tap me anytime to see today.")
        val limit = LimitStore(this).limits(LocalDate.now().toString()).let { it.pending ?: it.standing }
        val g = if (preview) GUESS_START else prefs.getInt(GUESS, GUESS_START)
        row("Daily limit", "$limit reels", top = 30) {
            underlined("Change", Brand.GREY_BODY) { if (!preview) startActivity(Intent(this, LimitActivity::class.java)) }
        }
        row("Tomorrow", "Your guess ($g) vs reality")
        hairline(0)
        spacer()
        action("See my stats") {
            if (preview) { finish(); return@action }
            prefs.edit().putBoolean(DONE, true).remove(STEP).remove(WENT_TO_SETTINGS).remove(TEST_SINCE).apply()
            startActivity(Intent(this, StatsActivity::class.java)); finish()
        }
    }

    // --- pieces ---

    private fun openAccessibility() {
        prefs.edit().putBoolean(WENT_TO_SETTINGS, true).apply()
        startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    }

    private fun action(label: String, line: String? = null, onClick: () -> Unit) =
        column.addView(ArrowAction(this).apply { set(label, line); setOnClickListener { onClick() } }, lp(top = 24, width = ViewGroup.LayoutParams.MATCH_PARENT))

    private fun SpannableStringBuilder.bold(s: String) {
        val start = length; append(s)
        setSpan(StyleSpan(Typeface.BOLD), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        setSpan(ForegroundColorSpan(Color.WHITE), start, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    /** Blocked-screen step: a big dim number and the instruction. */
    private fun numbered(n: Int, text: CharSequence, top: Int) = column.addView(LinearLayout(this).apply {
        isBaselineAligned = false // baseline alignment cut off the second line of a two-line step (found on NP1)
        addView(display("$n", 30f, 800, Brand.DISABLED, opsz = 30), LinearLayout.LayoutParams(dp(22), ViewGroup.LayoutParams.WRAP_CONTENT))
        addView(sans("", 16f, 400, Color.parseColor("#CFCFCF")).apply { this.text = text; setLineSpacing(0f, 1.3f) },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(16); topMargin = dp(6) })
    }, lp(top = top, width = ViewGroup.LayoutParams.MATCH_PARENT))

    /** Done-screen row with a hairline above: grey label left, value (and an optional action) right. */
    private fun row(label: String, value: String, top: Int = 0, extra: (() -> View)? = null) {
        hairline(top)
        column.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(16), 0, dp(16))
            addView(sans(label, 14f, 600, Brand.GREY_DIM), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(display(value, 20f, 800, opsz = 20))
            extra?.let { addView(it(), lp().apply { marginStart = dp(14) }) }
        }, lp(width = ViewGroup.LayoutParams.MATCH_PARENT))
    }

    companion object {
        const val PREFS = "notch_settings"
        const val DONE = "onboarding_done"
        const val PILL_SHOWN_AT = "pill_shown_at"
        /** The one number onboarding stores (P77): the user's guess for the reveal card. */
        const val GUESS = "onboarding_guess"
        const val PREVIEW = "preview"
        private const val STEP = "onboarding_step"
        private const val WENT_TO_SETTINGS = "onboarding_went_to_settings"
        private const val TEST_SINCE = "onboarding_test_since"
        private val PREVIEW_ORDER = listOf(OnboardingStep.HOOK, OnboardingStep.ACCESS, OnboardingStep.BLOCKED, OnboardingStep.TEST, OnboardingStep.DONE)

        fun done(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(DONE, false)

        /** Debug "Show onboarding": start the real flow over from 1/3. */
        fun restart(c: Context) {
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(DONE).remove(STEP)
                .remove(WENT_TO_SETTINGS).remove(TEST_SINCE).remove("onboarding_plan").apply()
            c.startActivity(Intent(c, OnboardingActivity::class.java))
        }

        /** Debug "Onboarding preview": every screen in order, nothing stored. */
        fun preview(c: Context) = c.startActivity(Intent(c, OnboardingActivity::class.java).putExtra(PREVIEW, true))
    }
}

/** 2/3's visual (Onboarding.dc.html): a small reel tilted -4°, the pill with calm eyes and "12" on top. */
private class PillMock(context: Context) : FrameLayout(context) {
    private val dp = resources.displayMetrics.density
    private val eyes = EyesView(context)
    init {
        rotation = -4f; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        background = GradientDrawable().apply { cornerRadius = 16 * dp; setColor(Color.parseColor("#2E3A33")) }
        clipToOutline = true
        addView(View(context).apply { background = GradientDrawable().apply { cornerRadius = 10 * dp; setColor(Color.parseColor("#3E4D44")) } },
            LayoutParams((110 * dp).toInt(), (52 * dp).toInt()).apply { leftMargin = (30 * dp).toInt(); topMargin = (46 * dp).toInt() })
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding((7 * dp).toInt(), 0, (9 * dp).toInt(), 0)
            background = GradientDrawable().apply { cornerRadius = 12 * dp; setColor(Color.BLACK) }
            addView(eyes, LinearLayout.LayoutParams((36 * dp).toInt(), (20 * dp).toInt()))
            addView(TextView(context).apply {
                text = "12"; setTextColor(Color.WHITE); setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f); typeface = StatsActivity.weight(900)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = (5 * dp).toInt() })
        }, LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (24 * dp).toInt(), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = (10 * dp).toInt() })
        eyes.pose = EyePose.static(Mood.UNBOTHERED)
    }
    fun tick(t: Long) { eyes.pose = if (t == 0L) EyePose.static(Mood.UNBOTHERED) else MoodMotion.eyes(Mood.UNBOTHERED, t) }
}

/**
 * 3/3's waiting spinner: a #333 ring with a white quarter, turned by the screen's frame loop. Drawn rotated rather than
 * using View.rotation, which sends an accessibility event on every frame (E90).
 */
private class Spinner(context: Context) : View(context) {
    var angle = 0f; set(v) { field = v; invalidate() }
    private val dp = resources.displayMetrics.density
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2 * dp; color = Color.parseColor("#333333") }
    private val top = Paint(ring).apply { color = Color.WHITE }
    private val r = RectF()
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(c: Canvas) {
        r.set(dp, dp, width - dp, height - dp)
        c.drawOval(r, ring); c.drawArc(r, -135f + angle, 90f, false, top)
    }
}
