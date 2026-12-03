# Notch Open Questions

Product questions are for you, and I don't resolve them. Engineering questions are decided by me and logged in `DECISIONS.md`.

## Open (product)

Stats redesign (P69, `docs/design/STATS_DESIGN_SPEC.md`). Each has my recommended default; I'll build with it unless you say otherwise.

| # | Question | Options | Recommended |
|---|---|---|---|
| OQ-33 | "Most of it happens between {start} and {end}." A 2-hour window rarely holds most of the day's reels (in the design's own sample it's about 28%), so "most" would usually be false (L24). Also: what to show when the last 7 days have no reels? | (a) Keep the line only when the window really holds over half, else another line. (b) Always say "Your busiest hours: {start} to {end}." (c) Keep as written. No data: hide the headline and show the empty strip. | (b), and hide the headline with no data |
| OQ-34 | "{then} by this time yesterday" with hour-by-hour counts: the current hour is partly done, so yesterday's matching figure has to be estimated inside that hour. | (a) Hourly counts; count yesterday's current hour in proportion to the minutes passed (off by at most part of one hour). (b) Store quarter-hour counts instead (still counts only, 96 numbers a day); the strip adds them up into hours; the estimate shrinks to at most 15 minutes. (c) Compare whole hours only (yesterday up to the start of this hour). | (b) |
| OQ-35 | P16 says projections built on 3–6 days show "Based on N days". The new footnote, "Based on your average of {N} min a day. …", drops it. | (a) Drop it. (b) Add "over {N} days" for 3–6 days: "Based on your average of 20 min a day over 4 days." | (b) |
| OQ-36 | Week-over-week headline details. "2 weeks of data" = ? Does "this week" include today (partly done)? Which comparison shows in the 30-day view? What if the change rounds to 0%? | Defaults: at least 3 days with data in each 7-day window; ended days only (today excluded, as with projections); the same 7-vs-7 headline in both views; 0% shows "About the same as last week" with no arrow. | The defaults |
| OQ-37 | Streak edge cases. Day 1 (no finished day yet): "0 days" + "Streak's gone…" would be wrong. Which limit goes in "under {limit} in a row" when limits vary? Days before DATA_STARTS in the 7 dots? | Defaults: day 1 shows "0 days" / "under {limit} in a row"; subtitle uses today's limit; days before DATA_STARTS draw like "Notch was off" (dashed, no effect on the streak), as in E73. | The defaults |
| OQ-38 | The limit can change during a day (lowering applies now, today-only raise). Which value is "that day's limit" for the streak and the red bars? | (a) The limit in force when the day ended (a today-only raise counts). (b) The lowest limit set that day. | (a) |
| OQ-39 | Reels chart: the dashed red limit line when limits differ between days. | (a) One line at today's limit; each bar is red against its own day's limit. (b) A short line segment per bar at that day's limit. | (a) |
| OQ-40 | What else shows in the two special states? Before data starts: the reference shows only the header, eyes, text and the locked cost section. Notch off: only Today is dimmed in the reference. | Defaults: before data starts also shows the footer ("Daily limit" button and credits) so the limit can still be set; Notch off shows the rest of the screen normally, with only Today dimmed. | The defaults |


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
