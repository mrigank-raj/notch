# Notch Open Questions

Product questions are for you, and I don't resolve them. Engineering questions are decided by me and logged in `DECISIONS.md`.

## Open (product)

| # | Question | Why it matters | Blocks |
|---|---|---|---|
| OQ-27 | **Service stops after a force-stop.** If Android or a battery manager force-stops Notch, counting stops and stays off, even after reopening Notch, until the accessibility toggle is switched off and on again. Should the app warn when the service is off? For example a banner on the home screen, or a notification (needs notification permission, P21). Today only the debug screen shows "Service: OFF". | Silent undercounting. The M7 broken-detection alert can't catch it, because it runs inside the stopped service. | M7/M8 |
| OQ-28 | **Instagram's new layout on your account:** no Reels tab, and reels play full-screen **inline in the home feed** instead of the Reels viewer. Under L13 those don't count, so Instagram-app counts may read 0 while you're actually watching reels. Should inline feed reels count in this layout? If yes, I'd investigate how to tell them apart from normal posts. | Could make the Instagram app count meaningless for you. Chrome + Instagram (your primary surface) is unaffected. | M2 Instagram on-phone check |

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
