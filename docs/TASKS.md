# Notch Build Tasks

One milestone at a time. Each one ends with on-phone testing and your sign-off before the next starts.

**Order changed on 2026-12-02 (P30, E30):** Chrome moved from M6 to M3, right after app counting. Old numbers → new: pill M3→M4, limit M4→M5, stats M5→M6, Chrome M6→M3. Decision entries dated before this change use the old numbers.
**Then (P36):** Chrome counting moved into M2. M3 now holds only the Chrome hidden-bar fallback (blocked on OQ-26).

## Testing rules

- **Privacy (P29):** if a personal screen (call, messages, notifications) appears during a test, discard those frames and logs. Don't analyse them.
- Never run `uiautomator dump` while counting is being tested: it disconnects Notch's accessibility service for 2–10s.
- Drive the phone only when you've confirmed you're not using it.
- Before every tap, verify the intended app is in front; otherwise stop (E58, standing rule P49).
- In every app, tap controls only after finding them by label in a screen dump; never tap fixed coordinates; stop if an unexpected sheet or dialog (e.g. YouTube's "Ignore for the day") is showing (E69, P66). Screenshots: top strip only unless the full screen is needed and checked to be non-personal.
- Lock rotation to portrait during scripted runs and restore the owner's setting on exit, even on failure.

## M1: Logging service + debug screen

- [x] Gradle project: AGP 8.13.0, Kotlin 2.2.20, compileSdk 36, minSdk 26, no dependencies
- [x] App ID / package renamed to `com.mrigank.notch` (P7)
- [x] `DetectionConfig.kt` with the three package names and the event timeout
- [x] `NotchAccessibilityService`: listens to all apps and logs events from the three targets, plus window changes from any app
- [x] For each logged event: package, event type, source view ID, class name, and for scroll events: from/to index, item count, scroll delta
- [x] On window change and scroll in a target app (max once per second): snapshot all view IDs on screen
- [x] `DebugLog`: last 1000 lines in memory, mirrored to Logcat (tag `Notch`)
- [x] `DebugActivity`: service status, Accessibility settings button, Refresh, Copy, Clear, Verbose toggle
- [x] adb test run #1 (2026-12-02): YouTube app viewer IDs and Chrome + Instagram verified; findings in `DetectionConfig`
- [x] Approved `DetectionConfig` changes applied, with device and app version on each (P28)
- [x] Discovery tweak (P26, E28): event batching 0ms; settled snapshot logs viewer-only text; Chrome url bar changes always logged
- [x] Rerun: Instagram app (verified: visible pager + index, E34)
- [x] Rerun: Chrome + YouTube (verified: one url bar change per swipe)
- [x] YouTube reel identity found: `@handle` + title (P33); sponsored shorts fall back (E33)
- [x] Viewer-text logging replaced by identity-change logging with no text (P34, E32)
- [x] Human half-swipe test on Shorts (2026-12-02): identity matched the owner's report exactly. Snap-backs = 0, one half-swipe that went too far = 1, 3 full swipes = 3 (one was an ad: fallback). Half-swipe 1 lost to log buffer overflow (E35)

**M1 status:** done, approved 2026-12-02.

**How to test on the phone:** run by me over adb (see the testing rules), then the 2-minute human half-swipe test.

## M2: Counting for the YouTube app, Instagram app and Chrome, saved daily

- [x] `DetectionEngine` (pure Kotlin): viewer open/close plus the settle rule
- [x] YouTube: identity = hash of `@handle` + title (P33, E33); fallback when missing (sponsored shorts)
- [x] Late-load protection: 1s grace with re-checks before the fallback (E36)
- [x] Instagram app: viewer = visible `clips_viewer_view_pager`; identity = pager index (E34)
- [x] Chrome + Instagram and Chrome + YouTube: count reel ID changes from the url bar; ignore repeats and non-reel URLs in between (P36, E38)
- [x] Identity privacy (P34): handles/titles/IDs in memory only; at most the last identity hash; nothing in DB, files or logs
- [x] "Left the viewer" uses the active-window ownership check, never the event's package alone (P27, E31, E40)
- [x] Final event batching value: 100ms (E37)
- [ ] Test logs: capture logcat to a file continuously during on-device tests (`adb logcat -s Notch > file` in the background) so the buffer can't drop lines
- [x] Stricter ad fallback: adopted as the page-jump rule (P42)
- [x] JUnit tests (16, all passing): first reel, swipe, snap-back, back-swipe, repeated settles, re-entry, late-load counted once, ad fallback, back-swipe from an ad, swiping past an ad fast, app switch, Chrome repeats / non-reel URLs / leaving Chrome, URL parsing, YouTube identity
- [x] `DayStore` (SQLite): count per day per surface (E42)
- [x] `dataExtractionRules`: exclude all data from backup and device transfer (E26)
- [x] Heartbeat: `active_day` table, today's date written on connect and on the first event of each day (P23, E27)
- [x] Debug log: no longer records which other apps are opened; just "viewer closed: other app in front" (E24)
- [x] Debug screen shows today's count per surface (temporary, until the pill exists)
- [x] On-phone test over adb (2026-12-02, log captured to file throughout): see results below
- [x] Owner's manual YouTube test: 11 swipes + 3 half-swipes → 13 counted. Half-swipes 0 ✅; one slow-loading short counted 3× (+2) → fixed by P42/E48
- [x] Page-jump rule (0.25 of screen height) + late-identity adoption; 3 new unit tests (20 total) (P42, E48, E49)
- [x] adb re-run #1 at 0.25: real swipes measured 569-593 px → not counted (swipes 6, 9). Threshold → 0.15 (P44)
- [x] Missing identity always re-checks for 1s; normal shorts no longer depend on the jump signal (E50); 23 unit tests
- [x] adb re-run #2 (0.15 + E50), 2026-12-02 20:24: 10 swipes + 5 flicks → all 15 counted exactly once (+2 viewer opens = 17/17). Jumps 573-1595 px (swipes), 696-995 px (flicks). 4 of 15 shorts had no identity within 1s and were each counted once via the jump fallback. No uncounted gestures, so no screenshots kept
- [x] ~~Owner's 50-reel hand-checked session~~ replaced by passive dogfooding once the pill exists (P45)

**M2 status:** done, signed off 2026-12-02 (P45).

**M2 sign-off criteria (P43, updated by P45):** signed off on adb results; ongoing check is dogfooding against P43's accuracy goals.
- [x] Multi-layout config: viewer IDs are a list per app (P40, E47)
- [ ] Instagram app on-phone count check: in whichever layout the account shows when testing (OQ-28 → P40)
- [ ] **Investigation, non-blocking (P40):** find the signal for the no-Reels-tab layout (full-screen vertical-swipe reels in the home feed), distinct from inline autoplay in the normal feed. Add it as a new `IG_REELS_VIEWER_IDS` entry once verified

**How to test on the phone** (start from 0 or note the starting counts on the debug screen):
1. YouTube: open Shorts, swipe exactly 20 times → YouTube +21 (±1, the first short counts). 3 half-swipes that snap back → no change.
2. Instagram app: open Reels, swipe 20 → Instagram +21 (±1). Go back to the feed and scroll it → no change.
3. Chrome: `instagram.com/reels`, swipe 10 → Chrome +11. Then `youtube.com/shorts`, swipe 10 → Chrome +11 (±1).
4. Leave and re-enter Reels → +1 (the reel on screen counts again, E14).
5. Pull down the notification shade in Reels and close it → no change.
6. Force-stop Notch from App info, reopen it → the counts are still there.

**M2 adb test results (2026-12-02, NP1):**
| Step | Expected | Got | Notes |
|---|---|---|---|
| 1 YouTube: open + 20 swipes | +21 | +22 ✅ | Exact: YouTube resumed in Shorts (+1), Home closed it, Shorts reopened (+1), 20 swipes = 20 |
| 2 Instagram app | +21 | not run ⛔ | Instagram layout changed: no Reels tab; reels inline in the feed (OQ-28). A notification prompt was left for the owner |
| 3a Chrome + Instagram: open + 10 | +11 | +10 ✅ | Swipe 5 didn't reach a new reel (a Chrome window event, no URL change). Notch counted exactly the 10 distinct reel URLs |
| 3b Chrome + YouTube: open + 10 | +11 | +11 ✅ | |
| 4 Leave and re-enter Shorts | +1 each | +1, +1 ✅ | "viewer closed" logged on leaving |
| 5 Notification shade down/up | +0 | +0 ✅ | Viewer stayed open |
| 6 Force-stop, reopen | counts kept | kept ✅ | **Service didn't rebind** until re-enabled (OQ-27) |

## M3: Chrome hidden-address-bar fallback (ON HOLD, P37)

Chrome counting itself moved into M2 (P36).

- [ ] Build only if the address bar is ever observed hiding during reels/shorts (P37). No swipe signal exists in Chrome today.

## M4: Pill overlay

- [x] `PillOverlay` with `TYPE_ACCESSIBILITY_OVERLAY`, top-centre like a dynamic island (P31), showing today's count (E53)
- [x] Show/hide driven by the engine's viewer open/close, on all three surfaces (Chrome: on a reel URL)
- [x] Ignore list for IME and System UI (the shade keeps the pill, P19); never hide because of overlay apps (P27)
- [x] Hidden on screen off until unlock; 400ms hide debounce against flicker
- [x] adb test of steps 1-4 and 6 with top-strip screenshots: all pass after E55 (Home button previously left the pill on the home screen)
- [x] Step 5 (lock/unlock) with the owner: passes after E56 (pill came back after unlock only once the state is read directly)
- [x] Pill restyle (P47, E57): green state colour, dark text, pop on count, bigger. Screenshot on Shorts taken
- [x] OQ-29 → accepted as a known limitation (P48)
- [x] Owner: step 8 ✅ (pill blocks nothing; shade works with the pill showing), pop ✅

**M4 status:** done, signed off 2026-12-02 (P50). Dogfooding continues (P45).

**How to test on the phone:** open Reels. The pill appears in about 1s. Swipe, and the number goes up. Pull down the notification shade: the pill stays. Go to the feed, home, another app, or turn the screen off: the pill is gone each time. Repeat in YouTube Shorts and Chrome + Instagram.

## M5: Daily limit, colours, nudge, raise friction

- [x] Settings storage: standing limit (default 50, range 5–500), pending raise from tomorrow, today-only raise (E18) → `LimitStore`
- [x] Standing limit screen: lowering applies instantly (clears today's raise); raising applies from tomorrow
- [x] Today-only raise screen: 30s wait that restarts on leave (E20), then the phrase (E19)
- [x] Pill colours green/yellow/red against today's limit (E59)
- [x] Nudge: 4s expand, "Limit crossed. {count} reels today", one 300ms vibration; one per limit crossed (E23, E60)
- [x] JUnit tests: phrase matching, today's limit resolution, colours, nudge-once-per-limit (10 tests; 34 total)
- [x] Pill moved to the content area, ~17% down (P51); verified on Shorts (red at 384/385 vs limit 50; nudge for 50 saved)
- [ ] Position screenshots on Chrome and Instagram Reels (phone was in use)
- [ ] Nudge redesign: on hold, owner decision pending
- [ ] Owner's on-phone test (below)

**How to test on the phone:** set the standing limit to 5 (the minimum).
1. Open Reels and swipe: reels 1–3 green, 4–5 yellow (5 = limit), 6 red plus the nudge (4s, vibration), 7+ red with no nudge.
2. Today-only raise to 8: wait 30s (leave and come back, and the wait restarts), type "i want MORE reels today!!" and it's accepted. Pill back to yellow/green. Reel 9 gives a second nudge.
3. Lower the standing limit to 5 while at 9: red immediately, no nudge until the next reel.
4. Raise the standing limit to 60: today's limit doesn't change. Tomorrow it shows 60.
5. Typing 4 or 501: rejected.

## M5b: Pill v2, "sassy eyes" (P52-P56; spec in docs/design/PILL_DESIGN_SPEC.md)

Built in five reviewed steps. After each: install, screenshot or screen recording of the pill, commit, push, stop for review.

- [x] **a) Collapsed pill with eyes, all 5 mood poses static.** Installed over Wi-Fi; mood preview + live pill on Shorts screenshotted (test-logs/m5b/). Awaiting owner review. Black 40dp pill, eyes 66×36dp from the 80×44 viewBox, count 18sp weight 900 tabular. Mood from pct with thresholds in config. Position: status bar, 3dp from the top (P57)
- [x] **b) Mood animations.** Installed over Wi-Fi; static poses (P61), animated preview frames and live pill frames in test-logs/m5b/. Awaiting owner review. Port of every keyframe track in spec §4 / Cartoon.dc.html; island motion; Angry red glow; count pop kept. Frame loop only while visible, 30 fps cap (E62)
- [x] ~~Pill offset slider (P63)~~ replaced by P64: pill ~10dp below where the reel content starts (below the status bar in the apps, below Chrome's address bar); per-surface gaps in config; slider removed
- [x] **c) Tap to peek.** Verified over Wi-Fi: tapping the Angry pill opened the card ("249. Put. It. Down." / "199 over" / red bar, red ring) and it collapsed after 1.5s (test-logs/m5b/c_peek.png). Awaiting owner review. Pill takes taps (P56); 380ms spring open, card per spec §5 with mood line, details, progress bar; 1.5s; tap again restarts. Minutes omitted until M6 (P58); margin accepted (P59)
- [x] **d) Limit-crossed card.** On the phone: limit lowered to 49 in Notch, the next counted reel fired the nudge (log: "NUDGE: limit 49 crossed at 278"); card captured in the debug preview (border, Eye-roll eyes, "You said", "Wow.", full bar). The live card itself closed before the screenshot. Awaiting owner review. Replaces the expanded nudge (P55): opens by itself for 4s, Eye-roll eyes, 2dp white border, full bar, one 300ms vibration; one-nudge rules unchanged. Needs OQ-31
- [x] **e) Reduced-motion fallback.** Verified on the phone (0 changed pixels with animations removed; animates when restored). Awaiting owner review. System "Remove animations" → static mood poses, no loops (spec §8); content description "Notch: {count} reels today. Tap to see details."

