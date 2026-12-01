package com.mrigank.notch

/**
 * The ONLY place for detection rules: package names, view IDs, URL patterns, timing values.
 * Anything marked UNVERIFIED must be confirmed on device via the debug screen.
 *
 * Reels/Shorts viewer IDs and Chrome URL patterns get added in M2/M6, after M1 logs show the real values.
 */
object DetectionConfig {
    const val INSTAGRAM = "com.instagram.android"
    const val YOUTUBE = "com.google.android.youtube"
    const val CHROME = "com.android.chrome"
    val TARGET_PACKAGES = setOf(INSTAGRAM, YOUTUBE, CHROME)

    /** Min gap between events of the same type delivered to the service. Tune after M1. */
    const val EVENT_NOTIFICATION_TIMEOUT_MS = 100L
}
