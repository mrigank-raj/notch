package com.mrigank.notch

import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/** One stored row: a date's count and seconds for one surface. Nothing else is stored (P34). */
data class DayRow(val date: String, val surface: Surface, val count: Int, val seconds: Int)

/**
 * A chart day. Null count/seconds = no data: before DATA_STARTS ([beforeStart]), or Notch was off that day (E73).
 * [limit] = that day's own limit (P70, OQ-38).
 */
data class DayTotal(val date: LocalDate, val count: Int?, val seconds: Int?, val limit: Int, val beforeStart: Boolean = false) {
    val over get() = count != null && count > limit
}

data class AppTotal(val count: Int, val seconds: Int)

/**
 * Everything the stats screen shows, computed from stored rows only (L24). Pure Kotlin.
 * Rows and heartbeat days dated before [dataStarts] are ignored everywhere (P65).
 */
class Stats(
    rows: List<DayRow>, active: Set<String>, private val today: LocalDate, dataStarts: String,
    private val dayLimits: Map<String, Int> = emptyMap(),
    /** Today's limit; also stands in for a day with no stored limit (only possible before the v2 tables existed). */
    val todayLimit: Int = LimitRules.DEFAULT,
) {
    private val start = LocalDate.parse(dataStarts)
    private val rows = rows.filter { it.date >= dataStarts }
    private val active = active.filterTo(HashSet()) { it >= dataStarts }

    /** False before DATA_STARTS: there is nothing to show yet. */
    val started get() = !today.isBefore(start)

    /** Per-app totals for dates in [from]..[to] (P18). */
    fun split(from: LocalDate, to: LocalDate = today): Map<Surface, AppTotal> {
        val inRange = rows.filter { it.date >= from.toString() && it.date <= to.toString() }
        return Surface.entries.associateWith { s ->
            inRange.filter { it.surface == s }.let { r -> AppTotal(r.sumOf { it.count }, r.sumOf { it.seconds }) }
        }
    }

    /** The last [days] days ending today (P15). */
    fun trend(days: Int): List<DayTotal> = (days - 1 downTo 0).map { back ->
        val d = today.minusDays(back.toLong()); val key = d.toString()
        val r = rows.filter { it.date == key }
        val limit = limitOn(key)
        if (d.isBefore(start)) DayTotal(d, null, null, limit, beforeStart = true)
        else if (key !in active && r.isEmpty()) DayTotal(d, null, null, limit)
        else DayTotal(d, r.sumOf { it.count }, r.sumOf { it.seconds }, limit)
    }

    /** That day's own limit (P70): today's live limit for today, else the stored one. */
    fun limitOn(date: String) = if (date == today.toString()) todayLimit else dayLimits[date] ?: todayLimit

    /** Ended days with a heartbeat so far (E72), for the locked "{n} of 3 days". */
    fun qualifyingDays() = active.count { it < today.toString() }

    /**
     * P16, P23, E21, E72: ended days with a heartbeat, the most recent up to 7. Zero-reel days count as 0; days without
     * a heartbeat are left out. Null (locked) under 3 such days.
     */
    fun projection(): Projection? {
        val days = active.filter { it < today.toString() }.sorted().takeLast(PROJECTION_DAYS)
        if (days.size < PROJECTION_MIN_DAYS) return null
        val seconds = days.sumOf { d -> rows.filter { it.date == d }.sumOf { it.seconds } }
        return Projection(days.size, seconds / 3600.0 / days.size)
    }

    companion object {
        const val PROJECTION_DAYS = 7
        const val PROJECTION_MIN_DAYS = 3
    }
}

/**
 * E22 maths, P69 copy. X = hours/day × 365 (whole hours), Y = X ÷ 16 (whole waking days), Z = X × 10 ÷ 16 ÷ 30
 * (one decimal). "over {N} days" only for 3–6 days (P70, OQ-35).
 */
data class Projection(val days: Int, val hoursPerDay: Double) {
    private val hoursYear get() = hoursPerDay * 365
    val hours get() = hoursYear.roundToInt().let { "$it ${if (it == 1) "hour" else "hours"}" }
    val fullDaysLine get() = (hoursYear / 16).roundToInt()
        .let { "That's $it full ${if (it == 1) "day" else "days"}, from wake-up to bedtime, spent on reels." }
    val tenYearLine get() =
        "In 10 years: ${"%.1f".format(Locale.ROOT, hoursYear * 10 / 16 / 30)} months of your life. Gone scrolling through someone else's life."
    val basedOn get() = "Based on your average of ${(hoursPerDay * 60).roundToInt()} min a day" +
        (if (days < Stats.PROJECTION_DAYS) " over $days days" else "") + ". A \"day\" here means 16 waking hours."
}

/** Whole minutes, rounded (spec §5 "about {min} min"). */
fun roundMinutes(seconds: Int) = (seconds + 30) / 60

/** "0 min", "23 min", "1 h 5 min". */
fun formatDuration(seconds: Int): String {
    val m = roundMinutes(seconds)
    return if (m < 60) "$m min" else "${m / 60} h ${m % 60} min"
}