**M5b status:** done, signed off 2026-12-03 (P67).

**M5 on-phone limit tests** (E75, E76): all passed over Wi-Fi: range, lowering, raising from tomorrow, the 30s wait and its restart, wrong and right phrase, "not a raise", lowering cancels today's raise. Limit restored to 50 today and tomorrow.

## M6: Stats screen

**M6 status:** done, signed off 2026-12-03 (P72), including the M6b redesign.

- [x] Stats, trends and projections read only rows dated on or after `DayStore.DATA_STARTS` (2026-12-04), heartbeat days included (P65)
- [x] Session timer (screen off, idle, viewer close) → `SessionTimer` (E74)
- [x] Time per day per surface in `DayStore`
- [x] Stats screen: today (count, time, per-app split), trend chart for count and time with a 7/30 toggle, per-app split for the range (E73)
- [x] Restore the minutes in the pill's peek and limit-crossed lines ("about {min} min") now that time is tracked (P58)
- [x] Service-off banner on the home/stats screen with a "Fix" button that opens Accessibility settings (P39). No background notification check (E46)
- [x] Projections: locked under 3 completed days, "Based on N days" for 3–6, 7-day average after that; the two fixed lines (P16, P17, E72)
- [x] JUnit tests: 2 hrs/day → 730 hrs, 46 waking days, 15.2 waking months; the unlock and N-days rules; zero days with a heartbeat count as 0; days without a heartbeat are excluded; exclusions below 3 days keep projections locked; DATA_STARTS; timer idle, resume, midnight split (18 new; 62 total)
- [x] Installed and screenshotted on the phone (test-logs/m6/); fixes from the screenshots in E77
- [ ] Owner review and on-phone test (below)

