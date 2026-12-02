package com.mrigank.notch

/** Where a reel was watched. [key] is what DayStore writes. */
enum class Surface(val key: String) { INSTAGRAM("instagram"), YOUTUBE("youtube"), CHROME("chrome") }

/**
 * Decides when a reel counts. Pure Kotlin (no Android), so it is unit-tested on the PC.
 * Identities are hashes kept in memory only; at most the last one is held (P34).
 */
class DetectionEngine(
    private val missingGraceMs: Long = DetectionConfig.MISSING_IDENTITY_GRACE_MS,
    private val onCount: (Surface) -> Unit,
) {
    /** App viewer (Instagram/YouTube) currently open, or null. */
    var openApp: Surface? = null
        private set
    private var lastIdentity: Int? = null
    private var missingSince: Long? = null
    private var fallbackCounted = false // the current reel was counted by the fallback (identity was missing)
    private var lastChromeId: Int? = null

    /**
     * App viewer state after things settled.
     * @param surface null = no viewer on screen (closes it).
     * @param identity null = viewer open but identity missing (e.g. a sponsored short, or still loading).
     * @param pageJump a real page jump (≥ PAGE_JUMP_MIN_SCREEN_FRACTION of screen height) happened since the last
     *   observation (P42). Only used while identity is missing; identity changes are trusted on their own.
     * @return true if the caller should observe again shortly: identity is missing and may still be loading (E36).
     */
    fun observe(surface: Surface?, identity: Int?, pageJump: Boolean, nowMs: Long): Boolean {
        if (surface == null) {
            openApp = null; lastIdentity = null; missingSince = null; fallbackCounted = false
            return false
        }
        val opened = surface != openApp
        if (opened) { openApp = surface; lastIdentity = null; missingSince = null; fallbackCounted = false }

        // A page jump while a no-identity reel was pending proves that reel was real (e.g. swiped past an ad fast).
        if (missingSince != null && pageJump) { missingSince = null; lastIdentity = null; fallbackCounted = false; onCount(surface) }

        if (identity == null) {
            if (!opened && !pageJump && missingSince == null) return false // small touch / window event: nothing new
            val since = missingSince ?: nowMs.also { missingSince = it }
            if (nowMs - since < missingGraceMs) return true               // maybe still loading: re-check
            missingSince = null; lastIdentity = null                      // genuinely no identity: fallback (P26, E33)
            fallbackCounted = true
            onCount(surface)
            return false
        }
        missingSince = null
        if (fallbackCounted && !pageJump) {                                // late identity of the reel the fallback
            fallbackCounted = false; lastIdentity = identity; return false // already counted: adopt, don't recount (E48)
        }
        fallbackCounted = false
        if (opened || identity != lastIdentity) {                          // first reel counts (P1); any change counts (L10)
            lastIdentity = identity
            onCount(surface)
        }
        return false
    }

    /**
     * Chrome url bar text changed. Counts when the reel ID differs from the LAST reel ID seen (E38), so swiping
     * back counts (A → B → A = 3). URLs without a reel ID (page loading, home page) leave the last ID unchanged.
     */
    fun chromeUrl(url: String) {
        val id = chromeReelId(url)?.hashCode() ?: return  // not a reel URL (or loading): change nothing
        if (id != lastChromeId) { lastChromeId = id; onCount(Surface.CHROME) }
    }

    /** Chrome left the foreground: the next reel seen in Chrome counts again. */
    fun leftChrome() { lastChromeId = null }
}

/** Reel/short ID from Chrome's url bar text, or null if it isn't a reel URL. */
fun chromeReelId(url: String): String? =
    DetectionConfig.CHROME_REEL_URLS.firstNotNullOfOrNull { it.find(url.trim())?.groupValues?.get(1) }

/** YouTube identity from visible viewer descriptions: hash of "@handle" + title (P33). Null if no handle. */
fun ytIdentityFrom(descs: List<String>): Int? {
    val handle = descs.firstOrNull { it.startsWith(DetectionConfig.YT_HANDLE_PREFIX) } ?: return null
    val title = descs.zipWithNext().firstOrNull { it.first.startsWith(DetectionConfig.YT_TITLE_FOLLOWS_PREFIX) }
        ?.second.orEmpty()
    return "$handle\n$title".hashCode()
}
