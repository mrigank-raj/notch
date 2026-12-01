# Notch: Context and Locked Decisions

This file holds every decision made during planning. Treat it as the source of truth. If something here is unclear or seems wrong, ask before changing it.

## Name
- The app is called Notch: the pill sits at the camera notch, and it notches up a count with every reel.

## Platform and distribution
- Native Android app, Kotlin.
- Distributed as a sideloaded APK. No Play Store for v1.
- Built in Android Studio, code written with Claude in VS Code, tested on a real phone.

## Surfaces in scope (v1)
1. Instagram app (`com.instagram.android`), Reels viewer
2. YouTube app (`com.google.android.youtube`), Shorts viewer
3. Chrome (`com.android.chrome`) on `instagram.com/reels/...` and `youtube.com/shorts/...`

Chrome is the weakest surface and is built last.

## How detection works (high level)
- One `AccessibilityService` does all detection. It listens to all apps (not only the three) so it knows when the user leaves Reels/Shorts, and filters in code.
- Apps: detect that the Reels/Shorts viewer is on screen using view IDs from the accessibility node tree.
- Chrome: read the address bar text (`com.android.chrome:id/url_bar`, to be verified on device) and match reels/shorts URL patterns. Each reel's ID is in the URL.
- The pill is drawn by the accessibility service itself as an overlay (`TYPE_ACCESSIBILITY_OVERLAY`), so no separate "display over other apps" permission is needed.

## Counting rules
- Count every swipe that lands on a different reel. Swiping back up also counts. This is a deliberate choice: simpler and more robust, and an overcount works in the user's favour.
- Count reel changes, not raw scroll events. One swipe fires many scroll events, and a half-swipe that snaps back must not count. Flow: scroll event, wait about 300ms to settle, check whether the reel on screen changed, then +1.
- Chrome: any change of reel ID in the URL = +1. When the address bar is hidden (Chrome hides it while scrolling) and the URL can't be read, fall back to settled swipe detection. Accept that Chrome is approximate.
- Reels opened anywhere (Reels tab, DMs, Explore, profile) count if they open in the Reels/Shorts viewer.
- Ads/sponsored reels count.

## The pill (dynamic island)
- Appears as soon as Reels/Shorts opens; hides when the user leaves (home, another app, another screen in the same app).
- Shows the live count for today.
- Colours: green under 75% of the daily limit, yellow from 75%, red once the limit is passed.
- When the limit is crossed: a one-time nudge. The pill expands for a few seconds with a message like "Daily limit crossed" plus a short vibration. After that it stays red with no further nudges.

## Daily limit
- Set by the user.
- Lowering the limit applies instantly.
- Raising the limit needs friction: a 30-second wait, then typing a phrase like "I want more reels today".

## Day boundary
- The day resets at midnight.

## In-app stats (only when the app is opened, never on the pill)
- Reels count today and daily trend over time.
- Time spent in Reels/Shorts viewers. The timer runs while the viewer is open, pauses when the screen turns off or after about 2 minutes with no swipe.
- Projections: based on the 7-day average, not today alone.
  - Hours per year
  - Waking days per year (based on 16 waking hours a day). Example: 2 hrs/day = 730 hrs/year = about 45 waking days.
  - Long-range framing, e.g. "over 10 years that's more than a full waking year".
- All numbers must be honestly computed. No made-up stats.

## Data kept
- Daily totals (count and time) per day, with a per-surface split, stored locally on the device. No accounts, no cloud.

## Onboarding (first launch only)
1. What the app does, in one screen
2. Set daily limit
3. Allow restricted settings (Android 13+ greys out accessibility for sideloaded apps): button to open App info plus a 2-step visual guide (App info, three-dot menu, Allow restricted settings)
4. Enable the accessibility service, with a button that deep-links to it
5. Disable battery optimisation (needed on Xiaomi, Realme, Oppo and similar)
6. Test step: "Open a reel now". When the pill appears, onboarding is complete

## Upkeep (Instagram/YouTube updates will break detection)
- All detection rules (package names, view IDs, URL patterns) live in one config file. Never scattered through the code.
- Hidden debug screen that logs which package and view ID fired each event, so new IDs can be found by scrolling a reel and copying them into the config.
- Broken-detection alert: if the user is in Instagram/YouTube and scrolling a lot but nothing is counted for a few minutes, show a small "detection may be broken" flag.
- Later (not v1): fetch the config from a remote URL (e.g. GitHub raw JSON) so fixes reach users without a new APK.

## Build order
1. Accessibility service that only logs events, plus the debug screen. Find the real view IDs on the phone.
2. Counting for Instagram and YouTube apps, daily count saved.
3. Pill overlay: shows when Reels/Shorts opens, hides when leaving.
4. Daily limit, green/yellow/red, nudge, raise-limit friction.
5. Stats screen: daily trends, time spent, projections.
6. Chrome support.
7. Broken-detection alert.
8. Onboarding flow.

Each step must be testable on the real phone before moving to the next.

## Known risks
- View IDs change with app updates (handled by config + debug screen).
- Chrome address bar hides during scrolling (handled by fallback, accepted as approximate).
- OEM battery managers can kill the service (handled in onboarding).
- Exact view IDs for Reels/Shorts viewers are NOT known yet. They must be discovered on device in step 1, not guessed.