**How to test on the phone:** watch reels for about 5 minutes with a stopwatch running. Stats time should be within about 10s. Leave a reel playing untouched for 3 minutes: the timer stops at about 2 minutes, and those 2 minutes are counted. On day 1 the projections say "Projections unlock after 3 days". Check the numbers against a hand calculation once they unlock.

## M6b: Stats redesign (P69, P70; spec in docs/design/STATS_DESIGN_SPEC.md)

Four reviewed steps; after each: install over Wi-Fi, sample-preview screenshots of every state, commit, push, stop for review.

- [x] Storage: quarter-hour counts + per-day limit, DB v2 (E78). Verified recording on NP1 (first quarter row 2026-12-03 16:45)
- [x] **a) Layout and sections with the new copy** (E79): Today, cost, This week, When and where, footer
- [x] **b) Quarter-hour counts in the UI** (E80): danger hour (busiest 2 hours with their share, P70) + 24-hour strip; mood line rules with rotating lines vs this time yesterday
- [x] **c) Streak** (per-day limits) **+ week-over-week headline** (E81); comparison only from 5 reels (P71)
- [x] **d) Notch-off and before-data-starts states** (E82)

## M7: Broken-detection alert

**M7 status:** done, signed off 2026-12-03 (P75).

- [x] Thresholds in `DetectionConfig` (5 min, 20 settled swipes)
- [x] Watch per DETECTION.md §7b (`BrokenWatch`, 7 unit tests; E83)
- [x] Banner on the home (stats) screen: asleep-style banner, confused eyes, "Send me the details" opens the debug log (P73)
- [x] At most one notification per day, only if permission was granted (P21). Permission granted on NP1 over adb (P74)
- [x] Real trigger test on a temporary build with a wrong viewer ID (P74): passed after fixing background Instagram events resetting the watch (E84)
- [ ] Dogfooding task (OQ-41, P74): measure scroll distance per settled swipe for reel swipes vs feed scrolling in the Instagram and YouTube apps; if reel swipes reliably move about a full screen and feed scrolls don't, propose counting only those for the watch

