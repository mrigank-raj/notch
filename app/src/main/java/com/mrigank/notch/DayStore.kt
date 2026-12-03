package com.mrigank.notch

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Local daily totals. Stores ONLY dates, surfaces, counts and seconds (P34): never handles, titles or reel IDs.
 * ponytail: writes run on the main thread; each is one tiny statement. Move to a background thread if it ever shows up in jank.
 */
class DayStore private constructor(context: Context) : SQLiteOpenHelper(context, "notch.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE day (date TEXT NOT NULL, surface TEXT NOT NULL, count INTEGER NOT NULL DEFAULT 0, " +
                "seconds INTEGER NOT NULL DEFAULT 0, PRIMARY KEY (date, surface))"
        )
        db.execSQL("CREATE TABLE active_day (date TEXT PRIMARY KEY)") // service heartbeat (P23, E27)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    /** +1 reel for [surface] on [date] (yyyy-MM-dd). No UPSERT: minSdk 26 ships SQLite older than 3.24. */
    fun increment(date: String, surface: Surface) = writableDatabase.run {
        execSQL("INSERT OR IGNORE INTO day (date, surface) VALUES (?, ?)", arrayOf(date, surface.key))
        execSQL("UPDATE day SET count = count + 1 WHERE date = ? AND surface = ?", arrayOf(date, surface.key))
    }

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
