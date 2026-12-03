package com.mrigank.notch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** M7 watch (P5, P9, E15, E17): 5+ min in one Instagram/YouTube visit, 20+ settled swipes, no count. */
class BrokenWatchTest {
    private val yt = DetectionConfig.YOUTUBE; private val ig = DetectionConfig.INSTAGRAM
    private val min = 60_000L
    private fun watch() = BrokenWatch(DetectionConfig.BROKEN_WINDOW_MS, DetectionConfig.BROKEN_MIN_SWIPES)
    /** [n] swipes in [p] spread evenly from [from] to [to]; returns how many fired. */
    private fun BrokenWatch.swipes(p: String, n: Int, from: Long, to: Long) =
        (1..n).count { i -> swipe(p, from + (to - from) * i / n) }

    @Test fun `thresholds are 5 minutes and 20 swipes`() {
        assertEquals(5 * min, DetectionConfig.BROKEN_WINDOW_MS); assertEquals(20, DetectionConfig.BROKEN_MIN_SWIPES)
    }

    @Test fun `fires once 5 minutes and 20 swipes are both reached, then restarts`() {
        val w = watch(); w.foreground(yt, 0)
        assertEquals(1, w.swipes(yt, 20, 0, 5 * min))   // the 20th swipe lands at exactly 5:00
        assertFalse(w.swipe(yt, 5 * min + 1000))       // a fresh window, not an alert on every swipe
    }

    @Test fun `20 swipes in under 5 minutes do not fire until a swipe after 5 minutes`() {
        val w = watch(); w.foreground(yt, 0)
        assertEquals(0, w.swipes(yt, 30, 0, 4 * min))
        assertTrue(w.swipe(yt, 5 * min))
    }

    @Test fun `5 minutes with fewer than 20 swipes does not fire`() {
        val w = watch(); w.foreground(ig, 0)
        assertEquals(0, w.swipes(ig, 19, 0, 10 * min))
    }

    @Test fun `any count restarts the window`() {
        val w = watch(); w.foreground(yt, 0)
        w.swipes(yt, 19, 0, 4 * min)
        w.counted(4 * min)
        assertEquals(0, w.swipes(yt, 19, 4 * min, 9 * min))
        assertTrue(w.swipe(yt, 9 * min + 1))
    }

    @Test fun `leaving the app or switching apps restarts the window`() {
        val w = watch(); w.foreground(yt, 0)
        w.swipes(yt, 19, 0, 4 * min)
        w.foreground(null, 4 * min); w.foreground(yt, 6 * min)
        assertFalse(w.swipe(yt, 6 * min + 1000))
        w.swipes(yt, 18, 6 * min, 10 * min)
        assertFalse(w.swipe(ig, 11 * min)) // Instagram is a new visit
    }

    @Test fun `staying in the same app keeps the window`() {
        val w = watch(); w.foreground(yt, 0)
        w.foreground(yt, 2 * min) // more events from the same app change nothing
        assertEquals(1, w.swipes(yt, 20, 0, 5 * min))
    }
}
