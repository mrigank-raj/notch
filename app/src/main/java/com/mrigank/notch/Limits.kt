package com.mrigank.notch

import java.time.LocalDate

/** Daily-limit product rules (P2, P10-P14, E18-E20, E23). Pure Kotlin: unit-tested on the PC. */
object LimitRules {
    const val DEFAULT = 100         // new users (P77; was 50, P10)
    const val MIN = 5
    const val MAX = 500
    const val RAISE_WAIT_MS = 30_000L   // P11
    const val NUDGE_MS = 4_000L         // P13
    const val NUDGE_VIBRATE_MS = 300L
    const val RAISE_PHRASE = "I want more reels today"

    // Mood thresholds, percent of today's limit (P54, spec §2)
    const val SIDE_EYE_FROM_PCT = 50     // Side-eye from 50%
    const val REALLY_FROM_PCT = 75       // Really? from 75% up to and including 100%
    const val EYE_ROLL_ABOVE_PCT = 100   // Eye-roll above 100% up to and including 125%
    const val ANGRY_ABOVE_PCT = 125      // Angry above 125%

    /** Stats mood line: better/same/worse only once today or yesterday-by-this-time has at least this many reels (P71). */
    const val COMPARE_MIN_REELS = 5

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

/** The pill's 5 moods (P54, spec §2). */
enum class Mood { UNBOTHERED, SIDE_EYE, REALLY, EYE_ROLL, ANGRY }

/** pct = count / limit, in integer percent maths against the thresholds in [LimitRules] (no float rounding). */
fun moodFor(count: Int, limit: Int): Mood = when {
    count * 100 < limit * LimitRules.SIDE_EYE_FROM_PCT -> Mood.UNBOTHERED
    count * 100 < limit * LimitRules.REALLY_FROM_PCT -> Mood.SIDE_EYE
    count * 100 <= limit * LimitRules.EYE_ROLL_ABOVE_PCT -> Mood.REALLY    // count == limit is still "not over" (P2)
    count * 100 <= limit * LimitRules.ANGRY_ABOVE_PCT -> Mood.EYE_ROLL
    else -> Mood.ANGRY
}

/** E23/P14: nudge when the count is over today's limit and this limit value hasn't been nudged today. */
fun shouldNudge(count: Int, limit: Int, nudgedToday: Set<Int>) = count > limit && limit !in nudgedToday

/** Tap-to-peek copy (spec §5): mood line and details line. [minutes] = today's tracked watch time (P58, M6). */
fun peekLines(count: Int, limit: Int, minutes: Int): Pair<String, String> = when (moodFor(count, limit)) {
    Mood.UNBOTHERED -> "$count. Cute." to "$count of $limit today · about $minutes min"
    Mood.SIDE_EYE -> "$count. I see you." to "$count of $limit today · about $minutes min"
    Mood.REALLY -> "$count of $limit. Really?" to "${limit - count} left · about $minutes min today"
    Mood.EYE_ROLL -> "$count. Sure, one more." to "${count - limit} over · about $minutes min today"
    Mood.ANGRY -> "$count. Put. It. Down." to "${count - limit} over · about $minutes min today"
}

/** Progress bar fill (spec §5): min(pct, 100%). */
fun peekFill(count: Int, limit: Int): Float = (count.toFloat() / limit).coerceIn(0f, 1f)

/** Limit-crossed card copy (spec §6). */
fun limitCrossedLines(count: Int, limit: Int, minutes: Int): Pair<String, String> =
    "$count. You said $limit." to "Wow. About $minutes min today."
