# Notch Open Questions

These are product questions for you. I have not resolved them. Each one notes where it blocks.

| # | Question | Why it matters | Blocks |
|---|---|---|---|
| OQ-1 | **Does the first reel count?** When you open Reels you land on reel #1 without swiping. The problem statement says "counts every reel you swipe through"; context.md says "count every swipe that lands on a different reel". Is reel #1 = 0 or 1? | Changes every count by +1 per viewer open. Many short visits from DMs add up. | M2 |
| OQ-2 | Default daily limit, and the allowed range (min/max)? | Onboarding needs a starting value. | M4, M8 |
| OQ-3 | Is the limit measured in reels (not minutes)? context.md implies reels, since the colours follow the count. | Confirms the unit. | M4 |
| OQ-4 | At exactly the limit (count == limit), is the pill yellow or red? "Red once the limit is passed" suggests red only at limit + 1. Does the nudge fire at count == limit or at limit + 1? | Off-by-one in colours and nudge. | M4 |
| OQ-5 | Exact raise-limit phrase. Case-sensitive? Must punctuation match? Does the 30s wait restart if you leave the screen? Does a raise last only today, or permanently? | Friction behaviour. | M4 |
| OQ-6 | Nudge: how many seconds expanded, the exact message text, and the vibration length? | Wording is a product call. | M4 |
| OQ-7 | Pill count: total across all surfaces, or only the current surface? | Same counter or split. | M3 |
| OQ-8 | If you lower the limit below today's count, does the nudge fire? If you raise the limit after crossing it and then cross the new one, is there a second nudge? | Defines "one-time". | M4 |
| OQ-9 | Scrolling across midnight: should the pill jump to 0 mid-session, and is the nudge reset for the new day? (Planned default: yes to both.) | Edge case. | M2, M4 |
| OQ-10 | Daily trend: how many days are shown (7, 30, all)? Count only, or time too? | Stats layout. | M5 |
| OQ-11 | Idle pause: if you watch one long reel without swiping for 3 minutes, are the first 2 minutes counted, or are they discarded once the pause triggers? | Time accuracy vs. not counting a phone left on the table. | M5 |
| OQ-12 | Projections with fewer than 7 days of data: average the days available, hide the projection, or show it with a "based on N days" note? | Honest numbers on day 1. | M5 |
| OQ-13 | Long-range framing: exact wording, which horizon (10 years only?), and whether it shows when the numbers are small? | Copy is a product call. | M5 |
| OQ-14 | Per-surface split: shown on the stats screen, or stored only? | Stats layout. | M5 |
| OQ-15 | How long is data kept? Forever, or trimmed after N days? Is there a "reset all data" option? (Not in context.md, so not planned.) | Storage and privacy. | M5 |
| OQ-16 | Onboarding: skip "restricted settings" on Android < 13 and when it is already allowed? Show "battery optimisation" on all phones or only certain OEMs? | Fewer pointless steps. | M8 |
| OQ-17 | How do you open the hidden debug screen after M8? (Options: long-press the app title, tap the version 7 times, or a separate launcher icon.) | Needed for the upkeep workflow. | M8 |
| OQ-18 | Broken-detection alert: what is "scrolling a lot" (N swipes?), what is "a few minutes", and where does the flag appear? If detection is broken the pill may not show at all, so it can't live on the pill alone. A notification? | Without thresholds and a location it can't be built. | M7 |
| OQ-19 | Chrome: does `instagram.com/reel/<id>` (singular, used for shared single reels) count, or only `/reels/`? Does `m.youtube.com/shorts/` count? | URL scope. | M6 |
| OQ-20 | Notification shade or quick settings pulled down over Reels: hide the pill or keep it? Picture-in-picture / split screen? | Pill show/hide edge cases. | M3 |
| OQ-21 | Wording of the accessibility service description shown in Android settings. Current placeholder: "Notch counts the reels and shorts you watch, to show you a live count. Nothing leaves your phone." | Users see it when enabling the service. | M8 (placeholder until then) |
| OQ-22 | Possible conflict: problemstatement.txt puts the "Instagram PWA" out of scope. In Chrome, an installed Instagram PWA may run under Chrome or a separate WebAPK package. Confirm: only instagram.com in a normal Chrome tab counts? | Scope edge. | M6 |
