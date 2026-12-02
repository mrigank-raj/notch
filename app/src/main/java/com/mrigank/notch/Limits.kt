package com.mrigank.notch

import java.time.LocalDate

/** Daily-limit product rules (P2, P10-P14, E18-E20, E23). Pure Kotlin: unit-tested on the PC. */
object LimitRules {
    const val DEFAULT = 50          // P10
    const val MIN = 5
    const val MAX = 500
    const val RAISE_WAIT_MS = 30_000L   // P11
    const val NUDGE_MS = 4_000L         // P13
    const val NUDGE_VIBRATE_MS = 300L
    const val RAISE_PHRASE = "I want more reels today"

    fun inRange(n: Int) = n in MIN..MAX

    /** E19: lowercase, drop everything except letters/digits/spaces, collapse spaces, trim. */
    fun normalize(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), "").replace(Regex(" +"), " ").trim()

    fun phraseOk(input: String) = normalize(input) == normalize(RAISE_PHRASE)
}

/**
 * Limit settings (E18). [pending] is a raised standing limit that starts on [pendingFrom];
 * [todayRaise] is a today-only raise valid on [todayRaiseDate].
 */
data class LimitState(
    val standing: Int = LimitRules.DEFAULT,
    val pending: Int? = null,
    val pendingFrom: String? = null,
    val todayRaise: Int? = null,
    val todayRaiseDate: String? = null,
) {
    /** Standing limit in force on [date] (promotes a pending raise once its day arrives). */
    fun standingOn(date: String): Int =
        if (pending != null && pendingFrom != null && date >= pendingFrom) pending else standing

    /** Today's limit: the today-only raise if set for [date], otherwise the standing limit (E18). */
    fun limitOn(date: String): Int = todayRaise?.takeIf { todayRaiseDate == date } ?: standingOn(date)

    /** Folds a pending raise into [standing] once it's in force, so old dates don't linger. */
    fun normalized(date: String) = if (pending != null && pendingFrom != null && date >= pendingFrom)
        copy(standing = pending, pending = null, pendingFrom = null) else this

    /**
     * Change the standing limit (P12): lower or equal applies now, including today, and cancels any today-only raise
     * and pending raise (E18). Higher applies from tomorrow, no phrase.
     */
    fun setStanding(n: Int, date: String): LimitState {
        val current = normalized(date)
        return if (n <= current.standing) LimitState(standing = n)
        else current.copy(pending = n, pendingFrom = LocalDate.parse(date).plusDays(1).toString())
    }

    /** Today-only raise (P11). Only valid above today's limit. */
    fun raiseToday(n: Int, date: String) = normalized(date).copy(todayRaise = n, todayRaiseDate = date)
}

enum class PillColour { GREEN, YELLOW, RED }

/** P2/L16: green < 75% of the limit, yellow from 75% up to the limit itself, red from limit + 1. */
fun pillColour(count: Int, limit: Int): PillColour = when {
    count > limit -> PillColour.RED
    count * 4 >= limit * 3 -> PillColour.YELLOW
    else -> PillColour.GREEN
}

/** E23/P14: nudge when the count is over today's limit and this limit value hasn't been nudged today. */
fun shouldNudge(count: Int, limit: Int, nudgedToday: Set<Int>) = count > limit && limit !in nudgedToday
