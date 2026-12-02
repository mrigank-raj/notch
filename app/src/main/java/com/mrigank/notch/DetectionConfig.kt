package com.mrigank.notch

/**
 * The ONLY place for detection rules: package names, view IDs, URL patterns, timing values.
 * Every ID/pattern says which device + app version it was verified on. Anything else is UNVERIFIED.
 * Test device "NP1" = Nothing Phone (1) A063, Android 15, Nothing OS V3.2.
 */
object DetectionConfig {
    const val INSTAGRAM = "com.instagram.android"
    const val YOUTUBE = "com.google.android.youtube"
    const val CHROME = "com.android.chrome"
    val TARGET_PACKAGES = setOf(INSTAGRAM, YOUTUBE, CHROME)

    /** 0 during discovery so every scroll event arrives (E28). Final value decided in M2. */
    const val EVENT_NOTIFICATION_TIMEOUT_MS = 0L

    /** Quiet time after the last scroll event before a swipe counts as settled (context.md "about 300ms"). */
    const val SETTLE_MS = 300L

    // --- YouTube app. Verified 2026-12-02 on NP1, YouTube 21.47.483 ---
    /** Present only while the Shorts viewer is on screen. reel_recycler first: it holds the overlay text. */
    val YT_SHORTS_VIEWER_IDS = listOf(
        "$YOUTUBE:id/reel_recycler",
        "$YOUTUBE:id/reel_watch_player",
    )
    /** Source of TYPE_VIEW_SCROLLED per swipe. from/to/itemCount are always -1, so indexes are unusable. */
    const val YT_SWIPE_SOURCE_ID = "$YOUTUBE:id/reel_player_underlay"
    // YT per-short identity: NOT FOUND yet (E28 discovery). Fallback per P26: one settled burst = one swipe.

    // --- Instagram app: UNVERIFIED, not yet tested (app was not installed) ---

    /** Viewer IDs per package. Used to scope viewer-only text discovery (E28). */
    val VIEWER_IDS: Map<String, List<String>> = mapOf(YOUTUBE to YT_SHORTS_VIEWER_IDS)

    // --- Chrome. Verified 2026-12-02 on NP1, Chrome 158.0.8127.42 ---
    /** Shows host + path, no scheme, e.g. "instagram.com/reels/<id>". Changes arrive as TYPE_WINDOW_CONTENT_CHANGED. */
    const val CHROME_URL_BAR_ID = "$CHROME:id/url_bar"
    val CHROME_REEL_URLS = listOf(
        // Verified NP1 / Chrome 158: "instagram.com/reels/<id>", one url_bar change per swipe. /reel/ (singular): UNVERIFIED.
        Regex("""^(?:www\.)?instagram\.com/reels?/([A-Za-z0-9_-]+)"""),
        // Url bar text "m.youtube.com/shorts/<id>" seen on NP1 / Chrome 158; per-swipe events UNVERIFIED.
        Regex("""^(?:m\.|www\.)?youtube\.com/shorts/([A-Za-z0-9_-]+)"""),
    )

    /** Never treated as "left the viewer". Seen firing window events over the viewer on NP1. */
    val IGNORED_PACKAGES = setOf(
        "com.android.systemui",               // volume dialog, notification shade
        "com.google.android.inputmethod.latin", // Gboard
    )
}
