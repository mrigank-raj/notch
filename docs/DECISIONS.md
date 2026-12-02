# Notch Decision Log

Newest decisions go at the bottom, with a date. Locked decisions come from `context.md`.

## Locked (from context.md)

| # | Decision | Reason |
|---|---|---|
| L1 | The app is named Notch | The pill sits at the camera notch and notches up a count. |
| L2 | Native Android, Kotlin | Accessibility services and overlays need native APIs. |
| L3 | Sideloaded APK, no Play Store for v1 | Accessibility-based usage tracking faces Play policy review, and the first user is the builder. |
| L4 | Surfaces: Instagram app Reels, YouTube app Shorts, Chrome on instagram.com/reels and youtube.com/shorts | These are where the builder scrolls. |
| L5 | Chrome is built last | It is the weakest and most approximate surface. |
| L6 | One AccessibilityService does all detection, listening to all apps and filtering in code | It needs to see the user leave the viewer, not only events inside the target apps. |
| L7 | Apps: detect the viewer via view IDs in the node tree | This is the only on-device signal available without app cooperation. |
| L8 | Chrome: read the url bar and match URL patterns; the reel ID comes from the URL | The URL uniquely identifies each reel. |
| L9 | Pill drawn as `TYPE_ACCESSIBILITY_OVERLAY` by the service | No extra "display over other apps" permission is needed. |
| L10 | Count every swipe that lands on a different reel, including back-swipes | Simpler and more robust, and an overcount favours the user. |
| L11 | Count settled reel changes (~300ms), not scroll events | One swipe fires many events, and snap-backs must not count. |
| L12 | Chrome: URL reel ID change = +1, with a settled-swipe fallback when the bar is hidden; approximate | Chrome hides the bar while scrolling. |
| L13 | Reels count from any entry point if they open in the viewer, and ads count | This matches what the user actually watched in the viewer. |
| L14 | Pill shows on viewer open and hides on leaving (home, other app, other screen) | It is an in-the-moment check, never noise elsewhere. |
| L15 | Pill shows today's live count | A visible number interrupts autopilot. |
| L16 | Green <75%, yellow ≥75%, red past the limit | Gives an early warning before the limit. |
| L17 | One-time nudge on crossing the limit: expand + message + short vibration, then stay red | Noticeable but not nagging. |
| L18 | The user sets the daily limit | Personal goal. |
| L19 | Lowering the limit is instant; raising needs a 30s wait plus a typed phrase | Friction only in the direction that weakens the goal. |
| L20 | Day resets at midnight | Simple and predictable. |
| L21 | Stats only in the app, never on the pill | The pill stays minimal. |
| L22 | Timer runs while the viewer is open; pauses on screen off or after ~2 min with no swipe | Don't count a phone left on the table. |
| L23 | Projections use the 7-day average; waking day = 16 hours | One day is too noisy, and waking time makes the cost concrete. |
| L24 | All numbers are honestly computed | Trust is the product. |
| L25 | Store daily count and time per surface, locally only | No accounts, no cloud. |
| L26 | Six-step onboarding (what, limit, restricted settings, accessibility, battery, test reel) | Sideloaded accessibility apps need hand-holding on Android 13+ and OEM ROMs. |
| L27 | All detection rules in one config file | App updates will break IDs, so fixes must be one-file edits. |
| L28 | Hidden debug screen logging package and view ID per event | How new IDs get found after app updates. |
| L29 | Broken-detection alert when scrolling a lot with no counts for a few minutes | Silent failure would make the numbers lie. |
| L30 | Remote config fetch is later, not v1 | Out of scope for v1. |
| L31 | Build order M1–M8 as listed in context.md, each tested on the phone | Verify detection before building on it. |

## Product decisions (made after planning)

