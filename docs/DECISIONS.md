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
