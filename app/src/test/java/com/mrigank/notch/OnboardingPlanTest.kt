package com.mrigank.notch

import com.mrigank.notch.OnboardingStep.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Onboarding (P77, P78): the 3 screens, the blocked detour, the guess reaction. */
class OnboardingPlanTest {
    @Test fun `hook, accessibility, test, done - accessibility skipped when Notch is already on`() {
        assertEquals(ACCESS, nextStep(HOOK, serviceOn = false))
        assertEquals(TEST, nextStep(HOOK, serviceOn = true))
        assertEquals(TEST, nextStep(ACCESS, false)); assertEquals(TEST, nextStep(BLOCKED, false))
        assertEquals(DONE, nextStep(TEST, true))
    }

    @Test fun `screens are numbered out of 3 - blocked shares 2 and done has none`() {
        assertEquals(listOf(1, 2, 2, 3, null), OnboardingStep.entries.map { it.number })
    }

    @Test fun `the blocked screen shows only when Notch is still off after visiting settings, on Android 13+`() {
        assertNull(afterAccessibility(serviceOn = true, wentToSettings = true, sdk = 35))
        assertEquals(BLOCKED, afterAccessibility(serviceOn = false, wentToSettings = true, sdk = 35))
        assertEquals(ACCESS, afterAccessibility(serviceOn = false, wentToSettings = false, sdk = 35))
        assertEquals(ACCESS, afterAccessibility(serviceOn = false, wentToSettings = true, sdk = 32))
    }

    @Test fun `guess reactions at the boundaries`() {
        assertEquals("bold.", guessReaction(0)); assertEquals("bold.", guessReaction(10))
        assertEquals("we will see.", guessReaction(11)); assertEquals("we will see.", guessReaction(40))
        assertEquals("honest. respect.", guessReaction(41)); assertEquals("honest. respect.", guessReaction(100))
        assertEquals("oh no.", guessReaction(101)); assertEquals("oh no.", guessReaction(500))
        assertEquals(30, GUESS_START)
    }
}
