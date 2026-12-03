package com.mrigank.notch

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Local daily totals. Stores ONLY dates, surfaces, counts, seconds, quarter-hour counts and each day's limit
 * (P34, P70): never handles, titles or reel IDs.
 * ponytail: writes run on the main thread; each is one tiny statement. Move to a background thread if it ever shows up in jank.
 */
class DayStore private constructor(context: Context) : SQLiteOpenHelper(context, "notch.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE day (date TEXT NOT NULL, surface TEXT NOT NULL, count INTEGER NOT NULL DEFAULT 0, " +
                "seconds INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (date, surface))"
        )
        db.execSQL("CREATE TABLE active_day (date TEXT PRIMARY KEY)") // service heartbeat (P23, E27)
        createV2(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createV2(db)
    }

    /**
     * v2 (P70, E78): reels per quarter hour (0-95, local time of the count; all apps together) for the danger hour
     * and "by this time yesterday", and the limit in force on each day (last value written that day, OQ-38).
     */
    private fun createV2(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE quarter_count (date TEXT NOT NULL, quarter INTEGER NOT NULL, count INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (date, quarter))")
        db.execSQL("CREATE TABLE day_limit (date TEXT PRIMARY KEY, reel_limit INTEGER NOT NULL)")
    }

    /** +1 reel for [surface] on [date] (yyyy-MM-dd). No UPSERT: minSdk 26 ships SQLite older than 3.24. */
    fun increment(date: String, surface: Surface) = writableDatabase.run {
        execSQL("INSERT OR IGNORE INTO day (date, surface) VALUES (?, ?)", arrayOf(date, surface.key))
        execSQL("UPDATE day SET count = count + 1 WHERE date = ? AND surface = ?", arrayOf(date, surface.key))
    }

    /** +1 reel in quarter hour [quarter] (0-95) of [date]. */
    fun incrementQuarter(date: String, quarter: Int) = writableDatabase.run {
        execSQL("INSERT OR IGNORE INTO quarter_count (date, quarter) VALUES (?, ?)", arrayOf<Any>(date, quarter))
        execSQL("UPDATE quarter_count SET count = count + 1 WHERE date = ? AND quarter = ?", arrayOf<Any>(date, quarter))
    }

    /** The limit in force on [date]; rewritten on every change, so the last value of the day stays (OQ-38). */
    fun setDayLimit(date: String, limit: Int) =
        writableDatabase.execSQL("INSERT OR REPLACE INTO day_limit (date, reel_limit) VALUES (?, ?)", arrayOf<Any>(date, limit))

    fun quarterCounts(): Map<String, IntArray> =
        readableDatabase.rawQuery("SELECT date, quarter, count FROM quarter_count", null).use { c ->
            buildMap<String, IntArray> {
                while (c.moveToNext()) getOrPut(c.getString(0)) { IntArray(96) }[c.getInt(1).coerceIn(0, 95)] = c.getInt(2)
            }
        }

    fun dayLimits(): Map<String, Int> =
        readableDatabase.rawQuery("SELECT date, reel_limit FROM day_limit", null).use { c ->
            buildMap { while (c.moveToNext()) put(c.getString(0), c.getInt(1)) }
        }

    /** +[seconds] of viewer time for [surface] on [date] (L25). */
    fun addSeconds(date: String, surface: Surface, seconds: Int) = writableDatabase.run {
        execSQL("INSERT OR IGNORE INTO day (date, surface) VALUES (?, ?)", arrayOf(date, surface.key))
        execSQL("UPDATE day SET seconds = seconds + ? WHERE date = ? AND surface = ?", arrayOf<Any>(seconds, date, surface.key))
    }

    fun seconds(date: String): Int =
        readableDatabase.rawQuery("SELECT COALESCE(SUM(seconds), 0) FROM day WHERE date = ?", arrayOf(date)).use { c -> c.moveToFirst(); c.getInt(0) }

    /** Every row. Tiny (at most 3 per day); [Stats] filters by DATA_STARTS. */
    fun rows(): List<DayRow> =
        readableDatabase.rawQuery("SELECT date, surface, count, seconds FROM day", null).use { c ->
            buildList {
                while (c.moveToNext()) Surface.entries.firstOrNull { it.key == c.getString(1) }
                    ?.let { add(DayRow(c.getString(0), it, c.getInt(2), c.getInt(3))) }
            }
        }

    fun activeDays(): Set<String> =
        readableDatabase.rawQuery("SELECT date FROM active_day", null).use { c -> buildSet { while (c.moveToNext()) add(c.getString(0)) } }

    fun markActive(date: String) =
        writableDatabase.execSQL("INSERT OR IGNORE INTO active_day (date) VALUES (?)", arrayOf(date))

    fun counts(date: String): Map<Surface, Int> =
        readableDatabase.rawQuery("SELECT surface, count FROM day WHERE date = ?", arrayOf(date)).use { c ->
            buildMap {
                while (c.moveToNext()) Surface.entries.firstOrNull { it.key == c.getString(0) }?.let { put(it, c.getInt(1)) }
            }
        }

    companion object {
        /**
         * Stats, trends and projections ignore every row (counts, time, heartbeat days) dated before this (P65).
         * Earlier rows are test data and the partial 2026-12-03. The live pill count for today is unaffected.
         */
        const val DATA_STARTS = "2026-12-04"

        @Volatile private var instance: DayStore? = null
        fun get(context: Context): DayStore =
            instance ?: synchronized(this) { instance ?: DayStore(context.applicationContext).also { instance = it } }
    }
}
