package com.mrigank.notch

import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** In-memory ring buffer for the debug screen, mirrored to Logcat (tag "Notch"). Newest first. */
object DebugLog {
    private const val MAX_LINES = 1000

    /** When on, also log TYPE_WINDOW_CONTENT_CHANGED (very noisy in video apps). */
    @Volatile var verbose = false

    private val lines = ArrayDeque<String>()
    private val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    @Synchronized fun add(msg: String) {
        Log.d("Notch", msg)
        lines.addFirst("${time.format(Date())} $msg")
        if (lines.size > MAX_LINES) lines.removeLast()
    }

    @Synchronized fun dump(): String = lines.joinToString("\n")

    @Synchronized fun clear() = lines.clear()
}
