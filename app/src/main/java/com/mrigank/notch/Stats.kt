package com.mrigank.notch

import java.time.LocalDate
import java.time.LocalTime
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
    /** Reels per quarter hour (0-95) per date (P70, E78). */
    quarters: Map<String, IntArray> = emptyMap(),
) {
    private val start = LocalDate.parse(dataStarts)
    val startDate: LocalDate get() = start
    private val rows = rows.filter { it.date >= dataStarts }
    private val active = active.filterTo(HashSet()) { it >= dataStarts }
    private val quarters = quarters.filterKeys { it >= dataStarts }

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

    /**
     * Reels by hour over the last 7 days including today, and the busiest 2-hour window (may wrap past midnight;
     * earliest start wins a tie). Null window when there are no reels (P70, OQ-33).
     */
    fun busiest(): Busiest {
        val hours = IntArray(24)
        for (back in 0L..6L) quarters[today.minusDays(back).toString()]?.forEachIndexed { q, n -> hours[q / 4] += n }
        val total = hours.sum()
        if (total == 0) return Busiest(hours, null, 0)
        val start = (0..23).maxBy { hours[it] + hours[(it + 1) % 24] } // maxBy keeps the first maximum
        return Busiest(hours, start, ((hours[start] + hours[(start + 1) % 24]) * 100.0 / total).roundToInt())
    }

    /**
     * Yesterday's reels up to the same time of day (P70, OQ-34): whole quarter hours before [now], plus yesterday's
     * current quarter in proportion to how far into it [now] is. Null = no yesterday data (Notch off, or before
     * DATA_STARTS).
     */
    fun byThisTimeYesterday(now: LocalTime): Int? {
        val y = today.minusDays(1)
        if (y.isBefore(start) || y.toString() !in active) return null
        val q = quarters[y.toString()] ?: IntArray(96)
        val minute = now.hour * 60 + now.minute
        val cur = minute / 15
        return (q.take(cur).sum() + q[cur] * ((minute % 15) + now.second / 60.0) / 15.0).roundToInt()
    }

    private fun countOn(date: String) = rows.filter { it.date == date }.sumOf { it.count }

    /**
     * Streak (spec §1, P70): consecutive finished days not over that day's own limit, walking back from yesterday.
     * Days Notch was off (no heartbeat) are skipped: they neither count nor break it. Stops at DATA_STARTS.
     * [Streak.broken] = the most recent finished day with data was over. Dots: the last 7 days, today ringed.
     */
    fun streak(): Streak {
        var n = 0; var broken = false
        var d = today.minusDays(1)
        while (!d.isBefore(start)) {
            val key = d.toString()
            if (key in active) {
                if (countOn(key) > limitOn(key)) { broken = n == 0; break }
                n++
            }
            d = d.minusDays(1)
        }
        val dots = (6L downTo 0L).map { back ->
            val day = today.minusDays(back); val key = day.toString()
            day to when {
                back == 0L -> StreakDot.TODAY
                day.isBefore(start) || key !in active -> StreakDot.OFF
                countOn(key) > limitOn(key) -> StreakDot.OVER
                else -> StreakDot.UNDER
            }
        }
        return Streak(n, broken, dots, todayLimit)
    }

    /**
     * Week-over-week (spec §3, OQ-36): average reels per day with data, the last 7 ended days vs the 7 before.
     * Null (hidden) unless each window has [WEEK_MIN_DAYS] days with data and last week's average isn't 0.
     */
    fun weekOverWeek(): WeekChange? {
        fun avg(backFrom: Long, backTo: Long): Double? {
            val days = (backFrom..backTo).map { today.minusDays(it) }.filter { !it.isBefore(start) && it.toString() in active }
            return if (days.size < WEEK_MIN_DAYS) null else days.sumOf { countOn(it.toString()) }.toDouble() / days.size
        }
        val now = avg(1, 7) ?: return null
        val before = avg(8, 14)?.takeIf { it > 0 } ?: return null
        return WeekChange(kotlin.math.abs(((now - before) / before * 100).roundToInt()), now < before)
    }

    companion object {
        const val WEEK_MIN_DAYS = 3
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

enum class StreakDot { UNDER, OVER, OFF, TODAY }

class Streak(val days: Int, val broken: Boolean, val dots: List<Pair<LocalDate, StreakDot>>, private val limit: Int) {
    val headline get() = "$days ${if (days == 1) "day" else "days"}"
    /** Day 1 (no finished day yet) reads like an alive streak at 0 (OQ-37). */
    val sub get() = if (broken) "Streak's gone. Tomorrow's a clean slate." else "under $limit in a row"
}

/** [percent] = rounded change in reels per day vs last week; 0 = "About the same as last week" with no arrow (OQ-36). */
class WeekChange(val percent: Int, val fewer: Boolean) {
    val headline get() = if (percent == 0) "About the same as last week" else "$percent% ${if (fewer) "fewer" else "more"} reels"
    val sub get() = if (percent == 0) null else "a day than last week"
}

/** [hours] = reels per hour of day; [start] = first hour of the busiest 2-hour window; [share] = its % of all reels. */
class Busiest(val hours: IntArray, val start: Int?, val share: Int) {
    val headline get() = start?.let { "Your busiest hours: ${hourLabel(it)} to ${hourLabel((it + 2) % 24)}, $share% of your reels." }
}

/** 0 -> "12 am", 13 -> "1 pm". */
fun hourLabel(h: Int) = when {
    h == 0 -> "12 am"; h < 12 -> "$h am"; h == 12 -> "12 pm"; else -> "${h - 12} pm"
}

/** Mood line situations (spec "Mood line rules"). NO_COMPARISON = the mood's tap line, no comparison line. */
enum class MoodSituation { BETTER, SAME, WORSE, OVER, NO_COMPARISON }

/**
 * Over the limit wins. No comparison without yesterday data ([then] null) or while both today and yesterday-by-now are
 * under [LimitRules.COMPARE_MIN_REELS] (P71). Otherwise 10%+ fewer = better, 10%+ more = worse, else same.
 */
fun moodSituation(count: Int, limit: Int, then: Int?) = when {
    count > limit -> MoodSituation.OVER
    then == null || maxOf(count, then) < LimitRules.COMPARE_MIN_REELS -> MoodSituation.NO_COMPARISON
    count < then && count * 10 <= then * 9 -> MoodSituation.BETTER
    count > then && count * 10 >= then * 11 -> MoodSituation.WORSE
    else -> MoodSituation.SAME
}

/** Line of the day: by date, so it holds all day and consecutive days never repeat a line (P70). */
fun lineOfDay(epochDay: Long, size: Int) = Math.floorMod(epochDay, size.toLong()).toInt()

/** Whole minutes, rounded (spec §5 "about {min} min"). */
fun roundMinutes(seconds: Int) = (seconds + 30) / 60

/** "0 min", "23 min", "1 h 5 min". */
fun formatDuration(seconds: Int): String {
    val m = roundMinutes(seconds)
    return if (m < 60) "$m min" else "${m / 60} h ${m % 60} min"
}
