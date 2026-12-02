# Notch PRD (v1)

Source: `problemstatement.txt` and `context.md`. If this file disagrees with `context.md`, `context.md` wins.

**Goal.** Show a live count of reels/shorts watched while scrolling, plus their real time cost, so autopilot scrolling gets interrupted.

**v1 success** (from the problem statement):
- The count matches reality within a small margin on the builder's phone, on all three surfaces.
- The pill appears within about 1 second of opening Reels/Shorts and never shows outside them.
- The daily reel count goes down over the first few weeks of use.

**Out of scope for v1:** Play Store release, blocking apps or reels, accounts, cloud sync, social features, browsers other than Chrome, the Instagram PWA, desktop mode, remote config fetch.

Items marked *(OQ-n)* depend on an open question in `OPEN_QUESTIONS.md`.

---

## F1. Live reel counting

Count every swipe that lands on a different reel in:
1. Instagram app (`com.instagram.android`), Reels viewer
2. YouTube app (`com.google.android.youtube`), Shorts viewer
3. Chrome (`com.android.chrome`) on `instagram.com/reels/...` and `youtube.com/shorts/...`

**Acceptance criteria**
- [ ] Opening the Instagram Reels viewer and swiping to 10 new reels adds 11 (±1) to today's count. The first reel counts (P1).
- [ ] Same in the YouTube Shorts viewer: open + 10 swipes = 11 (±1).
- [ ] Leaving the viewer and re-entering counts the reel on screen again (E14).
- [ ] Swiping back up to an earlier reel adds 1.
- [ ] A half-swipe that snaps back to the same reel adds 0.
- [ ] Ads/sponsored reels count.
- [ ] Reels opened from DMs, Explore, a profile or the Reels tab count, as long as they open in the Reels/Shorts viewer.
- [ ] Instagram reels that play **full-screen with vertical swiping** count wherever Instagram puts them: the Reels tab or the home feed (P40).
- [ ] Reels autoplaying **inline** in the normal Instagram feed, and the Shorts shelf on the YouTube home feed, do **not** count.
- [ ] YouTube's picture-in-picture mini-player counts as having left Shorts (P41).
- [ ] Chrome: landing on a reel URL adds 1, and each change of reel ID in the URL adds 1. URL scope per E13. While the address bar is hidden, settled swipes are counted instead. Chrome is accepted as approximate.

## F2. The pill (dynamic island)

A small pill near the top of the content area (P51). It shows today's live count.

**Acceptance criteria**
- [ ] The pill appears within about 1 second of the Reels/Shorts viewer opening, on all three surfaces.
- [ ] The pill hides on: going home, switching apps, or moving to another screen in the same app (feed, profile, DMs, search).
- [ ] The pill never appears outside the Reels/Shorts viewer.
- [ ] Pulling down the notification shade while in Reels doesn't hide the pill (P19). Split screen is out of scope; whatever the normal rules produce is accepted.
- [ ] The number on the pill equals today's total across all surfaces (P3).
- [ ] No "display over other apps" permission is requested. The pill is drawn by the accessibility service.
- [ ] The pill sits top-centre in the status bar, Dynamic Island style (P57).
- Known limitations (P59): a notifications swipe starting on the pill or its ~10dp margin won't open them; the pill can cover notification icons.

## F3. Daily limit and colours

**Acceptance criteria**
The limit is a number of reels. There are two controls: the **standing limit** (every day) and a **today-only raise** (P11, P12).

**Acceptance criteria**
- [ ] Default standing limit is 50. Allowed range is 5–500; values outside it can't be saved (P10).
- [ ] Pill is green when count < 75% of today's limit.
- [ ] Pill is yellow when count ≥ 75% of the limit and ≤ the limit. Count == limit is yellow (P2).
- [ ] Pill is red once count > the limit, i.e. from limit + 1.
- [ ] **Lowering the standing limit** applies instantly, including today, and the pill colour updates without leaving the viewer (P12, E18).
- [ ] **Raising the standing limit** needs no phrase and applies from tomorrow. Today's limit doesn't change (P12).
- [ ] **Raising today's limit** (today only) needs a 30-second wait, then typing "I want more reels today" (P11):
  - Matching ignores case, punctuation and extra spaces, so "i want more reels today!" is accepted (E19).
  - Leaving the screen during the wait restarts it from 30 (E20).
  - Tomorrow the limit goes back to the standing limit.

