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

    /** In-app browser discovery (2026-12-04): the Google app's own browser window. Verbose-only logging, no counting yet. */
    const val GOOGLE_APP = "com.google.android.googlequicksearchbox"
    val DISCOVERY_PACKAGES = setOf(GOOGLE_APP, CHROME)

    /** Event batching (E37). 0 overflowed logcat in M1; 100 still delivered every swipe and url bar change. */
    const val EVENT_NOTIFICATION_TIMEOUT_MS = 100L

    /** Quiet time after the last scroll event before a swipe counts as settled (context.md "about 300ms"). */
    const val SETTLE_MS = 300L

    /** Identity missing after a swipe: re-check every RECHECK for up to GRACE before using the fallback (E36). */
    const val MISSING_IDENTITY_GRACE_MS = 1000L
    const val MISSING_IDENTITY_RECHECK_MS = 250L

    /** Another app's window event while a reels app still owns the active window (mid-transition or overlay app):
     *  look again after this delay before deciding the user stayed (E55). */
    const val LEFT_RECHECK_MS = 500L

    /** Viewer time pauses after this long with no swipe; the time up to the pause counts (L22, P4). */
    const val SESSION_IDLE_MS = 120_000L

    /** Very faint haptic tick when the pill's mood changes (P81). Owner is judging it in daily use: false switches it off. */
    const val HAPTIC_MOOD_TICK = true

    /** Broken-detection alert (P5, P9): this long in the Instagram/YouTube app with this many settled swipes and no count. */
    const val BROKEN_WINDOW_MS = 5 * 60_000L
    const val BROKEN_MIN_SWIPES = 20

    /**
     * A settled burst is a real page jump if its largest single scroll delta on the swipe source is at least this
     * fraction of the full screen height (P42). Only used while identity is missing.
     * Measured 2026-12-02 on NP1 (1080x2400), YouTube 21.47.483, owner's hand: non-swipes max 513 px (0.21),
     * real swipes min 612 px (0.255). adb re-run: identical scripted swipes read ~1595 OR 569-593 px (100ms batching
     * merges the snap step), so 0.25 undercounted. 0.15 = 360 px on NP1 (P44). Tune with the debug log's "maxJump".
     */
    const val PAGE_JUMP_MIN_SCREEN_FRACTION = 0.15f

    // --- YouTube app. Verified 2026-12-02 on NP1, YouTube 21.47.483 ---
    /** Present only while the Shorts viewer is on screen. reel_recycler first: it holds the overlay text. */
    val YT_SHORTS_VIEWER_IDS = listOf(
        "$YOUTUBE:id/reel_recycler",
        "$YOUTUBE:id/reel_watch_player",
    )
    /** Source of TYPE_VIEW_SCROLLED per swipe. from/to/itemCount are always -1, so indexes are unusable. */
    const val YT_SWIPE_SOURCE_ID = "$YOUTUBE:id/reel_player_underlay"
    /**
     * YT per-short identity (P33): visible descriptions inside the viewer. The handle node's description is
     * exactly "@handle". Identity = handle + title; only a hash is kept, in memory (P34).
     * If the handle is missing, fall back to one settled burst on YT_SWIPE_SOURCE_ID = one swipe (P26).
     */
    const val YT_HANDLE_PREFIX = "@"
    /** The title is the description right after "Subscribe to @handle.". English UI only (P35, OQ-25). */
    const val YT_TITLE_FOLLOWS_PREFIX = "Subscribe to "

    // --- Instagram app ---
    /**
     * One entry per known layout (Instagram A/B tests layouts across users, P40). The viewer is open while ANY
     * listed node isVisibleToUser (Instagram keeps hidden ones in the tree). Identity = that pager's
     * TYPE_VIEW_SCROLLED from/to index. Never use "$INSTAGRAM:id/clips_tab": it is the bottom-bar button.
     */
    val IG_REELS_VIEWER_IDS = listOf(
        // Reels-tab layout. Verified 2026-12-02 on NP1, Instagram 457.0.0.55.73: index +1 per swipe (5/5).
        "$INSTAGRAM:id/clips_viewer_view_pager",
        // No-Reels-tab layout (reels full-screen in the home feed): signal UNKNOWN, under investigation (P40).
    )

    // --- Chrome. Verified 2026-12-02 on NP1, Chrome 158.0.8127.42 ---
    /** Shows host + path, no scheme, e.g. "instagram.com/reels/<id>". Changes arrive as TYPE_WINDOW_CONTENT_CHANGED. */
    const val CHROME_URL_BAR_ID = "$CHROME:id/url_bar"
    /** Count only when the captured ID differs from the last one: page load fires several url bar changes. */
    val CHROME_REEL_URLS = listOf(
        // Verified NP1 / Chrome 158: "instagram.com/reels/<id>", one url_bar change per swipe (5/5). /reel/ (singular): UNVERIFIED.
        Regex("""^(?:https?://)?(?:www\.)?instagram\.com/reels?/([A-Za-z0-9_-]+)"""),
        // Verified NP1 / Chrome 158: "m.youtube.com/shorts/<id>", one url_bar change per swipe (5/5), 3 extra on load.
        Regex("""^(?:https?://)?(?:m\.|www\.)?youtube\.com/shorts/([A-Za-z0-9_-]+)"""),
    )

    /**
     * Chrome's top controls (holds the address bar). The pill sits below its bottom edge (P64). Seen in the window
     * tree on NP1 / Chrome 158 (M1 logs). Fallback: the url bar's bottom edge.
     */
    const val CHROME_TOP_CONTROLS_ID = "$CHROME:id/control_container"

    /** Pill top edge = top of the reel content + this gap, per surface (P64). Apps: content starts below the status bar. */
    val PILL_GAP_DP = mapOf(Surface.INSTAGRAM to 10, Surface.YOUTUBE to 10, Surface.CHROME to 10)

    /** Never treated as "left the viewer". Seen firing window events over the viewer on NP1. */
    val IGNORED_PACKAGES = setOf(
        "com.android.systemui",               // volume dialog, notification shade
        "com.google.android.inputmethod.latin", // Gboard
    )
}
