package com.mrigank.notch

/**
 * Onboarding (P77; ONBOARDING_LIMIT_DAYONE_SPEC.md "Onboarding: 3 screens, 1 permission"). BLOCKED is a detour from
 * ACCESS; DONE follows the last numbered screen. Battery and notifications are asked later, on the stats screen.
 */
enum class OnboardingStep(val number: Int?) { HOOK(1), ACCESS(2), BLOCKED(2), TEST(3), DONE(null) }

/** The screen after [s]. ACCESS is skipped when Notch is already on (E11). */
fun nextStep(s: OnboardingStep, serviceOn: Boolean): OnboardingStep = when (s) {
    OnboardingStep.HOOK -> if (serviceOn) OnboardingStep.TEST else OnboardingStep.ACCESS
    OnboardingStep.ACCESS, OnboardingStep.BLOCKED -> OnboardingStep.TEST
    OnboardingStep.TEST, OnboardingStep.DONE -> OnboardingStep.DONE
}

/**
 * Coming back to the accessibility screen: Notch on = move on (null); still off after visiting settings = the
 * "Android blocked me." screen, only where restricted settings exist (Android 13+); otherwise stay.
 */
fun afterAccessibility(serviceOn: Boolean, wentToSettings: Boolean, sdk: Int): OnboardingStep? = when {
    serviceOn -> null
    wentToSettings && sdk >= 33 -> OnboardingStep.BLOCKED
    else -> OnboardingStep.ACCESS
}

/** The hook's reaction next to the guess (spec 1/3). */
fun guessReaction(g: Int) = when {
    g <= 10 -> "bold."
    g <= 40 -> "we will see."
    g <= 100 -> "honest. respect."
    else -> "oh no."
}

/** Hook ruler range and start (spec 1/3). */
const val GUESS_MIN = 0
const val GUESS_MAX = 500
const val GUESS_START = 30
