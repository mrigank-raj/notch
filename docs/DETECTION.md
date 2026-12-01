# Notch Detection Logic

**The intuition:** we never count scroll events. We count **reel changes**. Something on screen identifies which reel is showing. After the user stops moving (300ms of quiet), we check that identity. If it differs from the last one, that's +1.

**Status:** nothing in this file marked UNVERIFIED should be coded as fact. Milestone 1 (the debug screen) is how we verify it. All values live in `DetectionConfig.kt`.

## 1. Event intake (all surfaces)

- The service receives events from **all** packages (no `packageNames` filter in the service XML). This lets it notice when the user leaves.
- Our own package is ignored.
- Events used: `TYPE_WINDOW_STATE_CHANGED` (screen/app switch), `TYPE_VIEW_SCROLLED` (swipe), and `TYPE_WINDOW_CONTENT_CHANGED` (possibly needed to detect a viewer opening; UNVERIFIED).
- `notificationTimeout`: 100ms. This is a config value and may be tuned after M1.

## 2. "Is the viewer on screen?" (apps)

| Surface | Signal | Status |
|---|---|---|
| Instagram | One or more view IDs present only in the Reels viewer, found with `findAccessibilityNodeInfosByViewId` on `rootInActiveWindow` | **UNVERIFIED**: IDs unknown, to be found in M1 |
| Instagram | Window class name on `TYPE_WINDOW_STATE_CHANGED` | **UNVERIFIED**: may not change between feed and Reels (single-activity apps often don't) |
| YouTube | View ID(s) present only in the Shorts player | **UNVERIFIED**: IDs unknown, to be found in M1 |

Rule: the viewer counts as "open" if **any** configured viewer ID for that package is present. The check runs on window state changes and on settled scrolls from that package.

## 3. "Did the reel change?" (apps)

We will pick a signal after looking at M1 logs. Candidates, from most to least preferred:

1. **Pager index:** `TYPE_VIEW_SCROLLED` from the viewer's pager, with `fromIndex`/`toIndex`. Reel identity = `toIndex`. **UNVERIFIED**: the app may not fill these fields (they would be -1).
2. **Per-reel content:** a node whose text or content description differs per reel, such as the author's username, a caption, or the audio label. Reel identity = that text. **UNVERIFIED**: needs IDs, and may need M1 to also log node text (not logged yet, to keep M1 minimal).
3. **Fallback:** a settled scroll with enough vertical travel (`scrollDeltaY`, API 28+). This is the least reliable, because a snap-back can look like travel.

### Settle / debounce rule (all surfaces)

```
on TYPE_VIEW_SCROLLED from an open viewer:
    (re)start settle timer (SETTLE_MS = 300, from context.md "about 300ms")
when the timer fires (no scroll event for 300ms):
    id = currentReelIdentity()
    if id != null and id != lastReelId:
        lastReelId = id
        count += 1          # swiping back up also counts: identity changed
    # half-swipe that snaps back → id == lastReelId → no count
```

- **Viewer opens:** `lastReelId` is set to the reel on screen and that reel **counts +1** (P1).
- **Viewer closes:** `lastReelId` is reset. Re-entering the viewer is a fresh open, so the reel on screen counts again (E14).
- SETTLE_MS is a config value and may need tuning per surface after on-device testing.

## 4. Chrome

- Only active while the foreground package is `com.android.chrome`.
- **URL source:** text of node `com.android.chrome:id/url_bar` (**UNVERIFIED**, named in context.md and to be confirmed in M1/M6).
- **Risk (UNVERIFIED):** recent Chrome versions may show only the domain in the url bar when it isn't focused, not the full path. If so, the URL cannot give a reel ID, and Chrome would depend entirely on the fallback. We'll check this on device.
- **URL patterns** (all **UNVERIFIED**, regexes in config):
  - `instagram.com/reels/<id>` (from context.md)
  - `instagram.com/reel/<id>` (singular, used for single-reel links; in scope per E13)
  - `youtube.com/shorts/<id>` and `m.youtube.com/shorts/<id>`
- **Rule:** URL matches a pattern → the viewer is open, and reel identity = the captured `<id>`. The first matched `<id>` adds 1 (P1), and each new `<id>` adds 1.
- **Address bar hidden while scrolling:** if the url bar node is missing or unreadable, **and** the last known URL matched a pattern, use the settled-swipe fallback (§3, option 3) on Chrome's scroll events. When the URL is readable again, adopt its ID as `lastReelId` **without** counting, so the fallback and the URL don't double-count the same reel.
- Chrome is accepted as approximate.

## 5. Pill show / hide rules

- **Show:** within about 1s of the viewer being detected as open (§2 or a Chrome URL match).
- **Hide**, when any of these happens:
  - `TYPE_WINDOW_STATE_CHANGED` from another package that is a real app (home launcher, another app)
  - the viewer ID is no longer present, or the Chrome URL no longer matches
  - the screen turns off
- **Ignore these** (don't hide the pill): events from the keyboard (IME), System UI (notification shade, volume panel) and our own package. Pulling down the notification shade keeps the pill (P19). Split screen is out of scope. The ignore list lives in config.

## 6. Time tracking

- Runs while a viewer is open **and** the screen is on **and** the last swipe was less than IDLE_PAUSE_MS (120,000ms, from "about 2 minutes") ago.
- Pauses on: screen off (`ACTION_SCREEN_OFF`), viewer closed, or idle timeout.
- Resumes on: the next swipe inside an open viewer, or the viewer reopening.
- The time up to the pause **counts** (P4). The timer stops at the moment the idle limit is hit, so the idle minutes before it are kept.
- Time is attributed to the surface whose viewer is open.
- At midnight, a running interval is split between the two days.

## 7. Day boundary

- Day key = local date (`yyyy-MM-dd`, device timezone), computed when each count or time chunk is written.
- At midnight the next write goes to the new day. The pill reads today's total, so it switches to the new day's count on its next update. Nudge state is per date (E9).

## 7b. Broken-detection watch (M7, P5 + E15)

- Instagram and YouTube **apps** only.
- Window starts when the package comes to the foreground, and restarts on leaving it or on any count.
- Each **settled swipe** (a scroll burst followed by SETTLE_MS of quiet, whether or not the reel changed) adds 1 to the window's swipe tally (P9, E17).
- Trigger when window age >= 5 min **and** swipe tally >= 20 **and** counts in the window = 0.
- On trigger: set the banner flag for the home screen, and post the notification if none has been posted today.

## 8. Config values (all in `DetectionConfig.kt`)

| Key | Value | Status |
|---|---|---|
| Instagram package | `com.instagram.android` | from context.md |
| YouTube package | `com.google.android.youtube` | from context.md |
| Chrome package | `com.android.chrome` | from context.md |
| Instagram Reels viewer IDs | TBD | **UNVERIFIED**, M1 |
| YouTube Shorts viewer IDs | TBD | **UNVERIFIED**, M1 |
| Reel identity signal per app | TBD | **UNVERIFIED**, M1 |
| Chrome url bar ID | `com.android.chrome:id/url_bar` | **UNVERIFIED** |
| Chrome URL regexes | see §4 | **UNVERIFIED** |
| Ignored packages (IME, System UI) | TBD | **UNVERIFIED**, M1 |
| SETTLE_MS | 300 | from context.md, tune |
| IDLE_PAUSE_MS | 120000 | from context.md |
| Event notificationTimeout | 100 | engineering default, tune |
| Yellow threshold | 0.75 of the limit | from context.md |
| BROKEN_MIN_DURATION_MS | 300000 (5 min) | P5 |
| BROKEN_MIN_SWIPES | 20 | P9 |

## 9. Text privacy rule (E24)

Text is read **only** from Reels/Shorts viewer nodes (if needed for reel identity) and Chrome's url bar while Chrome is in front. Text is never logged or stored. Only reel IDs are kept, and only in memory. Any new detection signal that needs text from somewhere else must go back to the owner first, because it would break the accessibility description (P20).
