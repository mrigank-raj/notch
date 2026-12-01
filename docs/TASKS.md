# Notch Build Tasks

One milestone at a time. Each one ends with on-phone testing and your sign-off before the next starts.

## M1: Logging service + debug screen

- [x] Gradle project: AGP 8.13.0, Kotlin 2.2.20, compileSdk 36, minSdk 26, no dependencies
- [x] App ID / package renamed to `com.mrigank.notch` (P7)
- [x] `DetectionConfig.kt` with the three package names and the event timeout
- [x] `NotchAccessibilityService`: listens to all apps and logs events from the three targets, plus window changes from any app
- [x] For each logged event: package, event type, source view ID, class name, and for scroll events: from/to index, item count, scroll delta
- [x] On window change and scroll in a target app (max once per second): snapshot all view IDs on screen
- [x] `DebugLog`: last 1000 lines in memory, mirrored to Logcat (tag `Notch`)
- [x] `DebugActivity`: service status, Accessibility settings button, Refresh, Copy, Clear, Verbose toggle
- [ ] You: install, enable, scroll Instagram Reels / YouTube Shorts / Chrome, and paste the logs back to me

**How to test on the phone:**
1. Open the project in Android Studio, sync it, plug in the phone (USB debugging on), and press Run.
2. Notch opens showing "Service: OFF". Tap **Accessibility settings** → Notch → turn it on. If the toggle is greyed out: App info → ⋮ → Allow restricted settings, then try again.
3. Go back to Notch. It should show "Service: RUNNING".
4. Open the Instagram feed for 5s → Reels → swipe 5 reels slowly → do 1 half-swipe → go back to the feed. Return to Notch → **Copy** → paste the log to me.
5. **Clear**, then repeat step 4 in YouTube (Home → Shorts → 5 swipes → back).
6. **Clear**, then in Chrome open `youtube.com/shorts` and swipe 5. Then `instagram.com/reels` and swipe 5. Copy and paste.
7. Optional: turn on Verbose and repeat one surface (shows content-changed events).

## M2: Counting for the Instagram and YouTube apps, saved daily

- [ ] Put the real viewer IDs and reel-identity signal (from M1 logs) into `DetectionConfig`
- [ ] `DetectionEngine`: viewer open/close plus the settle rule
- [ ] JUnit tests for the engine: swipe = +1, snap-back = 0, back-swipe = +1, burst of scroll events = +1
- [ ] `DayStore` (SQLite): count per day per surface
- [ ] `dataExtractionRules`: exclude all data from backup and device transfer (E26)
- [ ] Heartbeat: `active_day` table, today's date written on connect and on the first event of each day (P23, E27)
- [ ] Debug log: stop recording which other apps are opened; just "left to another app" (E24)
- [ ] Debug screen shows today's count per surface (temporary, until the pill exists)

**How to test on the phone:** open Reels and swipe exactly 20 times in Instagram, then the same in YouTube Shorts. The debug screen should show 21 (±1) each, since the first reel counts. Half-swipe 5 times: no change. Force-stop the app and reopen it: the counts persist.

## M3: Pill overlay

- [ ] `PillOverlay` with `TYPE_ACCESSIBILITY_OVERLAY`, top-centre, showing today's count
- [ ] Show/hide driven by the engine's viewer open/close
- [ ] Ignore list for IME and System UI (the shade keeps the pill, P19)

**How to test on the phone:** open Reels. The pill appears in about 1s. Swipe, and the number goes up. Pull down the notification shade: the pill stays. Go to the feed, home, another app, or turn the screen off: the pill is gone each time. Repeat in YouTube Shorts.

## M4: Daily limit, colours, nudge, raise friction

