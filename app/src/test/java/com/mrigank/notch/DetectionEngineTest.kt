package com.mrigank.notch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectionEngineTest {
    private val counts = mutableListOf<Surface>()
    private val engine = DetectionEngine(missingGraceMs = 1000) { counts += it }
    private val yt = Surface.YOUTUBE
    private val ig = Surface.INSTAGRAM

    @Test fun `first reel counts when the viewer opens (P1)`() {
        engine.observe(yt, 1, pageJump = false, nowMs = 0)
        assertEquals(1, counts.size)
    }

    @Test fun `swipe to a new reel counts, snap-back to the same reel does not`() {
        engine.observe(yt, 1, false, 0)
        engine.observe(yt, 1, pageJump = true, nowMs = 1000) // snap-back: same identity
        engine.observe(yt, 2, pageJump = true, nowMs = 2000) // real swipe
        assertEquals(2, counts.size)
    }

    @Test fun `back-swipe to an earlier reel counts (L10)`() {
        engine.observe(ig, 2, false, 0)
        engine.observe(ig, 3, true, 1000)
        engine.observe(ig, 2, true, 2000)
        assertEquals(3, counts.size)
    }

    @Test fun `repeated settles on one reel count once`() {
        repeat(5) { engine.observe(yt, 7, it > 0, it * 100L) }
        assertEquals(1, counts.size)
    }

    @Test fun `leaving and re-entering counts the reel on screen again (E14)`() {
        engine.observe(yt, 1, false, 0)
        engine.observe(null, null, false, 100)
        engine.observe(yt, 1, false, 200)
        assertEquals(2, counts.size)
        assertNull(engine.observe(null, null, false, 300).let { engine.openApp })
    }

    @Test fun `late-loading identity on one short counts once, not twice (E36)`() {
        engine.observe(yt, 1, false, 0)
        assertTrue(engine.observe(yt, null, pageJump = true, nowMs = 1000))  // swipe, details not loaded: re-check
        assertTrue(engine.observe(yt, null, pageJump = false, nowMs = 1250)) // still loading
        assertFalse(engine.observe(yt, 2, pageJump = false, nowMs = 1500))   // loaded: counted by identity
        engine.observe(yt, 2, pageJump = true, nowMs = 3000)                 // later snap-back on the same short
        assertEquals(listOf(yt, yt), counts)
    }

    @Test fun `owner's 3x late-load sequence counts the slow short once (P42, E48)`() {
        // Measured 2026-12-02: page jump onto a short whose details load late, a 305px touch, then a 4px touch.
        engine.observe(yt, 1, false, 0)                                   // previous short
        assertTrue(engine.observe(yt, null, pageJump = true, nowMs = 1000))  // jump onto the slow short: pending
        assertTrue(engine.observe(yt, null, pageJump = false, nowMs = 1600)) // 305px touch: below threshold, no count
        assertFalse(engine.observe(yt, null, pageJump = false, nowMs = 2000))// grace over: fallback counts it once
        engine.observe(yt, 9, pageJump = false, nowMs = 3900)             // 4px touch, details finally loaded
        assertEquals(2, counts.size)                                      // previous + slow short, not 4
    }

    @Test fun `after a fallback count, a real jump to a new short still counts`() {
        engine.observe(yt, 1, false, 0)
        engine.observe(yt, null, true, 1000); engine.observe(yt, null, false, 2000) // fallback: 2
        engine.observe(yt, 5, pageJump = true, nowMs = 3000)                         // real swipe: 3
        assertEquals(3, counts.size)
    }

    @Test fun `snap-back on an ad does not count the ad again`() {
        engine.observe(yt, 1, false, 0)
        engine.observe(yt, null, true, 1000); engine.observe(yt, null, false, 2000) // ad counted: 2
        assertTrue(engine.observe(yt, null, pageJump = false, nowMs = 3000))       // small touch on the ad: re-check
        assertFalse(engine.observe(yt, null, pageJump = false, nowMs = 4500))      // still no identity, no jump: 0
        assertEquals(2, counts.size)
    }

    @Test fun `normal short counts when its identity loads late, even if the jump was not detected (E50)`() {
        engine.observe(yt, 1, false, 0)
        assertTrue(engine.observe(yt, null, pageJump = false, nowMs = 1000)) // jump mismeasured, details loading
        assertFalse(engine.observe(yt, 2, pageJump = false, nowMs = 1500))   // details loaded: new short
        assertEquals(2, counts.size)
    }

    @Test fun `identity briefly missing during a snap-back does not count`() {
        engine.observe(yt, 1, false, 0)
        engine.observe(yt, null, pageJump = false, nowMs = 1000)
        engine.observe(yt, 1, pageJump = false, nowMs = 1250)                // same short
        assertEquals(1, counts.size)
    }

    @Test fun `no identity and no jump expires without counting and keeps the last short`() {
        engine.observe(yt, 1, false, 0)
        engine.observe(yt, null, false, 1000)
        assertFalse(engine.observe(yt, null, false, 2100))                    // grace over: no jump, no count
        engine.observe(yt, 1, false, 3000)                                    // same short reappears
        assertEquals(1, counts.size)
    }

    @Test fun `short with no identity (ad) counts once after the grace period (E33)`() {
        engine.observe(yt, 1, false, 0)
        assertTrue(engine.observe(yt, null, true, 1000))
        assertTrue(engine.observe(yt, null, false, 1500))
        assertFalse(engine.observe(yt, null, false, 2000)) // grace over: fallback count
        assertEquals(2, counts.size)
    }

    @Test fun `back-swipe from an ad to the previous short counts (E33)`() {
        engine.observe(yt, 1, false, 0)
        engine.observe(yt, null, true, 1000); engine.observe(yt, null, false, 2000) // ad counted
        engine.observe(yt, 1, true, 3000)                                         // back to short 1
        assertEquals(3, counts.size)
    }

    @Test fun `swiping past an ad within the grace period still counts the ad`() {
        engine.observe(yt, 1, false, 0)
        engine.observe(yt, null, true, 1000) // ad, pending
        engine.observe(yt, 2, true, 1400)    // swiped on before grace ended
        assertEquals(3, counts.size)
    }

    @Test fun `window events on the same reel count nothing`() {
        engine.observe(yt, 1, false, 0)
        engine.observe(yt, 1, false, 500)
        assertFalse(engine.observe(yt, 1, pageJump = false, nowMs = 900))
        assertEquals(1, counts.size)
    }

    @Test fun `switching from one app viewer to another counts the new first reel`() {
        engine.observe(yt, 1, false, 0)
        engine.observe(ig, 1, false, 100)
        assertEquals(listOf(yt, ig), counts)
    }

    // --- Chrome ---

    @Test fun `chrome counts each new reel ID and ignores repeats during page load`() {
        engine.chromeUrl("youtube.com/shorts")             // loading, no ID
        engine.chromeUrl("m.youtube.com/shorts/abc123")
        engine.chromeUrl("m.youtube.com/shorts/abc123")    // repeat
        engine.chromeUrl("m.youtube.com/shorts/xyz_9-Q")
        assertEquals(2, counts.size)
    }

    @Test fun `chrome swipe back counts, like the apps (A then B then A = 3)`() {
        engine.chromeUrl("instagram.com/reels/A1")
        engine.chromeUrl("instagram.com/reels/B2")
        engine.chromeUrl("instagram.com/reels/A1")
        assertEquals(3, counts.size)
    }

    @Test fun `chrome non-reel URL in between does not recount the same reel`() {
        engine.chromeUrl("instagram.com/reels/DgZjY1")
        engine.chromeUrl("instagram.com/")
        engine.chromeUrl("instagram.com/reels/DgZjY1")
        assertEquals(1, counts.size)
    }

    @Test fun `chrome counts the same reel again after leaving Chrome`() {
        engine.chromeUrl("instagram.com/reels/DgZjY1")
        engine.leftChrome()
        engine.chromeUrl("instagram.com/reels/DgZjY1")
        assertEquals(2, counts.size)
    }

    @Test fun `viewerOpen follows app viewers and Chrome reel pages (pill)`() {
        assertFalse(engine.viewerOpen)
        engine.observe(yt, 1, false, 0); assertTrue(engine.viewerOpen)
        engine.observe(null, null, false, 100); assertFalse(engine.viewerOpen)
        engine.chromeUrl("instagram.com/reels/A1"); assertTrue(engine.viewerOpen)
        engine.chromeUrl("instagram.com/"); assertFalse(engine.viewerOpen)
        engine.chromeUrl("instagram.com/reels/A1"); assertTrue(engine.viewerOpen)
        engine.leftChrome(); assertFalse(engine.viewerOpen)
    }

    @Test fun `reel ID parsing for every verified pattern`() {
        assertEquals("DgZjY1", chromeReelId("instagram.com/reels/DgZjY1/"))
        assertEquals("DgZjY1", chromeReelId("www.instagram.com/reel/DgZjY1"))
        assertEquals("xOZz2obYoV0", chromeReelId("m.youtube.com/shorts/xOZz2obYoV0"))
        assertEquals("xOZz2obYoV0", chromeReelId("https://www.youtube.com/shorts/xOZz2obYoV0?feature=share"))
        assertNull(chromeReelId("instagram.com/"))
        assertNull(chromeReelId("m.youtube.com/watch?v=abc"))
        assertNull(chromeReelId("evil.com/instagram.com/reels/x"))
    }

    // --- YouTube identity ---

    @Test fun `youtube identity uses handle and title, and needs a handle`() {
        val a = listOf("Go to channel @chan", "@chan", "Subscribe to @chan.", "Title A", "Save")
        val b = listOf("Go to channel @chan", "@chan", "Subscribe to @chan.", "Title B", "Save")
        assertEquals(ytIdentityFrom(a), ytIdentityFrom(a.toList()))
        assertTrue(ytIdentityFrom(a) != ytIdentityFrom(b)) // same channel, different short
        assertNull(ytIdentityFrom(listOf("Regain: Study Timer", "Sponsored", "Install"))) // ad: no handle
    }
}
