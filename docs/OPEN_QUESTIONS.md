# Notch Open Questions

Product questions are for you, and I don't resolve them. Engineering questions are decided by me and logged in `DECISIONS.md`.

## Open (product)

M8 onboarding (`docs/ONBOARDING_PLAN.md`):

| # | Question | Options | Recommended |
|---|---|---|---|
| OQ-42 | Battery step: how to ask. | (a) Open Android's battery optimisation list; the user finds Notch and picks "Don't optimise" (no new permission, several taps). (b) Add the `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` permission so one tap shows a system "Let Notch run in background?" dialog. Fine for a sideloaded app (Play limits it, but Notch isn't on Play). | (b) |
| OQ-43 | Your phone already has Notch set up. After the M8 install, should onboarding show once on your phone? | (a) Skip it on your phone (mark it done because Notch is already on and a limit is set). (b) Show it once so you can review it; steps 3, 4 and 6 skip themselves because they're already done. | (b), plus a debug "Show onboarding" button for later reviews |
| OQ-44 | The restricted-settings step can only be seen on a fresh sideloaded install. On your phone that means uninstalling Notch, which **deletes all its data** (counts, limits, history from 4 Dec). Also UNVERIFIED: whether "Allow restricted settings" appears in the ⋮ menu before the user has tried to turn the service on once (the screen 3 copy covers both cases). | (a) Test it on another Android 13+ phone. (b) Test it on your phone now, today (3 Dec), before real data starts, and set Notch up again after. (c) Don't test the restricted step; rely on the copy covering both cases. | (b) if today works, else (a) |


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
