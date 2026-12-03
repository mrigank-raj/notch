package com.mrigank.notch

import android.content.Context

/** SharedPreferences storage for the limit (E18) and today's nudges (E23). Excluded from backup (E26). */
class LimitStore(context: Context) {
    private val days = DayStore.get(context)
    private val prefs = context.applicationContext.getSharedPreferences("notch_settings", Context.MODE_PRIVATE)

    fun limits(date: String): LimitState = LimitState(
        standing = prefs.getInt(STANDING, LimitRules.DEFAULT),
        pending = prefs.getInt(PENDING, 0).takeIf { it > 0 },
        pendingFrom = prefs.getString(PENDING_FROM, null),
        todayRaise = prefs.getInt(RAISE, 0).takeIf { it > 0 },
        todayRaiseDate = prefs.getString(RAISE_DATE, null),
    ).normalized(date)

    /** False until a limit has ever been saved (a fresh install): onboarding's first limit then applies right away. */
    fun hasLimit() = prefs.contains(STANDING)

    fun save(s: LimitState) = prefs.edit()
        .putInt(STANDING, s.standing)
        .putInt(PENDING, s.pending ?: 0).putString(PENDING_FROM, s.pendingFrom)
        .putInt(RAISE, s.todayRaise ?: 0).putString(RAISE_DATE, s.todayRaiseDate)
        .apply()
        .also { java.time.LocalDate.now().toString().let { d -> days.setDayLimit(d, s.limitOn(d)) } } // per-day limit (P70)

    /** Limit values already nudged on [date] (resets at midnight, E9). */
    fun nudged(date: String): Set<Int> =
        if (prefs.getString(NUDGED_DATE, null) != date) emptySet()
        else prefs.getStringSet(NUDGED, emptySet()).orEmpty().mapNotNull(String::toIntOrNull).toSet()

    fun addNudged(date: String, limit: Int) {
        val set = nudged(date) + limit
        prefs.edit().putString(NUDGED_DATE, date).putStringSet(NUDGED, set.map(Int::toString).toSet()).apply()
    }

    private companion object {
        const val STANDING = "standing_limit"; const val PENDING = "pending_limit"; const val PENDING_FROM = "pending_from"
        const val RAISE = "today_raise"; const val RAISE_DATE = "today_raise_date"
        const val NUDGED = "nudged_limits"; const val NUDGED_DATE = "nudged_date"
    }
}
