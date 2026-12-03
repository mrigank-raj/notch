package com.mrigank.notch

import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

/** One stored row: a date's count and seconds for one surface. Nothing else is stored (P34). */
data class DayRow(val date: String, val surface: Surface, val count: Int, val seconds: Int)

/** A chart day. Null count/seconds = no data: before DATA_STARTS, or no heartbeat and nothing stored (E73). */
data class DayTotal(val date: LocalDate, val count: Int?, val seconds: Int?)

data class AppTotal(val count: Int, val seconds: Int)

/**
 * Everything the stats screen shows, computed from stored rows only (L24). Pure Kotlin.
 * Rows and heartbeat days dated before [dataStarts] are ignored everywhere (P65).
 */
class Stats(rows: List<DayRow>, active: Set<String>, private val today: LocalDate, dataStarts: String) {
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
        if (d.isBefore(start) || (key !in active && r.isEmpty())) DayTotal(d, null, null)
        else DayTotal(d, r.sumOf { it.count }, r.sumOf { it.seconds })
    }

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

/** P17, E22. X = hours/day × 365 (whole hours), Y = X ÷ 16 (whole waking days), Z = X × 10 ÷ 16 ÷ 30 (one decimal). */
data class Projection(val days: Int, val hoursPerDay: Double) {
    private val hoursYear get() = hoursPerDay * 365
    val yearLine get() = "At this pace: ${hoursYear.roundToInt()} hours a year, about ${(hoursYear / 16).roundToInt()} waking days."
    val tenYearLine get() = "Over 10 years, that's ${"%.1f".format(Locale.ROOT, hoursYear * 10 / 16 / 30)} waking months of your life."
    /** Shown for 3–6 days only (P16). */
    val basedOn get() = if (days < Stats.PROJECTION_DAYS) "Based on $days days" else null
}

/** Whole minutes, rounded (spec §5 "about {min} min"). */
fun roundMinutes(seconds: Int) = (seconds + 30) / 60

/** "0 min", "23 min", "1 h 5 min". */
fun formatDuration(seconds: Int): String {
    val m = roundMinutes(seconds)
    return if (m < 60) "$m min" else "${m / 60} h ${m % 60} min"
}
