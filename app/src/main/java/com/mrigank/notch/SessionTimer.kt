package com.mrigank.notch

import java.time.Instant
import java.time.ZoneId

/**
 * Viewer time (L22, P4, E9). Pure Kotlin; wall-clock ms are passed in.
 * - Runs while a viewer is open and the screen is on and unlocked ([viewing]); [stop] on viewer close, screen off or lock.
 * - After [idleMs] with no swipe it pauses at lastSwipe + idleMs. That time counts (P4). The next swipe resumes it.
 * - Time is credited in whole seconds per local date; the sub-second remainder carries to the next credit.
 *   An interval that crosses midnight is split across the two days (E9).
 */
class SessionTimer(
    private val idleMs: Long,
    private val zone: ZoneId,
    private val credit: (date: String, surface: Surface, seconds: Int) -> Unit,
) {
    private var surface: Surface? = null
    private var from = 0L      // start of the part not yet credited
    private var lastSwipe = 0L

    /** A viewer is open and the screen is usable. Starts a stopped timer; an idle-paused one waits for a swipe. */
    fun viewing(s: Surface, now: Long) {
        if (surface == s) return
        stop(now)
        surface = s; from = now; lastSwipe = now
    }

    /** A swipe in the open viewer keeps the timer going, or resumes it after an idle pause. */
    fun swipe(now: Long) {
        if (surface == null) return
        if (now - lastSwipe > idleMs) { flush(lastSwipe + idleMs); from = now }
        lastSwipe = now
        flush(now)
    }

    fun stop(now: Long) {
        if (surface == null) return
        flush(now); surface = null
    }

    /** Credit everything up to [now] (capped at the idle pause), so readers see current time. */
    fun flush(now: Long) {
        val s = surface ?: return
        val end = minOf(now, lastSwipe + idleMs)
        while (from < end) {
            val midnight = Instant.ofEpochMilli(from).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            if (end >= midnight) { // the rest of that day; its sub-second remainder is dropped
                ((midnight - from) / 1000).toInt().takeIf { it > 0 }?.let { credit(date(from), s, it) }
                from = midnight
            } else {
                val secs = ((end - from) / 1000).toInt()
                if (secs > 0) { credit(date(from), s, secs); from += secs * 1000L }
                return
            }
        }
    }

    private fun date(ms: Long) = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toString()
}