**How to test on the phone:** temporarily put a wrong viewer ID in config, then scroll Reels for 5+ minutes. The banner appears on the home screen and one notification arrives. Trigger it again the same day: no second notification. Restore the correct ID: no banner during normal use.

## M8: Onboarding

- [x] Screens per P76 (accessibility first; "Android blocked it?" only when still off; battery; notifications; test) (E85)
- [x] Deep links: App info, Accessibility settings, one-tap battery dialog (OQ-42 b); notification permission prompt
- [x] Final step completes when the pill appears
- [x] Launcher goes to onboarding the first time, then stats. Debug screen opens by long-pressing the title (E12); debug "Show onboarding"
- [x] Skip steps that don't apply (E11, P21); unit tests for the plan, the blocked detour and the limit picker
- [x] Fresh install test on the owner's phone (P76, OQ-44; E86, E87): all 6 steps passed, v2 tables back, DATA_STARTS still 2026-12-04. Install from Files was blocked by Play Protect (OQ-45), so the laptop installed it and the "Android blocked it?" screen wasn't exercised
- [x] "Android blocked me." screen on a real restricted install (E94)
- [ ] Owner review and sign-off

**How to test on the phone:** uninstall, then install the APK by sideloading (not from Studio) to trigger restricted settings. Go through all 7 steps, denying notifications once to check the app still works. Reopen the app: onboarding is not shown again.