## F4. Limit-crossed nudge

**Acceptance criteria**
- [ ] When the count reaches limit + 1 (P2), the pill expands for 4 seconds showing "Limit crossed. {count} reels today", with one 300ms vibration (P13).
- [ ] One nudge per limit crossed. Further reels over the same limit get no more nudges, and the pill stays red (P14).
- [ ] After raising today's limit and crossing the new one, a second nudge fires (P14).
- [ ] Lowering the limit below today's count turns the pill red immediately. The nudge fires on the next counted reel, never while inside Notch (P14).

## F5. Day boundary

**Acceptance criteria**
- [ ] At local midnight the count resets to 0 and a new day starts.
- [ ] Yesterday's totals are kept for stats.
- [ ] A session spanning midnight: the pill switches to the new day's count on its next update; the nudge resets; time is split across the two days (E9).

## F6. In-app stats

Shown only inside the app, never on the pill. All numbers are computed from stored data, with no made-up figures.

**Acceptance criteria**
- [ ] Shows today's reel count and time.
- [ ] Whenever the service isn't running, a banner says so, with a "Fix" button that opens Accessibility settings (P39).
- [ ] Shows a daily trend of both count and time. A toggle switches between 7 and 30 days; the default is 7 (P15).
- [ ] Shows the split by app (Instagram, YouTube, Chrome) for today and for the selected trend range (P18).
- [ ] Time: the timer runs while a viewer is open and pauses when the screen turns off or after about 2 minutes with no swipe. Time up to the pause counts (P4).
- [ ] Projections (P16, P17, E21, E22):
  - A day of data = an ended day on which the service was running (P23). Days without a heartbeat are left out; zero-reel days with the service running count as 0.
  - Fewer than 3 days of data: show only "Projections unlock after 3 days".
  - 3–6 days: average the available days and show "Based on N days".
  - 7+ days: average the last 7 days.
  - "At this pace: {X} hours a year, about {Y} waking days."
  - "Over 10 years, that's {Z} waking months of your life."
  - X = average hours/day × 365. Y = X ÷ 16. Z = X × 10 ÷ 16 ÷ 30.
  - Check: 2 hrs/day → X = 730, Y = 46, Z = 15.2.
  - Always shown once unlocked, even when the numbers are small.

## F7. Local data

**Acceptance criteria**
- [ ] For each day, the app stores the count and the time spent, split by surface (Instagram, YouTube, Chrome), on the device only.
- [ ] No network permission is used, and there are no accounts and no cloud.
- [ ] App data is excluded from Android cloud backup and device-to-device transfer (E26).
- [ ] Data survives app restart and phone reboot.
- [ ] Data is kept forever; uninstalling clears it (E10).

## F8. Onboarding (first launch only)

**Acceptance criteria**
- [ ] Screen 1: what the app does, in one screen.
- [ ] Screen 2: set the daily limit.
- [ ] Screen 3: allow restricted settings (Android 13+). A button opens App info, plus a 2-step visual guide (App info → ⋮ menu → Allow restricted settings).
- [ ] Screen 4: enable the accessibility service, with a button that deep-links to it.
- [ ] Screen 5: disable battery optimisation.
- [ ] Screen 6: allow notifications (P21). Skipped below Android 13 or if already granted. If the user denies, the broken-detection alert shows only as the banner.
- [ ] Screen 7: "Open a reel now". Onboarding completes when the pill appears.
- [ ] Onboarding does not show again after it is completed.
- [ ] Steps 3–6 are skipped when they don't apply (E11, P21).

## F9. Debug screen (hidden)

**Acceptance criteria**
- [ ] Logs, for each accessibility event: package, event type and view ID. It never logs on-screen text (E24).
- [ ] Lets the builder find new view IDs by scrolling a reel and copying them into the config.
- [ ] Is hidden from normal use: opened by long-pressing the title on the home screen (E12).

## F10. Broken-detection alert

**Acceptance criteria**
- [ ] If the user is in the Instagram or YouTube app for 5+ minutes with 20+ settled swipes and 0 counts, a "detection may be broken" banner shows on the app home screen (P5, P9, E15, E17).
- [ ] A notification is also sent, at most once per day, if notification permission was granted (P21).
- [ ] It does not fire during normal counting.
