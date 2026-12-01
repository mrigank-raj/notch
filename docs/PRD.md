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
- [ ] Swiping to 10 new reels in the Instagram Reels viewer adds 10 (±1) to today's count.
- [ ] Swiping to 10 new shorts in the YouTube Shorts viewer adds 10 (±1).
- [ ] Swiping back up to an earlier reel adds 1.
- [ ] A half-swipe that snaps back to the same reel adds 0.
- [ ] Ads/sponsored reels count.
- [ ] Reels opened from DMs, Explore, a profile or the Reels tab count, as long as they open in the Reels/Shorts viewer.
- [ ] Reels autoplaying in the Instagram home feed, and the Shorts shelf on the YouTube home feed, do **not** count (they are not in the viewer).
- [ ] Whether the first reel you land on when opening the viewer counts *(OQ-1)*.
- [ ] Chrome: each change of reel ID in the URL adds 1. While the address bar is hidden, settled swipes are counted instead. Chrome is accepted as approximate.

## F2. The pill (dynamic island)

A small pill at the top of the screen near the camera notch. It shows today's live count.

**Acceptance criteria**
- [ ] The pill appears within about 1 second of the Reels/Shorts viewer opening, on all three surfaces.
- [ ] The pill hides on: going home, switching apps, or moving to another screen in the same app (feed, profile, DMs, search).
- [ ] The pill never appears outside the Reels/Shorts viewer.
- [ ] The number on the pill equals today's total *(OQ-7: total across surfaces, or per surface?)*.
- [ ] No "display over other apps" permission is requested. The pill is drawn by the accessibility service.

## F3. Daily limit and colours

**Acceptance criteria**
- [ ] The user sets a daily limit *(OQ-3: unit is reels; OQ-2: default value and range)*.
- [ ] Pill is green when count < 75% of the limit.
- [ ] Pill is yellow when count ≥ 75% of the limit and ≤ the limit *(OQ-4: is "at the limit" yellow or red?)*.
- [ ] Pill is red once count > the limit.
- [ ] Lowering the limit applies instantly, and the pill colour updates without leaving the viewer.
- [ ] Raising the limit requires a 30-second wait, then typing a phrase like "I want more reels today" *(OQ-5: exact phrase and matching rules)*. Until both are done, the limit does not change.

## F4. Limit-crossed nudge

**Acceptance criteria**
- [ ] When the count crosses the limit, the pill expands for a few seconds with a message like "Daily limit crossed" plus a short vibration *(OQ-6: exact duration and wording)*.
- [ ] This happens once. Further reels that day get no more nudges, and the pill stays red.
- [ ] Re-nudging after a limit change on the same day *(OQ-8)*.

## F5. Day boundary

**Acceptance criteria**
- [ ] At local midnight the count resets to 0 and a new day starts.
- [ ] Yesterday's totals are kept for stats.
- [ ] Behaviour when a session spans midnight *(OQ-9)*.

## F6. In-app stats

Shown only inside the app, never on the pill. All numbers are computed from stored data, with no made-up figures.

**Acceptance criteria**
- [ ] Shows today's reel count.
- [ ] Shows a daily trend of reel count over time *(OQ-10: how many days)*.
- [ ] Shows time spent in Reels/Shorts viewers today. The timer runs while a viewer is open and pauses when the screen turns off or after about 2 minutes with no swipe *(OQ-11: are those idle 2 minutes counted?)*.
- [ ] Projections use the 7-day average, not today alone *(OQ-12: what to show with fewer than 7 days of data)*:
  - Hours per year = 7-day average hours/day × 365
  - Waking days per year = hours per year ÷ 16. Check: 2 hrs/day → 730 hrs/yr → 45.6 waking days.
  - Long-range framing, e.g. "over 10 years that's more than a full waking year" *(OQ-13: exact wording and when it is shown)*.
- [ ] Per-surface split display *(OQ-14: shown or stored only?)*.

## F7. Local data

**Acceptance criteria**
- [ ] For each day, the app stores the count and the time spent, split by surface (Instagram, YouTube, Chrome), on the device only.
- [ ] No network permission is used, and there are no accounts and no cloud.
- [ ] Data survives app restart and phone reboot.
- [ ] How long data is kept *(OQ-15)*.

## F8. Onboarding (first launch only)

**Acceptance criteria**
- [ ] Screen 1: what the app does, in one screen.
- [ ] Screen 2: set the daily limit.
- [ ] Screen 3: allow restricted settings (Android 13+). A button opens App info, plus a 2-step visual guide (App info → ⋮ menu → Allow restricted settings).
- [ ] Screen 4: enable the accessibility service, with a button that deep-links to it.
- [ ] Screen 5: disable battery optimisation.
- [ ] Screen 6: "Open a reel now". Onboarding completes when the pill appears.
- [ ] Onboarding does not show again after it is completed.
- [ ] Whether steps 3 and 5 are skipped on phones that don't need them *(OQ-16)*.

## F9. Debug screen (hidden)

**Acceptance criteria**
- [ ] Logs, for each accessibility event: package, event type and view ID.
- [ ] Lets the builder find new view IDs by scrolling a reel and copying them into the config.
- [ ] Is hidden from normal use *(OQ-17: how it is opened)*.

## F10. Broken-detection alert

**Acceptance criteria**
- [ ] If the user is in Instagram/YouTube and scrolling a lot, but nothing is counted for a few minutes, a small "detection may be broken" flag shows *(OQ-18: thresholds and where the flag appears)*.
- [ ] It does not fire during normal counting.
