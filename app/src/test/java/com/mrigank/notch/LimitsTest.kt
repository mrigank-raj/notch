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
        assertEquals(50, LimitState().limitOn(d1))
    }

    // --- colours (P2, L16) ---
    @Test fun `colours for limit 5 match the M5 test plan`() {
        val c = (1..7).map { pillColour(it, 5) }
        assertEquals(listOf(PillColour.GREEN, PillColour.GREEN, PillColour.GREEN, // 1-3: under 75% (3.75)
            PillColour.YELLOW, PillColour.YELLOW,                               // 4-5: from 75% up to the limit
            PillColour.RED, PillColour.RED), c)                                 // 6+: over the limit
    }

    @Test fun `exactly 75 percent is yellow, at the limit is yellow, limit plus one is red`() {
        assertEquals(PillColour.GREEN, pillColour(37, 50))
        assertEquals(PillColour.YELLOW, pillColour(38, 50)) // 38 >= 37.5
        assertEquals(PillColour.YELLOW, pillColour(30, 40)) // exactly 75%
        assertEquals(PillColour.YELLOW, pillColour(50, 50))
        assertEquals(PillColour.RED, pillColour(51, 50))
    }

    @Test fun `owner report - 382 reels with the default limit 50 is red, and so is the nudge`() {
        val limit = LimitState().limitOn(d1)                        // default, nothing saved yet
        assertEquals(50, limit)
        assertEquals(PillColour.RED, pillColour(382, limit))        // pill
        assertTrue(shouldNudge(383, limit, emptySet()))             // next counted reel nudges...
        assertEquals(PillColour.RED, pillColour(383, limit))        // ...in red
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
        // At 9 with limit 10, lower to 5: red immediately (colour), but a nudge only comes with the next count.
        assertEquals(PillColour.RED, pillColour(9, 5))
        assertTrue(shouldNudge(10, 5, emptySet()))
    }
}
