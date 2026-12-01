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
- [ ] Debug screen shows today's count per surface (temporary, until the pill exists)

**How to test on the phone:** open Reels and swipe exactly 20 times in Instagram, then the same in YouTube Shorts. The debug screen should show 21 (±1) each, since the first reel counts. Half-swipe 5 times: no change. Force-stop the app and reopen it: the counts persist.

## M3: Pill overlay

- [ ] `PillOverlay` with `TYPE_ACCESSIBILITY_OVERLAY`, top-centre, showing today's count
- [ ] Show/hide driven by the engine's viewer open/close
- [ ] Ignore list for IME and System UI

**How to test on the phone:** open Reels. The pill appears in about 1s. Swipe, and the number goes up. Go to the feed, home, another app, or turn the screen off: the pill is gone each time. Repeat in YouTube Shorts.

## M4: Daily limit, colours, nudge, raise friction

- [ ] Settings storage for the limit
- [ ] Limit screen: lowering applies instantly; raising takes a 30s wait plus the typed phrase
- [ ] Pill colours green/yellow/red
- [ ] One-time nudge: pill expands for a few seconds, plus vibration

**How to test on the phone:** set the limit to 4. Open Reels and swipe: reels 1-2 green, 3-4 yellow (4 = limit, still yellow), 5 red plus the nudge and vibration, 6+ red with no nudge. Try to raise the limit: the Save button stays disabled for 30s and rejects a wrong phrase. Lower it: it applies immediately.

## M5: Stats screen

- [ ] Session timer (screen off, idle, viewer close)
- [ ] Time per day per surface in `DayStore`
- [ ] Stats screen: today, trend chart, time, projections
- [ ] JUnit tests for the projection math (2 hrs/day → 730 hrs/yr → 45.6 waking days)

**How to test on the phone:** watch reels for about 5 minutes with a stopwatch running. Stats time should be within about 10s. Leave a reel playing untouched for 3 minutes: the timer stops at about 2 minutes. Check the projections against a hand calculation.

## M6: Chrome support

- [ ] Verify the url bar ID and what text it shows
- [ ] URL patterns in config; count reel ID changes
- [ ] Hidden-address-bar fallback without double counting

**How to test on the phone:** in Chrome, open `youtube.com/shorts`, swipe 20. Expect 20 (±a few, approximate). Same for `instagram.com/reels`. The pill hides when you go to another site.

## M7: Broken-detection alert

- [ ] Thresholds in `DetectionConfig` (5 min, 20 scroll events)
- [ ] Watch per DETECTION.md §7b
- [ ] Banner on the home (stats) screen
- [ ] At most one notification per day (permission timing: OQ-23)

**How to test on the phone:** temporarily put a wrong viewer ID in config, then scroll Reels for 5+ minutes. The banner appears on the home screen and one notification arrives. Trigger it again the same day: no second notification. Restore the correct ID: no banner during normal use.

## M8: Onboarding

- [ ] 6 screens per `context.md`
- [ ] Deep links: App info, Accessibility settings, battery optimisation
- [ ] Final step completes when the pill appears
- [ ] Launcher goes to onboarding the first time, then stats. Debug screen opens by long-pressing the title (E12).
- [ ] Skip steps that don't apply (E11)

**How to test on the phone:** uninstall, then install the APK by sideloading (not from Studio) to trigger restricted settings. Go through all 6 steps. Reopen the app: onboarding is not shown again.
