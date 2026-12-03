package com.mrigank.notch

/** Onboarding steps (M8, P76; docs/ONBOARDING_PLAN.md). BLOCKED is a detour from ACCESSIBILITY, not a numbered step. */
enum class OnboardingStep { WELCOME, LIMIT, ACCESSIBILITY, BLOCKED, BATTERY, NOTIFY, TEST }

/**
 * The numbered steps that apply, decided once when onboarding starts (E11, P21, P76): accessibility only if Notch isn't
 * on, battery only if not already exempt, notifications only on Android 13+ when not granted and never asked (E25).
 */
fun onboardingPlan(serviceOn: Boolean, batteryExempt: Boolean, askNotify: Boolean): List<OnboardingStep> = buildList {
    add(OnboardingStep.WELCOME); add(OnboardingStep.LIMIT)
    if (!serviceOn) add(OnboardingStep.ACCESSIBILITY)
    if (!batteryExempt) add(OnboardingStep.BATTERY)
    if (askNotify) add(OnboardingStep.NOTIFY)
    add(OnboardingStep.TEST)
}

/**
 * Coming back to the accessibility step (P76): Notch on = move on; still off after the user went to settings = the
 * "Android blocked it?" detour, but only where restricted settings exist (Android 13+); otherwise stay.
 */
fun afterAccessibility(serviceOn: Boolean, wentToSettings: Boolean, sdk: Int): OnboardingStep? = when {
    serviceOn -> null // next step in the plan
    wentToSettings && sdk >= 33 -> OnboardingStep.BLOCKED
    else -> OnboardingStep.ACCESSIBILITY
}

/** Limit picker: steps of 5 within the allowed range (P10). */
fun nudgeLimit(n: Int, up: Boolean) = (if (up) n + 5 - n % 5 else n - 5 + (if (n % 5 == 0) 0 else 5 - n % 5))
    .coerceIn(LimitRules.MIN, LimitRules.MAX)
