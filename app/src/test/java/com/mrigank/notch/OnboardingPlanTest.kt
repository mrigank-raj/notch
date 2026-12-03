package com.mrigank.notch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import com.mrigank.notch.OnboardingStep.*

/** M8 (P76, E11, P21): which steps apply, and the accessibility detour. */
class OnboardingPlanTest {
    @Test fun `a fresh phone gets every numbered step`() =
        assertEquals(listOf(WELCOME, LIMIT, ACCESSIBILITY, BATTERY, NOTIFY, TEST), onboardingPlan(false, false, true))

    @Test fun `steps already done are skipped`() {
        assertEquals(listOf(WELCOME, LIMIT, BATTERY, TEST), onboardingPlan(serviceOn = true, batteryExempt = false, askNotify = false))
        assertEquals(listOf(WELCOME, LIMIT, TEST), onboardingPlan(true, true, false))
    }

    @Test fun `the blocked screen shows only when Notch is still off after visiting settings, on Android 13+`() {
        assertNull(afterAccessibility(serviceOn = true, wentToSettings = true, sdk = 35))
        assertEquals(BLOCKED, afterAccessibility(serviceOn = false, wentToSettings = true, sdk = 35))
        assertEquals(ACCESSIBILITY, afterAccessibility(serviceOn = false, wentToSettings = false, sdk = 35))
        assertEquals(ACCESSIBILITY, afterAccessibility(serviceOn = false, wentToSettings = true, sdk = 32))
    }

    @Test fun `limit picker moves in fives within 5 to 500`() {
        assertEquals(55, nudgeLimit(50, true)); assertEquals(45, nudgeLimit(50, false))
        assertEquals(55, nudgeLimit(52, true)); assertEquals(50, nudgeLimit(52, false))
        assertEquals(5, nudgeLimit(5, false)); assertEquals(500, nudgeLimit(500, true))
    }
}