- [ ] Settings storage: standing limit (default 50, range 5–500), pending raise from tomorrow, today-only raise (E18)
- [ ] Standing limit screen: lowering applies instantly (clears today's raise); raising applies from tomorrow
- [ ] Today-only raise screen: 30s wait that restarts on leave (E20), then the phrase (E19)
- [ ] Pill colours green/yellow/red against today's limit
- [ ] Nudge: 4s expand, "Limit crossed. {count} reels today", one 300ms vibration; one per limit crossed (E23)
- [ ] JUnit tests: phrase matching, today's limit resolution, nudge-once-per-limit

**How to test on the phone:** set the standing limit to 5 (the minimum).
1. Open Reels and swipe: reels 1–3 green, 4–5 yellow (5 = limit), 6 red plus the nudge (4s, vibration), 7+ red with no nudge.
2. Today-only raise to 8: wait 30s (leave and come back, and the wait restarts), type "i want MORE reels today!!" and it's accepted. Pill back to yellow/green. Reel 9 gives a second nudge.
3. Lower the standing limit to 5 while at 9: red immediately, no nudge until the next reel.
4. Raise the standing limit to 60: today's limit doesn't change. Tomorrow it shows 60.
5. Typing 4 or 501: rejected.

## M5: Stats screen

- [ ] Session timer (screen off, idle, viewer close)
- [ ] Time per day per surface in `DayStore`
- [ ] Stats screen: today (count, time, per-app split), trend chart for count and time with a 7/30 toggle, per-app split for the range
- [ ] Projections: locked under 3 completed days, "Based on N days" for 3–6, 7-day average after that; the two fixed lines (P16, P17)
- [ ] JUnit tests: 2 hrs/day → 730 hrs, 46 waking days, 15.2 waking months; the unlock and N-days rules; zero days with a heartbeat count as 0; days without a heartbeat are excluded; exclusions below 3 days keep projections locked

**How to test on the phone:** watch reels for about 5 minutes with a stopwatch running. Stats time should be within about 10s. Leave a reel playing untouched for 3 minutes: the timer stops at about 2 minutes, and those 2 minutes are counted. On day 1 the projections say "Projections unlock after 3 days". Check the numbers against a hand calculation once they unlock.

## M6: Chrome support

- [ ] Verify the url bar ID and what text it shows
- [ ] URL patterns in config; count reel ID changes
- [ ] Hidden-address-bar fallback without double counting

**How to test on the phone:** in Chrome, open `youtube.com/shorts`, swipe 20. Expect 20 (±a few, approximate). Same for `instagram.com/reels`. The pill hides when you go to another site.

## M7: Broken-detection alert

- [ ] Thresholds in `DetectionConfig` (5 min, 20 settled swipes)
- [ ] Watch per DETECTION.md §7b
- [ ] Banner on the home (stats) screen
- [ ] At most one notification per day, only if permission was granted (P21)

**How to test on the phone:** temporarily put a wrong viewer ID in config, then scroll Reels for 5+ minutes. The banner appears on the home screen and one notification arrives. Trigger it again the same day: no second notification. Restore the correct ID: no banner during normal use.

## M8: Onboarding

- [ ] 7 screens: the 6 from `context.md` plus notifications as step 6 (P21)
- [ ] Deep links: App info, Accessibility settings, battery optimisation; notification permission prompt
- [ ] Final step completes when the pill appears
- [ ] Launcher goes to onboarding the first time, then stats. Debug screen opens by long-pressing the title (E12).
- [ ] Skip steps that don't apply (E11, P21)

**How to test on the phone:** uninstall, then install the APK by sideloading (not from Studio) to trigger restricted settings. Go through all 7 steps, denying notifications once to check the app still works. Reopen the app: onboarding is not shown again.

## Release checklist (before sharing any APK)

Run this for every APK that leaves your phone, whatever the milestone.

- [ ] Read the accessibility description (`app/src/main/res/values/strings.xml`, `a11y_description`) sentence by sentence and confirm each one is true **of this build** (P25). Check in particular:
  - "counts … in Instagram, YouTube and Chrome": are all three surfaces built? (Chrome arrives in M6)
  - "shows your count at the top of the screen": is the pill built? (M3)
  - "does not read your messages": does the code read text only where E24 allows?
  - "collect personal data": does the debug log record which apps are opened? (Removed in M2)
  - "send anything off your phone / everything stays on this device": no `INTERNET` permission in the merged manifest; `allowBackup="false"`; `dataExtractionRules` excludes everything (M2+)
- [ ] If any sentence is false, fix the build or change the description (wording changes go to the owner) before sharing.
