# Notch Detection Logic

**The intuition:** we never count scroll events. We count **reel changes**. Something on screen identifies which reel is showing. After the user stops moving (300ms of quiet), we check that identity. If it differs from the last one, that's +1.

**Test device "NP1"** = Nothing Phone (1) A063, Android 15, Nothing OS V3.2. Verified items name the app version.

**Status:** nothing in this file marked UNVERIFIED should be coded as fact. Milestone 1 (the debug screen) is how we verify it. All values live in `DetectionConfig.kt`.

## 1. Event intake (all surfaces)

- The service receives events from **all** packages (no `packageNames` filter in the service XML). This lets it notice when the user leaves.
- Our own package is ignored.
- Events used: `TYPE_WINDOW_STATE_CHANGED` (screen/app switch), `TYPE_VIEW_SCROLLED` (swipe), and `TYPE_WINDOW_CONTENT_CHANGED` (possibly needed to detect a viewer opening; UNVERIFIED).
- `notificationTimeout`: 0ms during discovery (E28); the final value is decided in M2. At 100ms, intermediate scroll events were dropped, so their `dy` values couldn't be summed.
- Chrome url bar changes arrive as `TYPE_WINDOW_CONTENT_CHANGED` (verified NP1 / Chrome 158).

## 2. "Is the viewer on screen?" (apps)

| Surface | Signal | Status |
|---|---|---|
| Instagram | Any entry of `IG_REELS_VIEWER_IDS` (one per layout, P40/E47). Reels-tab layout: `clips_viewer_view_pager`, **only when `isVisibleToUser`**: it stays in the tree, hidden, on the feed. Never `clips_tab` (bottom-bar button) | **VERIFIED** NP1 / Instagram 457.0.0.55.73 |
| Instagram | Window class name on `TYPE_WINDOW_STATE_CHANGED` | **UNVERIFIED**: may not change between feed and Reels (single-activity apps often don't) |
| YouTube | `reel_recycler`, `reel_watch_player`: present in every Shorts snapshot, gone after back to Home. Not `reel_time_bar` (also on Home) | **VERIFIED** NP1 / YouTube 21.47.483 |

Rule: the viewer counts as "open" if **any** configured viewer ID for that package is present. The check runs on window state changes and on settled scrolls from that package.

## 3. "Did the reel change?" (apps)

We will pick a signal after looking at M1 logs. Candidates, from most to least preferred:

1. **Pager index:** **ruled out for YouTube** (NP1 / 21.47.483): from/to/itemCount are always -1.
2. **Per-reel content (chosen for YouTube, P33):** visible descriptions inside the viewer: the `@handle` node plus the title (the description after "Subscribe to …"; English only, P35). Hashed and kept in memory only (P34). Missing on sponsored shorts → fallback below (E33). **Verified** NP1 / YouTube 21.47.483.
   - **Instagram app:** the pager index of `clips_viewer_view_pager` (+1 per swipe, 5/5). **Verified** NP1 / Instagram 457.0.0.55.73.
3. **Fallback (P26), only when identity is missing:** each settled scroll burst on `reel_player_underlay` = one swipe. Half-swipes that snap back may count; that overcount is accepted.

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

- **Identity missing after a swipe (E36):** re-check every 250ms for up to 1s before using the fallback, so a late-loading short counts once. A new swipe during that time counts the pending reel too.
- **Viewer opens:** `lastReelId` is set to the reel on screen and that reel **counts +1** (P1).
- **Viewer closes:** `lastReelId` is reset. Re-entering the viewer is a fresh open, so the reel on screen counts again (E14).
- SETTLE_MS is a config value and may need tuning per surface after on-device testing.

## 4. Chrome

- Only active while the foreground package is `com.android.chrome`.
- **URL source:** text of node `com.android.chrome:id/url_bar`. **VERIFIED** NP1 / Chrome 158: host + path without scheme, e.g. `instagram.com/reels/<id>`, `m.youtube.com/shorts/<id>`.
- **Checked:** Chrome 158 shows the full path with the reel ID. Instagram web fired exactly one url bar change per swipe (5/5), and the address bar stayed visible while swiping.
- **URL patterns** (all **UNVERIFIED**, regexes in config):
  - `instagram.com/reels/<id>`: **VERIFIED** NP1 / Chrome 158
  - `instagram.com/reel/<id>` (singular, used for single-reel links; in scope per E13)
  - `m.youtube.com/shorts/<id>`: **VERIFIED** NP1 / Chrome 158, one url bar change per swipe (5/5), plus 3 during page load (repeated IDs ignored). `youtube.com/shorts/<id>` without `m.`: UNVERIFIED
- **Rule (E38):** a matched `<id>` that differs from the last ID in this Chrome visit adds 1 (the first one too, P1). Non-reel URLs in between change nothing. The last ID resets when Chrome leaves the foreground.
- **Fallback reality check:** Chrome sent zero `TYPE_VIEW_SCROLLED` events during web reel swipes in every M1 test, so the settled-swipe fallback below has no signal (OQ-26).
- **Address bar hidden while scrolling:** if the url bar node is missing or unreadable, **and** the last known URL matched a pattern, use the settled-swipe fallback (§3, option 3) on Chrome's scroll events. When the URL is readable again, adopt its ID as `lastReelId` **without** counting, so the fallback and the URL don't double-count the same reel.
- Chrome is accepted as approximate.

## 5. Pill show / hide rules

- **Show:** within about 1s of the viewer being detected as open (§2 or a Chrome URL match).
- **Hide**, when any of these happens:
  - a window event from another package **and** the active window's owner (`rootInActiveWindow`) is no longer the viewer app (P27, E31). Overlay apps (seen: YourHour) fire window events without taking the foreground; they must never hide the pill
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
| Instagram Reels viewer ID | `clips_viewer_view_pager` (visible only) | VERIFIED NP1 / IG 457.0.0.55.73 |
| YouTube Shorts viewer IDs | `reel_recycler`, `reel_watch_player` | VERIFIED NP1 / YT 21.47.483 |
| YouTube swipe source | `reel_player_underlay` | VERIFIED NP1 / YT 21.47.483 |
| Reel identity signal per app | YT: `@handle` + title hash, fallback P26. IG: pager index | VERIFIED NP1 |
| Chrome url bar ID | `com.android.chrome:id/url_bar` | VERIFIED NP1 / Chrome 158 |
| Chrome URL regexes | see §4 | IG VERIFIED; YT partly |
| Ignored packages | `com.android.systemui`, `com.google.android.inputmethod.latin` | seen on NP1 |
| SETTLE_MS | 300 | from context.md, tune |
| IDLE_PAUSE_MS | 120000 | from context.md |
| Event notificationTimeout | 100 | E37 |
| MISSING_IDENTITY_GRACE_MS / RECHECK_MS | 1000 / 250 | E36 |
| PAGE_JUMP_MIN_SCREEN_FRACTION | 0.15 (360 px on NP1) | P42, P44; measurements in E49, E51. Only used when identity is still missing after 1s (E50) |
| Yellow threshold | 0.75 of the limit | from context.md |
| BROKEN_MIN_DURATION_MS | 300000 (5 min) | P5 |
| BROKEN_MIN_SWIPES | 20 | P9 |

## 9. Text privacy rule (E24)

Text is read **only** from Reels/Shorts viewer nodes (if needed for reel identity) and Chrome's url bar while Chrome is in front. Text is never logged or stored. Handles, titles and reel IDs are used only in memory to detect a change; at most the last identity (or its hash) is kept (P34). Only counts and times are stored. Any new detection signal that needs text from somewhere else must go back to the owner first, because it would break the accessibility description (P20).