## M8b: Onboarding, limit screen and day-one stats redesign

- [x] Dial ruler with fling, snap and haptics; adaptive app icon (P80, E92)
 (P77, P78; spec docs/design/ONBOARDING_LIMIT_DAYONE_SPEC.md)

- [x] **a) Shared style pieces + daily limit screen + raise-today flow** (E89); default limit 100; Bricolage Grotesque bundled with its licence
- [x] **b) Onboarding** (3 screens + blocked + done), debug "Show onboarding" + "Onboarding preview" (E90); replaces the P76 flow
- [x] **c) Day-one stats** (projection from day one, full-day average, guess reveal, streak/week/chart/when-and-where day-one wording) **+ asked-later cards** (battery, notifications, guess) (E91)

## Sharing with friends (P83)

- [x] Release build signed with the owner's key, not debuggable (E97); install guide for friends
- [ ] **Back up `~/notch-release/` (the key and its password file) somewhere safe.** Every future update to friends must be signed with it; if it's lost, they'd have to uninstall and lose their data
- [ ] First friend install doubles as the release build's smoke test (onboarding, a counted reel, the pill)

## Future (not v1): Play Store closed testing (P80, OQ-45)

A separate phase after v1, when Notch goes beyond the owner's phone.
- [ ] Play Console app, closed-testing track, testers list
- [ ] Play's accessibility-service declaration and review (why Notch needs it, the prominent disclosure)
- [ ] Battery step: switch from the one-tap dialog to the battery settings list (OQ-42 option a)
- [ ] Re-check onboarding's restricted-settings screen for Play installs (Play installs aren't restricted)

## Release checklist (before sharing any APK)

Run this for every APK that leaves your phone, whatever the milestone.

- [x] Read the accessibility description (`app/src/main/res/values/strings.xml`, `a11y_description`) sentence by sentence and confirm each one is true **of this build** (P25). Check in particular:
  - "counts … in Instagram, YouTube and Chrome": are all three surfaces built? (Chrome arrives in M3)
  - "shows your count at the top of the screen": is the pill built? (M4)
  - "does not read your messages": does the code read text only where E24 allows?
  - "collect personal data": does the debug log record which apps are opened (removed in M2)? Are channel handles, titles and reel IDs kept **only in memory** (at most the last identity or its hash), and never in the database, files, logcat or the debug log? Only counts and times stored (P34).
  - "send anything off your phone / everything stays on this device": no `INTERNET` permission in the merged manifest (expected permissions: `VIBRATE`, `POST_NOTIFICATIONS` (E83), `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` (E85)); `allowBackup="false"`; `dataExtractionRules` excludes everything (M2+)
- [x] Event batching is set to its final value (E28/E32), and debug identity logging contains no text.
- [x] ~~Remove the temporary "Pill offset" slider~~ Removed (P64).
- [ ] If Notch is ever published on Google Play: replace the one-tap battery dialog (`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`) with opening the battery optimisation list (OQ-42 option a), since Play restricts that permission (P76).
- [x] Bundled font licence: `assets/licenses/BricolageGrotesque-OFL.txt` is in the APK, unchanged (SIL OFL 1.1 requires it with the font) (P78).
- [x] **Last step before sharing any APK:** one full fresh-install onboarding run on the owner's phone: uninstall, install the APK, go through the real flow end to end (guess saved, 2/3 moves on by itself, 3/3 detects the pill, done screen) (P79).
- [x] If any sentence is false, fix the build or change the description (wording changes go to the owner) before sharing.
