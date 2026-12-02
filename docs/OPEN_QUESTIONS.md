# Notch Open Questions

Product questions are for you, and I don't resolve them. Engineering questions are decided by me and logged in `DECISIONS.md`.

## Open (product)

| # | Question | Why it matters | Blocks |
|---|---|---|---|
| OQ-30 | **Position conflict.** Spec §3 places the pill "top-centre, 3dp from the top of the screen", which is the status bar. P51 (today) moved it into the content area, ~17% down, and your message says position is unchanged. I'll keep **P51 (17% down)** unless you say otherwise. | They put the pill in different places. | M5b step a |
| OQ-31 | **`{min}` needs time tracking, which isn't built yet.** The peek details and the limit-crossed card show "about {min} min", which must be real tracked watch time (spec: never estimate from the count). Time tracking is M6. Options: (a) pull time tracking (the session timer + seconds in DayStore, L22/P4) into M5b before step c; (b) ship steps c and d without the minutes until M6; (c) hide only the minutes part of those lines until M6. | Steps c and d can't show real minutes otherwise. | M5b steps c, d |
| OQ-32 | **Touch trade-off at the P51 position.** The spec's trade-off assumed a status-bar pill (notifications). In the content area: (1) a swipe that starts on the pill won't move the reel, and a tap on it won't pause the video; (2) the pill's window needs a small transparent margin (~8-10dp) so the pop, shake, tilt and red glow aren't clipped, and that margin will also catch touches. Android has no public way to make only part of an overlay window touchable. Accept? | Small dead zone in the middle-top of the video. | M5b step c |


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
