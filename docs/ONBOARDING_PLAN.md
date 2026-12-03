# M8 onboarding plan (draft for owner approval)

Status: **approved with changes (P76) and built (E85).** The screens below are the final order and copy.
Sources: context.md "Onboarding", PRD F8, L26, P21, E11, E12, E25.

## Look

The stats screen's style: black, no cards, the pill's eyes at ~168×92dp on top, one title (24sp, weight 900),
one grey body (15sp, #8A8A8A), one white pill button, an optional quiet text button under it, and a small grey
"Step {n} of {total}" at the top. Steps that don't apply are skipped and not counted in the total (E11, P21).

## Screens

1. **Hi. I'm Notch.** (Side-eye) I count every reel and short you swipe, and sit at the top of your screen while you do. Nothing leaves your phone. · **Let's go**
2. **How many reels a day?** (Unbothered) Pick a number you'd be fine with. I'll start giving you looks as you get close, and tell you when you're over. · − 50 + · small: You can change it later. Lowering applies right away; raising waits until tomorrow. · **Set limit**
3. **Let me see the screen** (Side-eye; only if Notch is off) Notch uses Android's accessibility access to notice when a reel changes. It doesn't read your messages, collect personal data or send anything anywhere. · small: Tap Open settings, find Notch, and turn it on. · small: Android will warn you that Notch can see your screen. That's how I notice a reel changing. I only look at Instagram, YouTube and Chrome. · **Open settings**
   - Only if Notch is still off when the user comes back (Android 13+): **Android blocked it? Here's the fix** (Really?) Notch didn't come from the Play Store, so Android hides one switch until you allow it. · guide: 1) Tap Open App info. 2) Tap ⋮ in the top-right corner, then Allow restricted settings. 3) Come back and tap Open settings to turn Notch on. · **Open App info** · Open settings
4. **Don't let your phone put me to sleep** (Eye-roll; unless exempt) Some phones switch off apps like Notch to save battery, and then nothing gets counted. · small: On Xiaomi, Realme, Oppo and similar phones, also turn on Autostart for Notch in Settings. · **Keep Notch running** (one-tap system dialog) · Not now
5. **One notification. Only if I'm confused.** (Unbothered; Android 13+, not granted, never asked) If an app update stops me from counting, I'll tell you once that day. That's the only notification I send. · **Allow** · No thanks
6. **Now open a reel** (Unbothered) Open Reels in Instagram, Shorts in YouTube, or a reel in Chrome. When you see me at the top of the screen, you're done. · small: Waiting for your first reel… · small: Don't see me? Check that Notch is on in Accessibility. · Open settings
   - When the pill has appeared: **There you are.** (Side-eye) That's me. I'll be counting. · small: Tip: tap me anytime to see today's numbers. · **See my stats**

## Mechanics (engineering)
- Launcher opens onboarding the first time, then the stats screen (ends E4). The debug screen opens by long-pressing "Notch" on the stats screen (E12).
- Step 7 completes when the service first shows the pill; it records that in the settings file, and onboarding finishes when the user is back in Notch.
- Done once = never shown again.
