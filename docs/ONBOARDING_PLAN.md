# M8 onboarding plan (draft for owner approval)

Status: **draft, nothing built.** Wording is mine and needs owner approval (rule: I don't decide product copy).
Sources: context.md "Onboarding", PRD F8, L26, P21, E11, E12, E25.

## Look

The stats screen's style: black, no cards, the pill's eyes at ~168×92dp on top, one title (24sp, weight 900),
one grey body (15sp, #8A8A8A), one white pill button, an optional quiet text button under it, and a small grey
"Step {n} of {total}" at the top. Steps that don't apply are skipped and not counted in the total (E11, P21).

## Screens

### 1. What Notch does (always)
- Eyes: Side-eye (animated)
- Title: **Hi. I'm Notch.**
- Body: I count the reels and shorts you swipe through in Instagram, YouTube and Chrome, and sit at the top of your screen while you watch. Nothing leaves your phone.
- Button: **Let's go**

### 2. Daily limit (always)
- Eyes: Unbothered
- Title: **How many reels a day?**
- Body: Pick a number you'd be fine with. I'll start giving you looks as you get close, and tell you when you're over.
- Control: the number with − and + buttons (default 50, 5 to 500, P10)
- Small: You can change it later. Lowering applies right away; raising waits until tomorrow.
- Button: **Set limit**

### 3. Restricted settings (Android 13+, only if Notch isn't already on; E11)
- Eyes: Really?
- Title: **Android needs a nudge first**
- Body: Notch didn't come from the Play Store, so Android hides one switch until you allow it.
- Visual guide, two drawn steps:
  1. Tap **Open App info**.
  2. Tap **⋮** in the top-right corner, then **Allow restricted settings**.
- Small: Don't see "Allow restricted settings"? Try step 4 once first. Android will block it. Then come back here.
- Buttons: **Open App info** · text button **Done, next**

### 4. Accessibility (only if Notch isn't already on; E11)
- Eyes: Side-eye
- Title: **Let me see the screen**
- Body: Notch uses Android's accessibility access to notice when a reel changes. It doesn't read your messages, collect personal data or send anything anywhere.
- Small: Tap Open settings, find Notch, and turn it on.
- Button: **Open settings**. The step moves on by itself once Notch is on.

### 5. Battery (unless Notch is already exempt; E11)
- Eyes: Eye-roll
- Title: **Don't let your phone put me to sleep**
- Body: Some phones switch off apps like Notch to save battery, and then nothing gets counted.
- Small: On Xiaomi, Realme, Oppo and similar phones, also turn on Autostart for Notch in Settings.
- Buttons: **Keep Notch running** · text button **Not now**

### 6. Notifications (Android 13+, only if not granted yet; P21, E25 asks once)
- Eyes: Unbothered
- Title: **One notification. Only if I'm confused.**
- Body: If an app update stops me from counting, I'll tell you once that day. That's the only notification I send.
- Buttons: **Allow** (system prompt) · text button **No thanks**. Denied = banner only, never asked again.

### 7. Test (always)
- Eyes: Unbothered
- Title: **Now open a reel**
- Body: Open Reels in Instagram, Shorts in YouTube, or a reel in Chrome. When you see me at the top of the screen, you're done.
- Waiting line (small): Waiting for your first reel…
- Done (when you come back after the pill appeared): Side-eye eyes, **There you are.** / That's me. I'll be counting. Button **See my stats**
- Help (small, shown while waiting): Don't see me? Check that Notch is on in Accessibility. Text button **Open settings**

## Mechanics (engineering)
- Launcher opens onboarding the first time, then the stats screen (ends E4). The debug screen opens by long-pressing "Notch" on the stats screen (E12).
- Step 7 completes when the service first shows the pill; it records that in the settings file, and onboarding finishes when the user is back in Notch.
- Done once = never shown again.
