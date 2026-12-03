package com.mrigank.notch

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import java.time.LocalDate

/**
 * Daily limit screen and raise-today flow (P77/P78; Limit.dc.html). Rules unchanged (P10-P12, E18-E20):
 * lowering applies now (and cancels a today-only raise), raising the every-day limit starts tomorrow, a today-only
 * raise needs the 30 s wait and the phrase. Leaving either raise screen restarts the wait (P78, OQ-49).
 */
class LimitActivity : StyledActivity() {

    private enum class Mode { LIMIT, WAIT, SAY }

    private lateinit var store: LimitStore
    private var mode = Mode.LIMIT
    private var waitEndsAt = 0L
    private var picked = 0       // the every-day number on the ruler
    private var raiseTo = 0      // the today-only number
    private var ring: CountdownRing? = null
    private var waitAction: ArrowAction? = null

    private var waitHapticDone = false
    private val tick = object : Runnable {
        override fun run() {
            val left = secondsLeft()
            if (left == 0 && !waitHapticDone) { waitHapticDone = true; waitAction?.let(Haptics::tick) } // the wait is over (P81)
            ring?.secondsLeft = left
            waitAction?.set(if (left > 0) "Wait ${left}s" else "I still want more", "Leave this screen and the timer starts over.", enabled = left == 0)
            if (left > 0) handler.postDelayed(this, 250)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = LimitStore(this)
        picked = state().let { it.pending ?: it.standing } // the every-day limit, incl. a raise waiting for tomorrow (P78)
    }

    override fun onResume() {
        super.onResume()
        if (mode != Mode.LIMIT) mode = Mode.WAIT // leaving either raise screen restarts the wait (E20, P78)
        render()
    }

    @Deprecated("Activity back handling")
    override fun onBackPressed() { if (mode == Mode.LIMIT) super.onBackPressed() else { mode = Mode.LIMIT; render() } }

    private fun today() = LocalDate.now().toString()
    private fun state() = store.limits(today())
    private fun secondsLeft() = ((waitEndsAt - SystemClock.elapsedRealtime() + 999) / 1000).coerceAtLeast(0).toInt()

    private fun render() {
        column.removeAllViews(); ring = null; waitAction = null; handler.removeCallbacks(tick)
        when (mode) {
            Mode.LIMIT -> limitScreen()
            Mode.WAIT -> waitScreen()
            Mode.SAY -> sayScreen()
        }
    }

    /** "Your daily limit." with the ruler and the live line about when a change applies. */
    private fun limitScreen() {
        peek(EyePose.static(Mood.SIDE_EYE)) { t -> MoodMotion.eyes(Mood.SIDE_EYE, t) }
        val s = state(); val todayLimit = s.limitOn(today())
        topBar(onBack = { finish() })
        headline("Your daily\nlimit.", topDp = 150)
        val number = display("$picked", 96f, 800).apply { letterSpacing = -4f / 96f }
        column.addView(LinearLayout(this).apply {
            gravity = Gravity.BOTTOM
            addView(number)
            addView(sans("reels a day", 15f, 600, Brand.GREY), lp().apply { marginStart = dp(12); bottomMargin = dp(10) })
        }, lp(top = 30))
        val line = sans("", 15f, 600, Brand.GREY_DIM)
        fun update(n: Int) {
            number.text = "$n"
            when {
                n == s.standing -> { line.text = "That is your current limit."; line.setTextColor(Brand.GREY_DIM) }
                n < s.standing -> { line.text = "Applies right now. Proud of you."; line.setTextColor(Color.WHITE) }
                else -> { line.text = "Starts tomorrow. Today stays $todayLimit."; line.setTextColor(Brand.RED_TEXT) }
            }
        }
        column.addView(RulerPicker(this, LimitRules.MIN, LimitRules.MAX, picked) { picked = it; update(it) }.apply {
            describe = { "Daily limit, $it reels a day" }
        }, lp(top = 18, width = ViewGroup.LayoutParams.MATCH_PARENT))
        update(picked)
        column.addView(line, lp(top = 16).apply { height = ViewGroup.LayoutParams.WRAP_CONTENT })
        spacer()
        column.addView(ArrowAction(this).apply {
            set("Save")
            setOnClickListener { v ->
                val s0 = state() // P81: CONFIRM when lowering, a plain click when raising, nothing when unchanged
                if (picked < s0.standing) Haptics.confirm(v) else if (picked != (s0.pending ?: s0.standing)) Haptics.click(v)
                save()
            }
        }, lp(top = 24, width = ViewGroup.LayoutParams.MATCH_PARENT))
        if (todayLimit < LimitRules.MAX) {
            hairline(26)
            column.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(display("Need more today?", 18f, 800, opsz = 18))
                    addView(sans("Costs 30 seconds and a little dignity.", 13f, 500, Brand.GREY_DIM), lp(top = 3))
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(underlined("Raise today", Color.WHITE, 700) { startWait() })
            }, lp(top = 18, width = ViewGroup.LayoutParams.MATCH_PARENT))
        }
    }

    private fun save() {
        val d = today(); val s = state()
        if (picked != (s.pending ?: s.standing)) store.save(s.setStanding(picked, d))
        finish() // back to the stats screen (P78)
    }

    private fun startWait() {
        mode = Mode.WAIT; render()
    }

    /** "Really?" with a 30 s ring; the action unlocks when it runs out. */
    private fun waitScreen() {
        peek(EyePose(lidL = .6f, lidR = .05f, browLY = 3f, browLRot = 10f, browRY = -8f, browRRot = -13f)) { t -> MoodMotion.eyes(Mood.REALLY, t) }
        waitEndsAt = SystemClock.elapsedRealtime() + LimitRules.RAISE_WAIT_MS; waitHapticDone = false
        topBar(onBack = { mode = Mode.LIMIT; render() })
        headline("Really?", sp = 64f, topDp = 150)
        body("Sit with it for 30 seconds. If you still want more after that, I'll let you.", topDp = 14)
        ring = CountdownRing(this).also { column.addView(it, LinearLayout.LayoutParams(dp(170), dp(170)).apply { topMargin = dp(30) }) }
        spacer()
        waitAction = ArrowAction(this).also { a ->
            a.setOnClickListener { if (secondsLeft() == 0) { raiseTo = defaultRaise(); mode = Mode.SAY; render() } }
            column.addView(a, lp(top = 24, width = ViewGroup.LayoutParams.MATCH_PARENT))
        }
        handler.post(tick)
    }

    private fun defaultRaise() = (state().limitOn(today()) + 10).coerceAtMost(LimitRules.MAX)

    /** "Fine. Say it." The phrase on a plain underline, the number for today, then the raise. */
    private fun sayScreen() {
        peek(EyePose.static(Mood.EYE_ROLL))
        val d = today(); val s = state(); val todayLimit = s.limitOn(d)
        val tomorrow = s.standingOn(LocalDate.parse(d).plusDays(1).toString())
        val minRaise = (todayLimit + 5).coerceAtMost(LimitRules.MAX)
        raiseTo = raiseTo.coerceIn(minRaise, LimitRules.MAX)
        topBar(onBack = { mode = Mode.LIMIT; render() })
        headline("Fine.\nSay it.", sp = 56f, topDp = 150)
        column.addView(sans("Type: ${LimitRules.RAISE_PHRASE}", 13f, 600, Brand.GREY_DIM), lp(top = 30))
        val phrase = EditText(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f); typeface = Brand.display(this@LimitActivity, 600, 24); setTextColor(Color.WHITE)
            letterSpacing = -0.017f; isSingleLine = true; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            contentDescription = "Type: ${LimitRules.RAISE_PHRASE}"
            setPadding(0, dp(8), 0, dp(8))
            background = GradientDrawable().apply { setColor(Color.BLACK) }.let { fill ->
                android.graphics.drawable.LayerDrawable(arrayOf(fill, GradientDrawable().apply { setColor(Color.WHITE) })).apply {
                    setLayerInset(1, 0, 0, 0, 0); setLayerGravity(1, Gravity.BOTTOM); setLayerHeight(1, dp(2))
                }
            }
        }
        column.addView(phrase, lp(top = 10, width = ViewGroup.LayoutParams.MATCH_PARENT).apply { height = dp(52) })
        val action = ArrowAction(this)
        fun refresh() = action.set("Raise to $raiseTo", "Back to $tomorrow at midnight.", enabled = LimitRules.phraseOk(phrase.text.toString()))
        val value = display("$raiseTo", 40f, 800).apply { letterSpacing = -1.5f / 40f }
        fun stepper(label: String, delta: Int) = display(label, 26f, 800, Brand.GREY_DIM).apply {
            contentDescription = if (delta > 0) "More" else "Less"; isClickable = true; isFocusable = true
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener { raiseTo = (raiseTo + delta).coerceIn(minRaise, LimitRules.MAX); value.text = "$raiseTo"; refresh() }
        }
        column.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(sans("Just for today", 14f, 600, Brand.GREY_DIM), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(stepper("−", -5)); addView(value, lp().apply { marginStart = dp(8); marginEnd = dp(8) }); addView(stepper("+", 5))
        }, lp(top = 28, width = ViewGroup.LayoutParams.MATCH_PARENT))
        spacer()
        refresh()
        action.setOnClickListener {
            if (!LimitRules.phraseOk(phrase.text.toString()) || raiseTo <= todayLimit) return@setOnClickListener
            store.save(state().raiseToday(raiseTo, today()))
            Haptics.thud(this) // the raise is applied (P81)
            finish()
        }
        column.addView(action, lp(top = 24, width = ViewGroup.LayoutParams.MATCH_PARENT))
        phrase.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable?) = refresh()
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
    }
}
