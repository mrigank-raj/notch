# Notch Open Questions

Product questions are for you, and I don't resolve them. Engineering questions are decided by me and logged in `DECISIONS.md`.

## Open (product)

Onboarding, limit screen and day-one stats (P77, `docs/design/ONBOARDING_LIMIT_DAYONE_SPEC.md`):

| # | Question | Options | Recommended |
|---|---|---|---|
| OQ-46 | **Conflict:** when does the cost section switch from "If every day was like today" to the average? Your message says from day 2 (with "over {N} days" until 7); the spec says from 3 qualifying days. Also: the install day is usually partial (counting starts mid-day), so an average built on it reads low. | (a) Day 2, as in your message: average of the ended days so far ("over 1 day" on day 2). (b) From 3 ended days, as in the spec. (c) Day 2, but leave the install day out of the average when it wasn't a full day (stay on "like today" until there's one full ended day). | (a) for simplicity, unless you want (c)'s accuracy |
| OQ-47 | Guess reveal fairness and controls. The guess is about the day *before* install, but the card compares it with the install day, which is usually partial ("Yesterday: 12 reels" after installing at 9 pm). The reference card also has "See the day →", and the spec says "Dismissible" without a control. | (a) As specified; the partial day is part of the joke. (b) Reveal on the first full day instead ("Your first full day: {n} reels."). Controls: "See the day →" selects that day in the chart; dismiss = underlined "Got it". | (b) if accuracy matters more than day-2 timing; controls as described |
| OQ-48 | Battery card trigger. Notch can't tell an OEM battery kill from the user switching it off, and only stores one heartbeat per day. "Your phone put me to sleep last night" may not be literally true. | Trigger: (1) a day since install with no heartbeat at all (Notch wasn't running that whole day), or (2) Notch found off when the stats screen opens (alongside "Notch is asleep"). Only if Notch isn't already battery-exempt. Copy: keep "last night", or use "Your phone put me to sleep." | That trigger, and "Your phone put me to sleep." |
| OQ-49 | Raise-today flow details not in the spec: the action label once the 30 s are up, and whether leaving the "Fine. Say it." screen also restarts the wait. | Label after the wait: "I still want more" (with "Leave this screen and the timer starts over." under it). Leaving either raise screen restarts the wait (keeps E20's rule). | As described |
| OQ-50 | Where the "asked later" cards sit on the stats screen, and their order when several apply. Not shown in Stats5. | Under the header, above Today, at most two at a time, in this order: battery, guess reveal, notifications. Dismiss on notifications and the guess reveal: underlined "Not now" / "Got it". | As described |
| OQ-51 | Chart legend once a user has both kinds of dashed day (before their first day, and days Notch was off). | The legend names only what's in the visible range: "Dashed: no data yet", "Dashed: Notch was off", or "Dashed: no data yet or Notch was off". | As described |
| OQ-52 | Copy not in the spec that I'd need to write: the "I don't see it" help on screen 3/3. | "Check that Notch is on in Accessibility." with underlined "Open settings". | As described |
| OQ-45 | **Found in the M8 fresh-install test (E86):** on the owner's NP1 (Android 15, India), installing `Notch.apk` from the Files app showed Play Protect's "App blocked to protect your device". Google's enhanced fraud protection blocks sideloaded apps that request accessibility access when they come from a file manager, browser or messaging app (rolled out in India and some other countries). adb installs skip the check, so development never hit it. Friends who get the APK will likely be blocked too. How should Notch be shared? | (a) Tell users to turn off "Scan apps with Play Protect" for the install and back on after (a short guide before onboarding). (b) Publish through a store whose installs aren't blocked (e.g. Google Play; brings Play's accessibility-use review and the battery-permission change in the release checklist). (c) Owner-only for now; decide later. | Owner's call; (a) for friends in the short term |


## Later (v2)

| # | Question | Why it matters |
|---|---|---|
| OQ-24 | Other apps' overlays (e.g. YourHour's timer) can sit exactly where the pill is, top-centre. Should Notch detect them and move, or offer a position setting? v1: no special handling (P31). | Other users may run similar apps; the two would overlap. |
| OQ-25 | YouTube title detection relies on the English "Subscribe to …" label to find the title (P35). Support other UI languages? The `@handle` part is language-neutral. | Non-English users would get handle-only identity, so consecutive shorts from one channel could be missed. |

## Closed

| # | Question | Answer | Decided by | Date |
|---|---|---|---|---|
| OQ-1 | Does the first reel count? | Yes. Landing on reel #1 = 1 (P1). | Product | 2026-12-02 |
| OQ-2 | Default limit and range | Default 50; min 5, max 500 (P10). | Product | 2026-12-02 |
| OQ-3 | Is the limit measured in reels? | Yes, implied by the OQ-4 answer. | Engineering (from OQ-4) | 2026-12-02 |
| OQ-4 | Yellow or red at the limit? | Count == N is yellow; N+1 is red and fires the nudge (P2). | Product | 2026-12-02 |
| OQ-5 | Raising the limit | Today-only raise with a 30s wait and the phrase "I want more reels today", ignoring case and punctuation; the wait restarts on leaving. Standing limit: lower instantly, raise from tomorrow with no phrase (P11, P12). | Product | 2026-12-02 |
| OQ-6 | Nudge details | 4s, "Limit crossed. {count} reels today", one 300ms vibration (P13). | Product | 2026-12-02 |
| OQ-7 | Pill count total or per surface? | Total across all surfaces for today (P3). | Product | 2026-12-02 |
| OQ-8 | Nudge after limit changes | Lowering below count: red at once, nudge on the next counted reel. One nudge per limit crossed (P14). | Product | 2026-12-02 |
| OQ-9 | Scrolling across midnight | E9. | Engineering | 2026-12-02 |
| OQ-10 | Trend range | 7/30 toggle, default 7; count and time (P15). | Product | 2026-12-02 |
| OQ-11 | Idle time before the 2-minute pause | Counted. Keep the 2-minute rule (P4). | Product | 2026-12-02 |
| OQ-12 | Projections with little data | Hidden under 3 days; days 3–6 average with "Based on N days" (P16). | Product | 2026-12-02 |
| OQ-13 | Long-range wording | Two fixed lines, 1 and 10 years, always shown (P17). | Product | 2026-12-02 |
| OQ-14 | Per-app split | Shown for today and the selected range (P18). | Product | 2026-12-02 |
| OQ-15 | Data retention | E10. | Engineering | 2026-12-02 |
| OQ-16 | Skipping onboarding steps | E11. | Engineering | 2026-12-02 |
| OQ-17 | Opening the debug screen | E12. | Engineering | 2026-12-02 |
| OQ-18 | Broken-detection alert | 5+ min in the IG/YT app, 20+ settled swipes, 0 counts. Banner on home plus max 1 notification/day (P5, P9). | Product | 2026-12-02 |
| OQ-19 | Chrome URL scope | E13. | Engineering | 2026-12-02 |
| OQ-20 | Notification shade / split screen | Shade: pill stays. Split screen: out of scope (P19). | Product | 2026-12-02 |
| OQ-21 | Accessibility description | Final text in P20; kept true by E24 and E26. | Product | 2026-12-02 |
| OQ-22 | Instagram PWA | Out of scope (P6). | Product | 2026-12-02 |
| OQ-23 | When to ask for notification permission | Onboarding step 6, skipped if not needed; denied = banner only (P21). | Product | 2026-12-02 |
| OQ-26 | Chrome hidden-bar fallback | (b) keep as a task; build only if the bar is ever seen hiding (P37). | Product | 2026-12-02 |
| OQ-27 | Service off after a force-stop | Banner with a "Fix" button on the home/stats screen; no background notification check (P39, E46). | Product | 2026-12-02 |
| OQ-28 | Instagram no-Reels-tab layout | Count full-screen vertical-swipe reels anywhere, not inline feed autoplay; investigate the signal without blocking; multi-layout config (P40, E47). | Product | 2026-12-02 |
| OQ-29 | Pill vs. 4+ notification icons | (c) accept occasional overlap; known limitation (P48). | Product | 2026-12-02 |
| OQ-30 | Pill position | Status bar, Dynamic Island style; supersedes P51 (P57). | Product | 2026-12-03 |
| OQ-31 | `{min}` before time tracking | Hide only the minutes part until M6 (P58). | Product | 2026-12-03 |
| OQ-32 | Touch margin | Acceptable; known limitation (P59). | Product | 2026-12-03 |
| OQ-33 | Busiest-hours headline | Show the share: "Your busiest hours: {start} to {end}, {p}% of your reels." Hidden when the last 7 days have no reels (P70). | Product | 2026-12-03 |
| OQ-34 | "By this time yesterday" granularity | Quarter-hour counts (P70). | Product | 2026-12-03 |
| OQ-35 | "Based on N days" in the new footnote | Add "over {N} days" for 3–6 days (P70). | Product | 2026-12-03 |
| OQ-36 | Week-over-week details | ≥3 data days in each 7-day window; ended days only; same headline in 30-day view; 0% = "About the same as last week", no arrow (P70). | Product | 2026-12-03 |
| OQ-37 | Streak edge cases | Day 1 "0 days / under {limit} in a row"; subtitle uses today's limit; days before DATA_STARTS dashed (P70). | Product | 2026-12-03 |
| OQ-38 | A day's limit | The limit in force when the day ended (P70). | Product | 2026-12-03 |
| OQ-39 | Limit line with varying limits | One line at today's limit; bars red against their own day's limit (P70). | Product | 2026-12-03 |
| OQ-40 | Special states | Before data starts also shows the footer; Notch off dims only Today (P70). | Product | 2026-12-03 |
| OQ-41 | M7 false alarms from feed browsing | (c) accept for now; measure the full-screen-swipe idea during dogfooding (P74). | Product | 2026-12-03 |
| OQ-42 | Battery step: how to ask | (b) one-tap dialog with `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`; switch to (a) if Notch is ever on Google Play (P76). | Product | 2026-12-03 |
| OQ-43 | Onboarding on the owner's existing install | (b) show once; debug "Show onboarding" for later reviews (P76). | Product | 2026-12-03 |
| OQ-44 | Testing the restricted-settings step | (b) fresh sideload on the owner's phone on 2026-12-03 (P76). | Product | 2026-12-03 |
