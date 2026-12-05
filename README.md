<p align="center"><img src="docs/design/icon/notch_icon_512.png" width="120" alt="Notch icon: a pair of cartoon eyes giving you side-eye"></p>

# Notch

**Notch counts every reel and short you swipe, and sits at the top of your screen while you do.**

An Android app for people who lose hours to Instagram Reels and YouTube Shorts. It doesn't block anything. It just makes the number impossible to ignore, with a small pair of eyes that get more judgemental the closer you get to your daily limit.

Everything stays on your phone: no account, no internet permission, nothing sent anywhere.

## What it does

- **Counts reels and shorts** in the Instagram app, the YouTube app, and Instagram / YouTube Shorts in Chrome.
- **A pill at the top of the screen** while you watch: your count for today and a pair of cartoon eyes whose mood changes with your progress (unbothered → side-eye → really? → eye-roll → angry). Tap it to peek at today's numbers.
- **A daily limit** (100 to start). Lowering it applies straight away; raising it waits until tomorrow. Need more today? You'll sit through 30 seconds and type "I want more reels today".
- **A nudge** when you cross your limit: the pill opens with "{count}. You said {limit}." and a short "thud-thud".
- **Stats**: today's count and minutes, a streak of days under your limit, a 7 / 30-day chart, your busiest hours, the split by app, and what your habit costs over a year and ten years ("If every day was like today", then your real average).
- **Honest numbers**: days Notch wasn't running are shown as gaps, not zeros, and an alert appears if an app update stops Notch from counting.

## How it works

Notch uses one Android **accessibility service** to notice when a new reel appears in a reels viewer. Detection rules (package names, view IDs, URL patterns, timings) all live in one file, [`DetectionConfig.kt`](app/src/main/java/com/mrigank/notch/DetectionConfig.kt), so an Instagram or YouTube update can be fixed in one place. A hidden debug screen logs which views fire so new IDs can be found.

Notch only stores counts, minutes, quarter-hour counts and your limits, on the device. It never stores what you watch: titles, channel names and reel IDs are used in memory only to tell one reel from the next.

## Install

Notch isn't on the Play Store. To install the APK:

1. Download and open the APK on your phone (Android 8 or newer).
2. If you see **"App blocked to protect your device"** (Play Protect blocks sideloaded apps that ask for accessibility access in some countries), turn off *Play Store → profile → Play Protect → Scan apps with Play Protect*, install, then turn it back on.
3. Open Notch and follow the three onboarding screens. If Android says **"App was denied access"**, Notch shows the fix: *App info → ⋮ → Allow restricted settings*, then try again.

## Build

No Android Studio needed. With JDK 17+, the Android SDK (compileSdk 36) and Gradle 8.14:

```sh
gradle testDebugUnitTest assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

The app has no third-party dependencies (JUnit is test-only). Release builds are signed with a key kept outside this repository.

## Project docs

| File | What's in it |
|---|---|
| [`docs/PRD.md`](docs/PRD.md) | Product requirements |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | How the pieces fit together |
| [`docs/DETECTION.md`](docs/DETECTION.md) | How reels are detected in each app |
| [`docs/DECISIONS.md`](docs/DECISIONS.md) | Every product (P) and engineering (E) decision, dated |
| [`docs/TASKS.md`](docs/TASKS.md) | Milestones, test steps and the release checklist |
| [`docs/design/`](docs/design/) | Design specs for the pill, stats screen, onboarding and icon |

## Status

Version 1.0: tested on a Nothing Phone (1), Android 15. Early version; other phones may behave differently, especially ones with aggressive battery managers (Xiaomi, Realme, Oppo).

Made with ❤️ by Mrigank, a recovering scroller. Now go outside.