| # | Date | Decision | Reason / source |
|---|---|---|---|
| P1 | 2026-12-02 | The first reel counts: landing on reel #1 = 1 (OQ-1) | Every reel watched counts, not only swipes. |
| P2 | 2026-12-02 | Limit N means N reels are allowed. Count == N is yellow; N+1 is red and fires the one-time nudge (OQ-3, OQ-4) | Clear off-by-one rule. |
| P3 | 2026-12-02 | The pill shows today's total across all surfaces (OQ-7) | One number per day. |
| P4 | 2026-12-02 | Time before the 2-minute idle pause counts; the 2-minute rule stays (OQ-11) | A long reel watched without swiping is still watched. |
| P5 | 2026-12-02 | Broken-detection alert: in Instagram/YouTube for 5+ min with 20+ scroll events and 0 counts. Shown as a banner on the app home screen plus at most 1 notification per day. Thresholds go in DetectionConfig (OQ-18) | Makes silent detection failure visible. |
| P6 | 2026-12-02 | The Instagram PWA stays out of scope (OQ-22) | Matches problemstatement.txt. |
| P7 | 2026-12-02 | Application ID is `com.mrigank.notch` (supersedes E3) | Owner's namespace. |
| P8 | 2026-12-02 | GitHub repo `mrigank-raj/notch` is public | Owner's call. |
| P9 | 2026-12-02 | Broken-detection threshold is 20 **settled swipes**, not 20 raw scroll events (amends P5) | One swipe fires several scroll events, so 20 raw events could be only 3–5 swipes. |
| P10 | 2026-12-02 | Default daily limit 50; min 5, max 500 (OQ-2) | Sensible start, bounded range. |
| P11 | 2026-12-02 | Today-only raise: 30s wait, then type "I want more reels today". Case and punctuation ignored, input trimmed. The wait restarts if the user leaves the screen. Lasts today only (OQ-5). **Amends L19.** | The friction is the wait and the typing, not catching typos. |
| P12 | 2026-12-02 | Standing limit is a separate control: lowering applies instantly; raising applies from tomorrow, with no phrase (OQ-5). **Amends L19.** | The delay is the friction. |
| P13 | 2026-12-02 | Nudge: pill expands for 4s, "Limit crossed. {count} reels today", one 300ms vibration (OQ-6) | Final copy and feel. |
| P14 | 2026-12-02 | Lowering the limit below today's count turns the pill red at once; the nudge fires on the next counted reel, never inside Notch. One nudge per limit crossed: crossing a raised limit gives a second nudge (OQ-8). **Amends L17** ("one-time" = once per limit). | Each limit the user sets gets its own moment. |
| P15 | 2026-12-02 | Trend: 7/30-day toggle, default 7; shows count and time (OQ-10) | Short and medium view. |
| P16 | 2026-12-02 | Projections hidden until 3 days of data ("Projections unlock after 3 days"); days 3–6 average the available days with "Based on N days" (OQ-12) | Honest numbers early on. |
| P17 | 2026-12-02 | Projection copy: "At this pace: {X} hours a year, about {Y} waking days." and "Over 10 years, that's {Z} waking months of your life." Only 1-year and 10-year spans, always shown. Waking day = 16h; waking month = 30 waking days (OQ-13) | Small numbers are the reward for improving. |
| P18 | 2026-12-02 | Stats show the per-app split (Instagram, YouTube, Chrome) for today and for the selected trend range (OQ-14) | Shows which app is the habit. |
| P19 | 2026-12-02 | Notification shade pulled down in Reels: pill stays. Split screen out of scope (OQ-20) | The shade isn't leaving. |
| P20 | 2026-12-02 | Accessibility description: "Notch counts the reels and shorts you swipe through in Instagram, YouTube and Chrome and shows your count at the top of the screen. It does not read your messages, collect personal data or send anything off your phone. Everything stays on this device." (OQ-21). Kept true by E24 and E26. | Trust. Must stay true of the code. |
| P21 | 2026-12-02 | Onboarding step 6: notification permission, after battery and before the test step. Skipped below Android 13 or if already granted. If denied, the alert is banner only (OQ-23). **Amends L26** (now 7 steps). | The daily alert needs it on Android 13+. |
| P22 | 2026-12-02 | E18 approved: lowering the standing limit applies today and cancels any today-only raise | Owner confirmed. |
| P23 | 2026-12-02 | Projections count a completed day only if the service was running that day. Days without a heartbeat are **excluded** from the average, not counted as 0. Zero-reel days with the service running count as 0. If exclusions leave fewer than 3 days, projections stay locked. Ended days only; unlock on day 4 stays. **Amends E21.** | A killed service must not make the habit look smaller than it is. |
| P24 | 2026-12-02 | M1 debug log may keep recording which apps are opened; it's removed in M2 as planned (E24) | Useful for discovery; short-lived. |
| P25 | 2026-12-02 | Release checklist: before sharing any APK, verify every sentence of the accessibility description is true of that build | Never ship a false claim (P20). |
| P26 | 2026-12-02 | YouTube identity: approve the discovery tweak (0ms batching, viewer-only text logging). It must not block M2. If no per-short identifier is found, each settled scroll burst on `reel_player_underlay` = one swipe, and the half-swipe overcount is accepted | Consistent with the overcount rule (L10). |
| P27 | 2026-12-02 | "Left the viewer" uses an active-window ownership check. Never hide the pill because of events from overlay apps | YourHour fired window events while the user stayed in YouTube/Chrome. |
| P28 | 2026-12-02 | Proposed `DetectionConfig` changes approved. Every ID and pattern is marked with the device and app version it was verified on | Traceability when apps update. |
| P29 | 2026-12-02 | Test privacy rule: if a personal screen (call, messages, notifications) appears during a test, discard those frames | Test data must not hold personal content. |
| P30 | 2026-12-02 | Chrome + Instagram is a **primary** surface (the owner's daily use). Chrome moves to M3, right after app counting. **Amends L5 and L31** | Build for real use first. |
| P31 | 2026-12-02 | Pill stays top-centre like a dynamic island. Overlay apps in the same spot: no special handling in v1; logged as v2 item OQ-24. Owner disables YourHour for testing | Keep the design; handle conflicts later. |
| P32 | 2026-12-02 | Reruns (Instagram app, Chrome + YouTube) after the owner confirms Instagram is installed and YourHour is off; the owner leaves the phone alone. Then a 2-minute human half-swipe test on Shorts | Clean test conditions. |
| P33 | 2026-12-02 | `DetectionConfig` additions approved. Instagram app: viewer `clips_viewer_view_pager` counted only when visible, identity = pager index, never `clips_tab`. YouTube app: identity = `@handle` description + title description; settled burst on `reel_player_underlay` is the fallback (P26) only when those are missing. Chrome + YouTube: `m.youtube.com/shorts/<id>` verified; repeated IDs during page load are ignored | Verified in the M1 reruns. |
| P34 | 2026-12-02 | Identity privacy rule: channel handles, titles and reel IDs are used **only in memory** to detect a change. Never written to disk, persistent logs or the database. At most the last identity (or a hash of it) is kept in memory. Only counts and times are stored | "Does not collect personal data" must stay literally true. |
| P35 | 2026-12-02 | English-only YouTube title detection is fine for v1. Other languages: v2 (OQ-25) | The owner's phone is in English. |
| P36 | 2026-12-02 | M1 approved. Chrome + Instagram (and Chrome + YouTube, same address-bar logic) counting moves into M2. M3 keeps only the Chrome hidden-address-bar fallback, which is blocked on OQ-26 | Primary surface, already verified. |
| P37 | 2026-12-02 | OQ-26 → (b): keep the Chrome hidden-address-bar fallback as a task; build it only if the bar is ever observed hiding | No signal exists today, and the bar never hid in tests. |
| P38 | 2026-12-02 | Chrome compares only against the last reel ID seen (clarifies E38): swiping back counts, as in the apps. No full-visit set | Consistency with L10. The M1 logs had no evidence of A → B → A flicker during load (URL text was never logged). |

## Engineering decisions

| # | Date | Decision | Reason |
|---|---|---|---|
| E1 | 2026-12-01 | AGP 8.13.0, Gradle 8.14.3, Kotlin 2.2.20, compileSdk/targetSdk 36, minSdk 26, JVM 17 | Recent stable versions I'm confident exist. Avoids AGP 9's Kotlin plugin changes. See ARCHITECTURE.md. |
| E2 | 2026-12-01 | No third-party or AndroidX dependencies; plain Views, platform SQLite | A few simple screens don't justify Compose or Room. Smaller APK, fewer moving parts. |
| E3 | 2026-12-01 | ~~Package / applicationId `com.notch.app`~~ Superseded by P7 | A placeholder. |
| E4 | 2026-12-01 | During M1–M7 the launcher opens the debug screen; it gets hidden in M8 | There is nothing else to open yet. |
| E5 | 2026-12-01 | Service event timeout is set in code from `DetectionConfig`, not in the service XML | Keeps every timing value in the one config file. |
| E6 | 2026-12-01 | M1 debug log is in memory (last 1000 lines) plus Logcat; nothing written to disk | Debug data only. Logcat covers longer sessions. |
| E7 | 2026-12-01 | M1 logs `TYPE_WINDOW_CONTENT_CHANGED` only when Verbose is on | Video apps fire it constantly, so it would flood the buffer. |
| E8 | 2026-12-01 | Gradle wrapper: only `gradle-wrapper.properties` is committed, no `gradlew` script or jar | Android Studio syncs from the properties file. The CLI wrapper can be generated later if needed. |
| E9 | 2026-12-02 | Midnight (OQ-9): the day key is the local date at the moment of each count. After midnight the pill shows the new day's total on its next update, even mid-session. Nudge state is stored per date, so it resets at midnight. A running time interval is split across the two days. | Follows directly from L20 (reset at midnight) + L15 (pill shows today's count). |
| E10 | 2026-12-02 | Data retention (OQ-15): keep daily rows forever. No "reset data" feature in v1; uninstalling clears everything. | About 3 rows per day (~1,100 a year), so size is negligible. A reset feature isn't in context.md. |
| E11 | 2026-12-02 | Onboarding skips (OQ-16): the restricted-settings step shows only on Android 13+ and only if the service isn't already enabled. The accessibility step is skipped if the service is already enabled. The battery step shows on every phone unless the app is already exempt (`PowerManager.isIgnoringBatteryOptimizations`). | There's no public API to detect "restricted settings allowed", so service-enabled is the proxy. OEM autostart screens can't be detected, so we don't try. |
| E12 | 2026-12-02 | Debug screen access after M8 (OQ-17): long-press the title on the app home screen | Hidden from normal use and needs no extra launcher icon. Developer-only tool. |
| E13 | 2026-12-02 | Chrome URL scope (OQ-19): count any URL that identifies a single reel/short: `instagram.com/reels/<id>`, `instagram.com/reel/<id>`, `youtube.com/shorts/<id>`, `m.youtube.com/shorts/<id>`. Still UNVERIFIED on device. | L13 says reels count wherever they're opened. Chrome on Android usually serves YouTube as `m.youtube.com`. |
| E14 | 2026-12-02 | Re-entering the viewer counts the reel on screen again (last reel identity is cleared when the viewer closes) | Remembering identity across exits adds state and edge cases. An overcount is accepted per L10. |
| E15 | 2026-12-02 | Broken-detection alert (P5) details: covers the Instagram and YouTube **apps** only, not Chrome. "In the app for 5+ min" = continuous time in that package; the window restarts on leaving the app or on any count. "Scroll events" = raw `TYPE_VIEW_SCROLLED` events from that package. "App home screen" = the stats screen, which becomes the launcher in M8. The once-per-day notification is tracked by date in Settings. | P5 names only Instagram/YouTube, and Chrome is accepted as approximate. These are direct readings of the thresholds. |
| E16 | 2026-12-02 | Commits use the GitHub noreply email (`…+mrigank-raj@users.noreply.github.com`), set in this repo's git config. History was rewritten to it before going public. | Keeps the personal email out of a public repo. |
| E17 | 2026-12-02 | "Settled swipe" (P9) = a burst of scroll events followed by SETTLE_MS of quiet, whether or not the reel changed. Supersedes the "raw scroll events" part of E15. | The same settle timer the counter uses, so there's no second definition of a swipe. |
| E18 | 2026-12-02 | Limit model: `standingLimit`, `pendingStandingLimit` + effective date (tomorrow), and `todayRaise` + date. Today's limit = todayRaise if set for today, otherwise standingLimit. Lowering the standing limit applies to today and **clears any today-only raise**. | Follows "lowering applies instantly". Flagged to the owner to confirm. |
| E19 | 2026-12-02 | Phrase match: lowercase, drop everything except letters, digits and spaces, collapse spaces, trim, then compare to "i want more reels today". | Implements P11 "ignore case and punctuation". |
| E20 | 2026-12-02 | "Leaves the screen" (P11) = the raise screen's `onPause` (home, app switch, screen off, opening another screen). Coming back restarts the wait at 30s. | A standard Android lifecycle signal. |
| E21 | 2026-12-02 | *(Amended by P23.)* A "day of data" (P16) = a **completed** calendar day since the first day the service ran, including days with 0 reels. Today is excluded until it's over. | A partial today would understate the average (at 9am it looks like a great day). Zero days are real days. Limitation: days when the OS killed the service also read as 0. Flagged to the owner. |
| E22 | 2026-12-02 | Rounding: X whole hours, Y whole waking days, Z one decimal of waking months. | Readable, and keeps small changes visible in Z. |
| E23 | 2026-12-02 | Nudge bookkeeping (P14): store the set of limits already nudged today. A counted reel with count > today's limit and the limit not in the set → nudge, then add it. Nudges only fire from the counting path inside a viewer, so never inside Notch. | Implements "one nudge per limit crossed" with one small set per day. |
| E24 | 2026-12-02 | Text rule, to keep P20 true: the code reads on-screen text **only** from (a) nodes inside the Reels/Shorts viewer, if needed to tell reels apart (M2), and (b) Chrome's url bar while Chrome is in front (M6). URLs are matched in memory and only the reel ID is kept. Text is never logged or stored. The debug log records only package names, event types, class names and view IDs. From M2, the debug log stops recording **which other apps** you open (it records just "left to another app"). | "Does not read your messages / collect personal data" must stay literally true. |
| E25 | 2026-12-02 | Notification step (P21): `POST_NOTIFICATIONS` is requested once. If denied, we don't ask again and the app works banner-only. | Android limits re-asking anyway. Respects the user's answer. |
| E26 | 2026-12-02 | From M2 (when data is first saved to disk): add `dataExtractionRules` excluding all app data from both cloud backup and device-to-device transfer. `allowBackup="false"` alone doesn't block device-to-device transfer on Android 12+. | Makes "Everything stays on this device" true. |
| E27 | 2026-12-02 | Heartbeat for P23: an `active_day(date PRIMARY KEY)` table. The service inserts today's date on connect and on the first event it receives each new day (one in-memory date check per event, so no timer). A day is "service running" if its date is in the table. | No timer, so Doze and OEM battery managers don't affect it. Limitation: a day when the phone wasn't used at all is excluded rather than counted as 0. That's rare, and excluding it is the conservative choice. |
| E28 | 2026-12-02 | Discovery mode (P26): event batching (`notificationTimeout`) is 0ms. SETTLE_MS (300) after the last scroll or window event in an app with configured viewer IDs, the debug log records the visible text/descriptions of nodes **inside the viewer only** (the subtree of the first matching viewer ID). This is a discovery-only exception to E24's "text is never logged" and must be removed before any shared build (release checklist). The final batching value is decided in M2 | Finds a per-short identity without breaking the text rule outside the viewer. |
| E29 | 2026-12-02 | Chrome url bar content-changed events are always logged (ID only, no text), even with Verbose off | M1 test: those events are the Chrome signal, and Verbose-off hid them. |
| E30 | 2026-12-02 | Milestone renumbering for P30: Chrome M6→M3, pill M3→M4, limit M4→M5, stats M5→M6. M1, M2, M7, M8 unchanged. Entries above this line use the old numbers. Build-order check: Chrome counting needs only the engine + DayStore (M2), not the pill, limit or stats, so the move doesn't break anything | Keeps each milestone testable on its own. |
| E31 | 2026-12-02 | Active-window check (P27): on a window event from another package, re-read the package that owns the active window (`rootInActiveWindow`). The viewer closes only if that owner isn't the viewer app, or the viewer IDs are gone. `IGNORED_PACKAGES` is a quick pre-filter only | Overlay apps fire window events without taking the foreground. |
| E32 | 2026-12-02 | E28's viewer-text logging is **removed** (it conflicted with P34, and the identity has been found). Replaced by identity-change logging: "identity CHANGED (#n) / same / MISSING", with no text. Event batching stays at 0ms until M2 decides | Complies with P34 and still gives everything the half-swipe test needs. |
| E33 | 2026-12-02 | YouTube identity details: the handle is required, the title is optional (empty if not found). Kept as `String.hashCode()` of handle + title, in memory only. The last identity is cleared when the viewer closes **or the identity is missing**. Missing identity → fallback: the settled burst counts as one swipe | Verified: a sponsored short (no `@handle`) gave MISSING, and ads must count (L13). Clearing on missing means a back-swipe from an ad to the previous short still counts. |
| E34 | 2026-12-02 | Instagram viewer check = `clips_viewer_view_pager` exists **and** `isVisibleToUser`. Its from/to index is the identity | Verified: Instagram keeps the pager in the tree, hidden, on the feed. A uiautomator dump (visible nodes only) showed it absent on the feed. |
| E35 | 2026-12-02 | Human half-swipe result (NP1 / YouTube 21.47.483): identity-based detection matched the owner's report exactly: 4 snap-backs → 0, 1 half-swipe taken too far → 1, 3 full swipes (one ad via fallback) → 3. Observation for M2: every real page move had a `reel_recycler` event with \|dy\| ≥ 600px, while snap-backs stayed ≤ ~290px. That's a candidate to make the ad fallback stricter (to be tested, not adopted). At 0ms batching the logcat buffer overflowed and dropped the first ~10s | Confirms P33 identity, informs the M2 batching value and fallback. |
| E36 | 2026-12-02 | Late-load protection: when the YouTube identity is missing after a swipe, the engine doesn't count straight away. It re-checks every 250ms for up to 1s (`MISSING_IDENTITY_*`). Identity appears → counted once by identity. Still missing → counted once by the fallback. A new swipe during the grace period proves the pending reel was real, so it counts too | Prevents "missing then changed" double counts on one short. Not observed in the M1 test, but plausible; covered by unit tests with a fake clock. |
| E37 | 2026-12-02 | Final event batching: 100ms | At 0ms logcat overflowed (E35). At 100ms the M1 tests still delivered every swipe and url bar change, and counting no longer depends on summing `dy`. |
| E38 | 2026-12-02 | *(Wording corrected by E44/P38.)* Chrome: count when the reel ID differs from the last reel ID seen. Non-reel URLs in between (page load, the home page) change nothing. The last ID resets when Chrome leaves the foreground | Page load fires several url bar changes, with intermediate URLs that may not match. Trade-off: re-viewing the same reel in one Chrome visit after visiting another page isn't recounted. |
| E39 | 2026-12-02 | Chrome URL regexes also accept an `https://` prefix | The url bar shows the full URL while focused. Harmless otherwise. |
| E40 | 2026-12-02 | App viewer reads happen only when the active window belongs to the app that sent the event. Otherwise, e.g. with the notification shade over Reels, nothing changes | Keeps the shade or a dialog from closing the viewer (P19). |
| E41 | 2026-12-02 | Opening Notch itself counts as leaving the viewer. `moved` is set only by scroll events from the swipe sources (`reel_player_underlay`, `clips_viewer_view_pager`) | Comment panels and feeds also scroll, and those mustn't trigger the ad fallback. |
| E42 | 2026-12-02 | DayStore: SQLite tables `day(date, surface, count, seconds)` and `active_day(date)`. Increment = `INSERT OR IGNORE` + `UPDATE`, because minSdk 26 lacks SQLite UPSERT (3.24+). Writes on the main thread (one tiny statement each) | Smallest correct schema on every supported Android version. |
| E43 | 2026-12-02 | The stricter ad fallback from E35 (count only on a `reel_recycler` jump) is **deferred**. The grace period (E36) already removes the main double-count risk, and at 100ms batching the jump sizes need re-measuring | Avoids tuning a heuristic before there's evidence it's needed. |
| E44 | 2026-12-02 | E38 wording corrected: the code already kept only the last ID. URLs without a reel ID (page load, home page) leave it unchanged; leaving Chrome clears it. Unit test added: A → B → A = 3 | The earlier "this visit" wording wrongly implied a set. |
| E45 | 2026-12-02 | M2 device test findings (NP1): (1) a force-stop unbinds the accessibility service and **it doesn't rebind when Notch is reopened**; counting stops silently until it's re-enabled (OQ-27). (2) Instagram 457 on the owner's account switched layout mid-day: no Reels tab, and reels play inline in the home feed (`clips_*` parts inside `android:id/list`, no visible `clips_viewer_view_pager`), so they don't count under L13 (OQ-28). (3) YouTube keeps Shorts playing in a picture-in-picture mini-player after leaving; Notch treats that as left (nothing counted, time not tracked) | Recorded for product decisions; no code change. |
