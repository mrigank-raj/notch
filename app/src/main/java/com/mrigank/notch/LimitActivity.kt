package com.mrigank.notch

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.time.LocalDate

/**
 * Daily limit (P10-P12, E18-E20). Two controls:
 * - Every day: lowering applies now (and cancels a today-only raise); raising applies from tomorrow, no phrase.
 * - Today only: a raise after a 30 s wait (restarts when you leave this screen) plus the typed phrase.
 * Plain Views, no XML. Copy is minimal and flagged for owner review (E60).
 */
class LimitActivity : Activity() {

    private lateinit var settings: LimitStore
    private val handler = Handler(Looper.getMainLooper())
    private var waitEndsAt = 0L

    private lateinit var status: TextView
    private lateinit var everyDayInput: EditText
    private lateinit var everyDayResult: TextView
    private lateinit var todayInput: EditText
    private lateinit var phraseInput: EditText
    private lateinit var waitText: TextView
    private lateinit var raiseButton: Button
    private lateinit var todayResult: TextView

    private val tick = object : Runnable {
        override fun run() {
            val left = ((waitEndsAt - SystemClock.elapsedRealtime() + 999) / 1000).coerceAtLeast(0)
            waitText.text = if (left > 0) "Wait ${left}s before you can raise today's limit." else "You can raise today's limit now."
            refreshRaiseButton()
            if (left > 0) handler.postDelayed(this, 250)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = LimitStore(this)
        val pad = (16 * resources.displayMetrics.density).toInt()

        status = text(18f)
        everyDayInput = number().apply { contentDescription = "Every day limit" }
        everyDayResult = text(14f)
        todayInput = number().apply { contentDescription = "Today only limit" }
        phraseInput = EditText(this).apply { hint = "Type: ${LimitRules.RAISE_PHRASE}"; isSingleLine = true; contentDescription = "Raise phrase" }
        waitText = text(14f)
        todayResult = text(14f)
        raiseButton = button("Raise for today") { raiseToday() }
        phraseInput.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = refreshRaiseButton()
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(22f).apply { text = "Daily limit" })
            addView(status)
            addView(space())
            addView(text(16f).apply { text = "Every day (${LimitRules.MIN}-${LimitRules.MAX} reels)" })
            addView(text(13f).apply { text = "Lowering applies now. Raising applies from tomorrow." })
            addView(everyDayInput)
            addView(button("Save") { saveEveryDay() })
            addView(everyDayResult)
            addView(space())
            addView(text(16f).apply { text = "Raise for today only" })
            addView(todayInput)
            addView(waitText)
            addView(phraseInput)
            addView(raiseButton)
            addView(todayResult)
        }
        setContentView(ScrollView(this).apply {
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
        waitEndsAt = SystemClock.elapsedRealtime() + LimitRules.RAISE_WAIT_MS // (re)start the wait on every visit (E20)
        handler.removeCallbacks(tick); handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick) // leaving the screen restarts the wait next time (P11, E20)
    }

    private fun today() = LocalDate.now().toString()

    private fun render() {
        val d = today(); val s = settings.limits(d); val limit = s.limitOn(d)
        val extra = buildList {
            if (s.todayRaiseDate == d && s.todayRaise != null) add("raised for today")
            if (s.pending != null) add("${s.pending} from tomorrow")
        }.joinToString(", ")
        status.text = "Today's limit: $limit" + (if (extra.isNotEmpty()) " ($extra)" else "") +
            "\nEvery day: ${s.standing}"
        everyDayInput.hint = s.standing.toString()
        todayInput.hint = "More than $limit"
    }

    private fun saveEveryDay() {
        val n = everyDayInput.text.toString().toIntOrNull()
        if (n == null || !LimitRules.inRange(n)) { everyDayResult.text = "Enter a number from ${LimitRules.MIN} to ${LimitRules.MAX}."; return }
        val d = today(); val before = settings.limits(d)
        val after = before.setStanding(n, d)
        settings.save(after)
        everyDayResult.text = if (n <= before.standing) "Daily limit is now $n, starting today."
        else "Daily limit will be $n from tomorrow. Today stays ${after.limitOn(d)}."
        everyDayInput.text.clear(); render()
    }

    private fun refreshRaiseButton() {
        raiseButton.isEnabled = SystemClock.elapsedRealtime() >= waitEndsAt && LimitRules.phraseOk(phraseInput.text.toString())
    }

    private fun raiseToday() {
        val d = today(); val s = settings.limits(d); val limit = s.limitOn(d)
        val n = todayInput.text.toString().toIntOrNull()
        when {
            n == null || !LimitRules.inRange(n) -> todayResult.text = "Enter a number from ${LimitRules.MIN} to ${LimitRules.MAX}."
            n <= limit -> todayResult.text = "That isn't a raise. To lower your limit, use \"Every day\" above."
            else -> {
                settings.save(s.raiseToday(n, d))
                todayResult.text = "Today's limit is now $n. Tomorrow it goes back to ${s.standingOn(LocalDate.parse(d).plusDays(1).toString())}."
                todayInput.text.clear(); phraseInput.text.clear(); render()
            }
        }
    }

    private fun text(sp: Float) = TextView(this).apply { textSize = sp }
    private fun number() = EditText(this).apply { inputType = InputType.TYPE_CLASS_NUMBER; isSingleLine = true }
    private fun space() = View(this).apply { minimumHeight = (24 * resources.displayMetrics.density).toInt() }
    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; setOnClickListener { onClick() }
    }
}
