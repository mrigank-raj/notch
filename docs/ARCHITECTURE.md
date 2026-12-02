# Notch Architecture

**The idea in one line:** one accessibility service watches the screen, a small pure-Kotlin engine decides "is this a reel viewer, and did the reel change?", and everything else (the pill, storage, stats) hangs off that engine's output.

```
 Android system
   │ AccessibilityEvents (all apps)
   ▼
 NotchAccessibilityService ──raw events──► DebugLog ──► DebugActivity (hidden)
   │  reads node tree / Chrome url bar
   ▼
 DetectionEngine (pure Kotlin, reads DetectionConfig)
   │  outputs: viewerOpened(surface) / viewerClosed / reelChanged(surface) / swipeSeen
   ├──► Counter ──► DayStore (SQLite) ◄── StatsActivity
   ├──► SessionTimer ──► DayStore
   ├──► PillOverlay (TYPE_ACCESSIBILITY_OVERLAY, owned by the service)
   └──► BrokenDetectionWatch ──► banner on home (stats) screen + max 1 notification/day

 Settings (SharedPreferences): daily limit, onboarding done, nudge-shown-for-date, broken-alert-notified-for-date
 OnboardingActivity: first launch only
```

Everything runs in **one process**, so components talk through plain Kotlin calls and objects. No IPC, no broadcasts between our own components, no event bus.

## Components

| Component | What it does | Android APIs | Milestone |
|---|---|---|---|
| **DetectionConfig** (`DetectionConfig.kt`) | The **only** place for package names, view IDs, URL patterns and timing values. | none (Kotlin `object`) | M1, grows each milestone |
| **NotchAccessibilityService** | Receives events from all apps. Filters by package in code, hands events to the engine, and owns the overlay window. | `AccessibilityService`, `AccessibilityEvent`, `AccessibilityNodeInfo`, `rootInActiveWindow`, `WindowManager` | M1 |
| **DebugLog** | In-memory ring buffer (last 1000 lines), also mirrored to Logcat with tag `Notch`. | `android.util.Log` | M1 |
| **DebugActivity** | Shows the service status and the event log, with Copy and Clear. | `Activity`, `ClipboardManager`, `Settings.ACTION_ACCESSIBILITY_SETTINGS` | M1 |
| **DetectionEngine** | Decides when a reel counts: open app viewer, last identity hash, missing-identity grace, last Chrome ID. Pure Kotlin, unit-tested on the PC; time is passed in. The settle timer lives in the service. | none | M2 |
| **Counter** | Applies +1 to today and the surface, handles the midnight rollover, and notifies the pill. | none | M2 |
| **DayStore** | One table: `day (date TEXT, surface TEXT, count INT, seconds INT, PRIMARY KEY(date, surface))`. | `SQLiteOpenHelper` (platform) | M2 |
| **PillOverlay** | Draws, colours, shows and hides the pill. Expands it for the nudge. | `WindowManager.addView` with `TYPE_ACCESSIBILITY_OVERLAY`, `Vibrator` | M4, M5 |
| **Settings** | Daily limit, onboarding flag, last nudge date. | `SharedPreferences` | M5 |
| **LimitActivity** | Lower the limit instantly; raise it after a 30s wait plus a typed phrase. | `Activity`, `EditText`, `Handler` | M5 |
| **SessionTimer** | Accumulates viewer time. Pauses on screen off or after 2 minutes idle. | `BroadcastReceiver` for `ACTION_SCREEN_OFF`/`ON`, registered inside the service | M6 |
| **StatsActivity** | Today, trend bar chart, time, projections. | `Activity`, a custom `View` with `Canvas` for bars | M6 |
| **Chrome support** | Reads the url bar node text, matches URL patterns, falls back to settled swipes. | `AccessibilityNodeInfo.findAccessibilityNodeInfosByViewId` | M2 (fallback: M3, OQ-26) |
| **BrokenDetectionWatch** | Tracks scroll events vs counts per app window (DETECTION.md §7b). | `NotificationManager`, `NotificationChannel`, `POST_NOTIFICATIONS` (Android 13+) | M7 |
| **OnboardingActivity** | The 6 steps. | `Settings.ACTION_APPLICATION_DETAILS_SETTINGS`, `ACTION_ACCESSIBILITY_SETTINGS`, `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | M8 |

## Libraries: none

- **UI:** plain Android Views built in Kotlin code, with no Compose and no AppCompat. There are only a few simple screens, and skipping Compose avoids a compiler plugin, a BOM and roughly 5 dependencies. The one trade-off is that the trend chart is a ~40-line custom `View` instead of a chart library.
- **Storage:** platform `SQLiteOpenHelper` instead of Room. The schema is one table, and Room would add KSP plus code generation.
- **Tests:** JUnit 4, as `testImplementation` only (not in the APK), added in M2 for `DetectionEngine` and the stats math.
- If a library becomes clearly worth it, I'll propose it and log it in `DECISIONS.md` first.

## Toolchain versions

| Tool | Version | Why |
|---|---|---|
| Android Gradle Plugin | 8.13.0 | Latest 8.x I'm confident exists. I'm avoiding AGP 9.x because it changes how the Kotlin plugin is applied, and I'm not confident of its exact current state. |
| Gradle | 8.14.3 | Meets AGP 8.13's minimum (8.13). |
| Kotlin | 2.2.20 | Stable 2.2 line that works with AGP 8.13. |
| compileSdk / targetSdk | 36 (Android 16) | Current platform. Requires edge-to-edge handling, which the code does. |
| minSdk | 26 (Android 8.0) | Covers practically all phones in use. All the APIs we need exist at 26. |
| JVM target | 17 | AGP 8.x requirement. |

**Uncertainty:** my knowledge of releases is reliable up to mid-2025. Newer versions almost certainly exist by now. If Android Studio offers the **AGP Upgrade Assistant**, accepting it is fine. If sync fails with a JDK or "Unsupported class file" error, set *Settings → Build → Gradle → Gradle JDK* to the bundled JDK 21.

## Android behaviour that varies (stated, not assumed)

- **Restricted settings (Android 13+):** for sideloaded APKs, the accessibility toggle can be greyed out until *App info → ⋮ → Allow restricted settings*. I believe installs from Android Studio (`adb install`) are **not** restricted, but I haven't verified this on your phone. Android 15 widened where restrictions apply.
- **Battery managers:** Xiaomi/MIUI/HyperOS, Realme/ColorOS and Oppo can kill or freeze accessibility services. Steps differ by OEM and OS version. M8 handles the standard Android battery optimisation intent only; OEM "autostart" screens have no standard intent.
- **`TYPE_ACCESSIBILITY_OVERLAY`:** available since API 22 and needs no overlay permission. Whether it can draw *over the status bar / notch area* varies by device and cutout mode. To be verified in M4. Other apps' overlays can sit in the same spot (OQ-24).
- **Accessibility event detail:** whether Instagram/YouTube fill `fromIndex`/`toIndex` on scroll events, and whether their nodes have view IDs at all, is **unknown**. M1 exists to find out.
