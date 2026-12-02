package com.mrigank.notch

import org.junit.Assert.assertEquals
import org.junit.Test

class MoodMotionTest {
    private val eps = 0.01f

    @Test fun `easing curves hit their ends and the CSS ease-in-out midpoint`() {
        assertEquals(0f, Bezier.EASE_IN_OUT.at(0f), eps)
        assertEquals(1f, Bezier.EASE_IN_OUT.at(1f), eps)
        assertEquals(.5f, Bezier.EASE_IN_OUT.at(.5f), eps)  // symmetric curve
        assertEquals(.5f, Bezier.LINEAR.at(.5f), eps)
    }

    @Test fun `keyframe stops are hit exactly and loops repeat`() {
        // Unbothered drift: 25%..45% holds at x = -5, 65%..85% at +4 (6 s loop)
        assertEquals(-5f, MoodMotion.eyes(Mood.UNBOTHERED, 1500).pupilX, eps)  // 25%
        assertEquals(-5f, MoodMotion.eyes(Mood.UNBOTHERED, 2700).pupilX, eps)  // 45%
        assertEquals(4f, MoodMotion.eyes(Mood.UNBOTHERED, 4500).pupilX, eps)   // 75%
        assertEquals(-5f, MoodMotion.eyes(Mood.UNBOTHERED, 6000 + 1500).pupilX, eps) // next loop
    }

    @Test fun `blink closes fully at 88 percent and the island breathes to 1_04`() {
        assertEquals(1f, MoodMotion.eyes(Mood.UNBOTHERED, 4400).lidL, eps)          // 88% of 5 s
        assertEquals(.4f, MoodMotion.eyes(Mood.UNBOTHERED, 4550).lidL, eps)         // 91%: back to the heavier rest (P62)
        assertEquals(1.04f, MoodMotion.island(Mood.UNBOTHERED, 1500).scaleX, eps)  // 50% of 3 s
    }

    @Test fun `eye-roll holds up under the lids from 65 to 85 percent`() {
        val p = MoodMotion.eyes(Mood.EYE_ROLL, (3200 * .75).toLong())
        assertEquals(1f, p.pupilX, eps); assertEquals(-11f, p.pupilY, eps); assertEquals(.44f, p.lidL, eps); assertEquals(3f, p.browLY, eps)
        assertEquals(.92f, MoodMotion.island(Mood.EYE_ROLL, (3200 * .75).toLong()).scaleY, eps)
    }

    @Test fun `angry brows throb to 28 degrees and the glow peaks at 90 percent`() {
        val p = MoodMotion.eyes(Mood.ANGRY, 600)
        assertEquals(28f, p.browLRot, eps); assertEquals(-28f, p.browRRot, eps); assertEquals(.72f, p.pupilScale, eps)
        assertEquals(.9f, MoodMotion.island(Mood.ANGRY, 600).glow, eps)
        assertEquals(-5f, MoodMotion.island(Mood.ANGRY, 1480).tx, eps)  // shake at 74% of 2 s
    }

    @Test fun `really brow springs to -10 at 8 percent and side-eye darts to 8_5 at 88 percent`() {
        assertEquals(-10f, MoodMotion.eyes(Mood.REALLY, 192).browRY, eps)
        assertEquals(1.09f, MoodMotion.island(Mood.REALLY, 192).scaleX, eps)
        assertEquals(8.5f, MoodMotion.eyes(Mood.SIDE_EYE, 3960).pupilX, eps)
    }
}
