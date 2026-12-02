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
                button("Mood preview") { preview.visibility = if (preview.visibility == View.GONE) View.VISIBLE else View.GONE },
            ))
            addView(preview)
            addView(row(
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

    /** Design review aid (M5b): the real pill view in each mood at real size, spec example counts vs limit 50. */
    private fun moodPreview() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(0xFF2E3A33.toInt())
        val dp = resources.displayMetrics.density
        setPadding((12 * dp).toInt(), (8 * dp).toInt(), (12 * dp).toInt(), (8 * dp).toInt())
        listOf(12 to "Unbothered", 31 to "Side-eye", 44 to "Really?", 63 to "Eye-roll", 78 to "Angry").forEach { (n, name) ->
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                addView(PillView(context).apply { show(n, moodFor(n, 50)) },
                    LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, (PillView.HEIGHT_DP * dp).toInt()))
                addView(TextView(context).apply { text = "  $name"; textSize = 15f; setTextColor(android.graphics.Color.WHITE) })
                setPadding(0, (6 * dp).toInt(), 0, (6 * dp).toInt())
            })
        }
    }

    private fun copyLog() {
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("Notch log", DebugLog.dump()))
        Toast.makeText(this, "Log copied", Toast.LENGTH_SHORT).show()
    }

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun row(vararg views: View) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        views.forEach { addView(it, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)) }
    }
}
