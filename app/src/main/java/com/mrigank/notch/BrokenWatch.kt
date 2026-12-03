package com.mrigank.notch

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * Broken-detection watch (M7; P5, P9, E15, E17; DETECTION.md §7b). Pure Kotlin; monotonic ms are passed in.
 * One window per Instagram/YouTube app visit: it restarts when that app comes to the front, on leaving it, and on
 * any count. It fires on a settled swipe once the window is [windowMs] old with [minSwipes] settled swipes and no
 * count (any count restarts the window, so "0 counts" holds by construction), then restarts so it can't refire at once.
 */
class BrokenWatch(private val windowMs: Long, private val minSwipes: Int) {
    private var pkg: String? = null
    /** The app whose visit is being watched, or null. */
    val app: String? get() = pkg
    private var since = 0L
    private var swipes = 0

    /** The front app is [p] (an Instagram/YouTube package), or null = anything else, including screen off. True = window restarted. */
    fun foreground(p: String?, now: Long): Boolean {
        if (p == pkg) return false
        pkg = p; since = now; swipes = 0
        return true
    }

    /** For the debug log: "{swipes} swipes, {age}s". */
    fun tally(now: Long) = "$swipes swipes, ${(now - since) / 1000}s" 

    fun counted(now: Long) { since = now; swipes = 0 }

    /** A settled swipe in [p]. True = fire the alert now. */
    fun swipe(p: String, now: Long): Boolean {
        foreground(p, now)
        swipes++
        if (now - since < windowMs || swipes < minSwipes) return false
        since = now; swipes = 0
        return true
    }
}

/**
 * Alert state in the settings file (E15): the banner shows while today's alert is active; the next counted reel
 * clears it and removes the notification if it's still showing (detection works again). The notification goes out at most once per date (P5), and only with
 * permission (P21; asked in onboarding, E25).
 */
class AlertStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("notch_settings", Context.MODE_PRIVATE)

    fun active(today: String) = prefs.getString(ALERT_DATE, null) == today

    /** Detection works again: drop the banner and take back a notification that's still showing. */
    fun clear() {
        if (!prefs.contains(ALERT_DATE)) return
        prefs.edit().remove(ALERT_DATE).apply()
        app.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
    }

    /** Raise today's alert; returns true if a notification was posted. */
    fun raise(today: String): Boolean {
        prefs.edit().putString(ALERT_DATE, today).apply()
        if (prefs.getString(NOTIFIED_DATE, null) == today || !canNotify()) return false
        prefs.edit().putString(NOTIFIED_DATE, today).apply()
        val nm = app.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Detection alerts", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(app, 0, Intent(app, StatsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        nm.notify(NOTIFICATION_ID, android.app.Notification.Builder(app, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle(TITLE).setContentText(TEXT)
            .setStyle(android.app.Notification.BigTextStyle().bigText(TEXT))
            .setContentIntent(open).setAutoCancel(true)
            .build())
        return true
    }

    private fun canNotify() =
        if (Build.VERSION.SDK_INT >= 33) app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        else app.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    companion object {
        const val TITLE = "Notch might be confused"
        const val TEXT = "You've been scrolling but nothing got counted. An app update may have changed things."
        private const val ALERT_DATE = "alert_date"
        private const val NOTIFIED_DATE = "alert_notified_date"
        private const val CHANNEL = "alerts"
        private const val NOTIFICATION_ID = 1
    }
}
