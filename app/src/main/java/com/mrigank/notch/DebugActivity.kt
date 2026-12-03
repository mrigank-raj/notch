package com.mrigank.notch

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Hidden debug screen: service status + event log (newest first). Plain Views, no XML. */
class DebugActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var log: TextView
    private lateinit var verboseBtn: Button
    private val previewPills = mutableListOf<PillView>()
    private var previewCard: PeekCard? = null
    private var previewAnimated = false
    private var previewVisible = false
    private val previewHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val previewFrame = object : Runnable {
        override fun run() {
            val now = android.os.SystemClock.uptimeMillis()
            previewPills.forEach { it.tick(now) }
            previewCard?.tick(now)
            previewHandler.postDelayed(this, 33)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (12 * resources.displayMetrics.density).toInt()

        status = TextView(this).apply { textSize = 16f }
        log = TextView(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 10f
            setTextIsSelectable(true)
        }
        verboseBtn = button("") {
            DebugLog.verbose = !DebugLog.verbose
            render()
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(status)
            addView(row(
                button("Accessibility settings") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                verboseBtn,
            ))
            val preview = moodPreview().apply { visibility = View.GONE }
            addView(row(
                button("Daily limit") { startActivity(Intent(context, LimitActivity::class.java)) },
                button("Stats") { startActivity(Intent(context, StatsActivity::class.java)) },
                button("Stats preview") { startActivity(Intent(context, StatsActivity::class.java).putExtra(StatsActivity.SAMPLE, true)) },
                button("Mood preview") {
                    previewVisible = !previewVisible
                    preview.visibility = if (previewVisible) View.VISIBLE else View.GONE
                    updatePreviewLoop()
                },
            ))
            addView(preview)
            addView(row(
                button("Show onboarding") { OnboardingActivity.restart(context) }, // P76, P77
                button("Onboarding preview") { OnboardingActivity.preview(context) }, // every screen, nothing stored
                button("Refresh") { render() },
                button("Copy") { copyLog() },
                button("Clear") { DebugLog.clear(); render() },
            ))
            addView(ScrollView(context).apply { addView(log) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
            // targetSdk 35+ is edge-to-edge: keep content clear of status/nav bars.
            setOnApplyWindowInsetsListener { v, insets ->
                @Suppress("DEPRECATION")
                v.setPadding(pad, pad + insets.systemWindowInsetTop, pad, pad + insets.systemWindowInsetBottom)
                insets
            }
        }
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        render()
        updatePreviewLoop()
    }

    override fun onPause() {
        super.onPause()
        previewHandler.removeCallbacks(previewFrame) // no animation while the screen isn't visible
    }

    /** Preview frame loop runs only while the preview is open, animated, and this screen is in front. */
    private fun updatePreviewLoop() {
        previewHandler.removeCallbacks(previewFrame)
        if (previewVisible && previewAnimated) {
            val now = android.os.SystemClock.uptimeMillis()
            previewPills.forEach { it.setMood(it.mood, now) }
            previewHandler.post(previewFrame)
        } else {
            previewPills.forEachIndexed { i, pill -> pill.show(PREVIEW[i].first, pill.mood) }
            previewCard?.apply { eyes.pose = EyePose.static(Mood.EYE_ROLL); translationX = 0f; translationY = 0f; scaleX = 1f; scaleY = 1f; rotation = 0f }
        }
    }

    private fun render() {
        val service = if (NotchAccessibilityService.running) {
            "Service: RUNNING"
        } else {
            "Service: OFF. Tap 'Accessibility settings' and turn on Notch."
        }
        // Temporary until the stats screen (M6): today's counts per surface and today's limit.
        val date = java.time.LocalDate.now().toString()
        val counts = DayStore.get(this).counts(date)
        val perSurface = Surface.entries.joinToString(" · ") { "${it.key} ${counts[it] ?: 0}" }
        val limit = LimitStore(this).limits(date).limitOn(date)
        status.text = "$service\nToday: $perSurface · total ${counts.values.sum()} · limit $limit"
        verboseBtn.text = if (DebugLog.verbose) "Verbose: ON" else "Verbose: OFF"
        log.text = DebugLog.dump().ifEmpty { "(no events yet)" }
    }

    /**
     * Design review aid (M5b): the real pill view in each mood at real size, spec example counts vs limit 50.
     * "Static" shows the P61 poses; "Animated" runs the mood animations (only while visible).
     */
    private fun moodPreview() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(0xFF2E3A33.toInt())
        clipChildren = false
        val dp = resources.displayMetrics.density
        setPadding((16 * dp).toInt(), (8 * dp).toInt(), (12 * dp).toInt(), (8 * dp).toInt())
        addView(button("Showing: static poses") {
            previewAnimated = !previewAnimated
            (it as Button).text = if (previewAnimated) "Showing: animated" else "Showing: static poses"
            updatePreviewLoop()
        })
        PREVIEW.forEach { (n, name) ->
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                clipChildren = false
                addView(PillView(context).apply { show(n, moodFor(n, 50)); previewPills += this },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (PillView.HEIGHT_DP * dp).toInt()))
                addView(TextView(context).apply { text = "  $name"; textSize = 15f; setTextColor(android.graphics.Color.WHITE) })
                setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
            })
        }
        addView(TextView(context).apply { text = "Limit-crossed card (spec §6)"; textSize = 13f; setTextColor(android.graphics.Color.WHITE) })
        addView(PeekCard(context).apply {
            bindLimitCrossed(51, 50, 23); setMood(Mood.EYE_ROLL, 0); eyes.pose = EyePose.static(Mood.EYE_ROLL)
            previewCard = this
        }, LinearLayout.LayoutParams((300 * dp).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = (4 * dp).toInt() })
    }

    private fun copyLog() {
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("Notch log", DebugLog.dump()))
        Toast.makeText(this, "Log copied", Toast.LENGTH_SHORT).show()
    }

    private companion object {
        val PREVIEW = listOf(12 to "Unbothered", 31 to "Side-eye", 44 to "Really?", 59 to "Eye-roll", 78 to "Angry")
    }

    private fun button(label: String, onClick: (View) -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { onClick(it) }
    }

    private fun row(vararg views: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        views.forEach { addView(it, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)) }
    }
}
