# Notch Open Questions

Product questions are for you, and I don't resolve them. Engineering questions are decided by me and logged in `DECISIONS.md`.

## Open (product)

| # | Question | Why it matters | Blocks |
|---|---|---|---|
| OQ-2 | Default daily limit, and the allowed range (min/max)? | Onboarding needs a starting value. | M4, M8 |
| OQ-5 | Raise-limit phrase: exact text? Case-sensitive? Must punctuation match? Does the 30s wait restart if you leave the screen? Does a raise last only today, or permanently? | Friction behaviour. | M4 |
| OQ-6 | Nudge: how many seconds expanded, the exact message text, and the vibration length? | Wording and feel. | M4 |
| OQ-8 | Lowering the limit below today's count: does the nudge fire? Raising the limit after crossing it, then crossing the new one: is there a second nudge? | Defines "one-time". | M4 |
| OQ-10 | Daily trend: how many days are shown (7, 30, all)? Count only, or time too? | Stats layout. | M5 |
| OQ-12 | Projections with fewer than 7 days of data: average the days available, hide the projection, or show it with a "based on N days" note? | Honest numbers on day 1. | M5 |
| OQ-13 | Long-range framing: exact wording, which horizon (10 years only?), and whether it shows when the numbers are small? | Copy. | M5 |
| OQ-14 | Per-surface split: shown on the stats screen, or stored only? | Stats layout. | M5 |
| OQ-20 | Notification shade or quick settings pulled down while in Reels: keep the pill or hide it? Split screen: show the pill while Reels is one of the two panes? | What the user sees. Not "leaving" in the L14 sense, so it isn't covered. | M3 |
| OQ-21 | Wording of the accessibility service description shown in Android settings. Placeholder: "Notch counts the reels and shorts you watch, to show you a live count. Nothing leaves your phone." | Users read it when enabling the service. | M8 |
| OQ-23 | **New (from the OQ-18 answer):** on Android 13+, notifications need a runtime permission prompt. When should we ask: during onboarding (adds a step to the locked 6-step flow), or the first time the alert would fire (in that case that first alert shows only as the banner)? | Without the permission, the daily notification never shows. | M7, M8 |

## Closed

| # | Question | Answer | Decided by | Date |
|---|---|---|---|---|
| OQ-1 | Does the first reel count? | Yes. Landing on reel #1 = 1. | Product | 2026-12-02 |
| OQ-3 | Is the limit measured in reels? | Yes, implied by the OQ-4 answer ("count == N"). | Engineering (from OQ-4) | 2026-12-02 |
| OQ-4 | Yellow or red at the limit? | Limit N means N is allowed. Count == N is yellow; N+1 is red and fires the nudge. | Product | 2026-12-02 |
| OQ-7 | Pill count total or per surface? | Total across all surfaces for today. | Product | 2026-12-02 |
| OQ-9 | Scrolling across midnight | See DECISIONS E9. | Engineering | 2026-12-02 |
| OQ-11 | Idle time before the 2-minute pause | Counted. Keep the 2-minute rule. | Product | 2026-12-02 |
| OQ-15 | Data retention | See DECISIONS E10. | Engineering | 2026-12-02 |
| OQ-16 | Skipping onboarding steps | See DECISIONS E11. | Engineering | 2026-12-02 |
| OQ-17 | Opening the debug screen | See DECISIONS E12. | Engineering | 2026-12-02 |
| OQ-18 | Broken-detection alert | In Instagram/YouTube 5+ min, 20+ scroll events, 0 counts. Banner on the app home screen plus at most 1 notification per day. Thresholds go in DetectionConfig. | Product | 2026-12-02 |
| OQ-19 | Chrome URL scope (`/reel/`, `m.youtube.com`) | See DECISIONS E13. | Engineering | 2026-12-02 |
| OQ-22 | Instagram PWA | Out of scope. Not built. | Product | 2026-12-02 |
