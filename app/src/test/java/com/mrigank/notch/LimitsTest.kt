package com.mrigank.notch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LimitsTest {
    private val d1 = "2026-12-02"
    private val d2 = "2026-12-03"

    // --- phrase (P11, E19) ---
    @Test fun `phrase ignores case, punctuation and extra spaces`() {
        assertTrue(LimitRules.phraseOk("I want more reels today"))
        assertTrue(LimitRules.phraseOk("  i want MORE reels today!!  "))
        assertTrue(LimitRules.phraseOk("I want, more reels... today"))
        assertTrue(LimitRules.phraseOk("i   want more   reels today"))
        assertFalse(LimitRules.phraseOk("I want more reels"))
        assertFalse(LimitRules.phraseOk("I want more reel today"))
        assertFalse(LimitRules.phraseOk(""))
    }

    // --- range (P10) ---
    @Test fun `limits outside 5 to 500 are rejected`() {
        assertFalse(LimitRules.inRange(4)); assertTrue(LimitRules.inRange(5))
        assertTrue(LimitRules.inRange(500)); assertFalse(LimitRules.inRange(501))
    }

    // --- moods (P54, spec §2) ---
    @Test fun `mood boundaries for limit 50`() {
        assertEquals(Mood.UNBOTHERED, moodFor(24, 50))  // 48%
        assertEquals(Mood.SIDE_EYE, moodFor(25, 50))    // exactly 50%
        assertEquals(Mood.SIDE_EYE, moodFor(37, 50))    // 74%
        assertEquals(Mood.REALLY, moodFor(38, 50))      // 76%
        assertEquals(Mood.REALLY, moodFor(50, 50))      // exactly the limit: not over (P2)
        assertEquals(Mood.EYE_ROLL, moodFor(51, 50))    // limit + 1
        assertEquals(Mood.EYE_ROLL, moodFor(62, 50))    // 124%
        assertEquals(Mood.ANGRY, moodFor(63, 50))       // 126%
    }

    @Test fun `exact threshold percentages`() {
        assertEquals(Mood.REALLY, moodFor(30, 40))      // exactly 75%
        assertEquals(Mood.EYE_ROLL, moodFor(50, 40))    // exactly 125%: still Eye-roll
        assertEquals(Mood.ANGRY, moodFor(51, 40))       // just over 125%
        assertEquals(Mood.UNBOTHERED, moodFor(0, 5))
    }

    @Test fun `owner report - 382 reels with the default limit is way over, and the nudge is due`() {
        val limit = LimitState().limitOn(d1)                        // default, nothing saved yet (100 since P77)
        assertEquals(100, limit)
        assertEquals(Mood.ANGRY, moodFor(382, limit))
        assertTrue(shouldNudge(383, limit, emptySet()))
    }

    // --- standing limit (P12, E18) ---
    @Test fun `lowering the standing limit applies today and cancels a today-only raise`() {
        val s = LimitState(standing = 50).raiseToday(80, d1).setStanding(30, d1)
        assertEquals(30, s.limitOn(d1))
        assertNull(s.todayRaise)
    }

    @Test fun `raising the standing limit applies from tomorrow`() {
        val s = LimitState(standing = 50).setStanding(60, d1)
        assertEquals(50, s.limitOn(d1))
        assertEquals(60, s.limitOn(d2))
        assertEquals(60, s.normalized(d2).standing) // pending folded in once in force
        assertNull(s.normalized(d2).pending)
    }

    @Test fun `lowering also cancels a pending raise`() {
        val s = LimitState(standing = 50).setStanding(60, d1).setStanding(40, d1)
        assertEquals(40, s.limitOn(d1)); assertEquals(40, s.limitOn(d2))
    }

    // --- today-only raise (P11) ---
    @Test fun `today-only raise lasts today only`() {
        val s = LimitState(standing = 50).raiseToday(80, d1)
        assertEquals(80, s.limitOn(d1))
        assertEquals(50, s.limitOn(d2))
    }

    // --- nudge (P13, P14, E23) ---
    @Test fun `nudge once per limit crossed, again after raising and crossing the new limit`() {
        val nudged = mutableSetOf<Int>()
        fun count(c: Int, limit: Int): Boolean = shouldNudge(c, limit, nudged).also { if (it) nudged += limit }
        assertFalse(count(5, 5))   // at the limit: no nudge (P2)
        assertTrue(count(6, 5))    // limit + 1: nudge
        assertFalse(count(7, 5))   // same limit: no more nudges
        assertFalse(count(8, 8))   // raised today to 8
        assertTrue(count(9, 8))    // crossed the new limit: second nudge
    }

    @Test fun `lowering below today's count nudges on the next counted reel, not before`() {
        // At 9 with limit 10, lower to 5: the mood changes immediately (180% = Angry), a nudge only with the next count.
        assertEquals(Mood.ANGRY, moodFor(9, 5))
        assertTrue(shouldNudge(10, 5, emptySet()))
    }

    // --- tap to peek copy (spec §5, minutes restored in M6, P58) ---
    @Test fun `peek lines for each mood match the spec examples with minutes`() {
        assertEquals("12. Cute." to "12 of 50 today · about 9 min", peekLines(12, 50, 9))
        assertEquals("31. I see you." to "31 of 50 today · about 9 min", peekLines(31, 50, 9))
        assertEquals("44 of 50. Really?" to "6 left · about 9 min today", peekLines(44, 50, 9))
        assertEquals("50 of 50. Really?" to "0 left · about 9 min today", peekLines(50, 50, 9))
        assertEquals("59. Sure, one more." to "9 over · about 9 min today", peekLines(59, 50, 9))
        assertEquals("78. Put. It. Down." to "28 over · about 9 min today", peekLines(78, 50, 9))
    }

    @Test fun `peek bar fill caps at 100 percent`() {
        assertEquals(.24f, peekFill(12, 50), .001f)
        assertEquals(1f, peekFill(50, 50), .001f)
        assertEquals(1f, peekFill(78, 50), .001f)
    }

    @Test fun `limit-crossed card copy matches the spec with minutes`() {
        assertEquals("51. You said 50." to "Wow. About 23 min today.", limitCrossedLines(51, 50, 23))
    }

    @Test fun `new users start at 100 reels a day`() {
        assertEquals(100, LimitRules.DEFAULT)
        assertEquals(100, LimitState().limitOn("2026-12-04"))
    }
}
