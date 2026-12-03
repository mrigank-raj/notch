# Notch stats screen: design spec (final)

Source of truth for the stats screen. Designed in Claude Design:
https://claude.ai/artifact/R5LDtqkqfifA5izD5Pwv1s

Reference files in this folder (design references, not code to ship):
- `Stats4.dc.html`: the main screen ("Stats, lighter + streak + danger hour"). Final.
- `Stats.dc.html`: use only its 2nd and 3rd phones for the "Notch is off" and "before your data starts" states. Its main screen is superseded.

All existing M6 logic stays (timer, DATA_STARTS, E72, E73, 16-hour waking day, 30-day month).

---

## Layout principles

- Black background, no cards. Sections separated by 1dp #1E1E1E dividers and ~64dp of vertical space.
- Each section has one small grey uppercase label, one headline, and at most one visual. Nothing new is added to a section without something else making room.
- White text, #8A8A8A secondary, #5E5E5E tertiary, red #FF453A / #FF6B60. No blue.

## Sections, top to bottom

### Header
"Notch" (bold, left), today's date (grey, right).

### 1. Today
- The pill's animated eyes, large (~168×92dp), in today's mood. Reuse the pill's eye drawing and animations.
- **Mood line** (19sp, weight 800, centred, two balanced lines) and under it a small grey comparison: "{now} now · {then} by this time yesterday". See "Mood line rules".
- Big count: "{count}" at ~88sp weight 900, then "/ {limit}" in grey. Red when over the limit.
- Thin progress bar (white; red and full when over).
- "reels today · {min} min watched".
- **Streak box** (#111 background, ~20dp corners): left "{n} days" (26sp, weight 900) over "under {limit} in a row"; right, 7 dots for the last 7 days with day letters under them.
  - White dot: finished day under that day's limit. Red dot: over. Dashed outline: Notch was off. Ring: today (unfinished).
  - Today only counts once it ends. Days Notch was off neither count nor break the streak.
  - Broken streak: "0 days" with "Streak's gone. Tomorrow's a clean slate."
  - Uses each day's own limit (store the limit per day if it isn't already).

### 2. If you keep this up
- Label "IF YOU KEEP THIS UP".
- "{X} hours" (~64sp, weight 900), "every year" under it.
- "That's {Y} full days, from wake-up to bedtime, spent on reels."
- In red: "In 10 years: {Z} months of your life. Gone scrolling through someone else's life."
- Small grey: "Based on your average of {N} min a day. A "day" here means 16 waking hours."
- Locked state (fewer than 3 qualifying days): "Your yearly total shows up after 3 days." with 3 segments filling one per day and "{n} of 3 days".

### 3. This week
- Label "THIS WEEK" (or "LAST 30 DAYS"), with "7 days / 30 days" pills on the right.
- **Week-over-week headline**: down-arrow icon + "{p}% fewer reels" / "a day than last week" (or up-arrow + "{p}% more reels"). Compares average reels per day with data, this 7 days vs the previous 7. Hidden until there are 2 weeks of data.
- "Reels / Time" pills.
- Selected-day line: "Mon 30 Nov · 52 reels · 2 over" (or "· Notch was off").
- One bar chart: light bars, red when over the limit, dashed outline for days Notch was off, a thin dashed red limit line in Reels mode only. Non-selected bars dimmed. Tap a bar to select it. In 30-day view label every 5th day.
- Quiet legend: "Red: over your limit · Dashed: Notch was off".

### 4. When and where
- Label "WHEN AND WHERE".
- Headline naming the busiest 2-hour window: "Most of it happens between {start} and {end}." Based on the last 7 days of hourly counts.
- 24-hour strip: one segment per hour, brightness by reel count; the danger window in red. Labels "12 am · 6 am · 12 pm · 6 pm · 11 pm".
- App rows (plain text, no bars): "{App}" left, "{reels} reels · {time}" right. Range follows the week section's toggle.
- Needs **hour-by-hour counts** stored per day (new). Only counts per hour, nothing else.

### 5. Footer
- "Daily limit: {limit}" outline button.
- Centred, small grey, two lines: "Made with ❤ by Mrigank, a recovering scroller." / "Now go outside." The heart is drawn small and red, not an emoji.

## Mood line rules

Compare today's count so far with yesterday's count at the same time of day (needs the hourly counts).

| Situation | When | Lines (rotate) |
|---|---|---|
| Better | 10%+ fewer than this time yesterday | "Fewer than yesterday. Who are you?" · "Down from yesterday. Don't let it go to your head." · "Beating yesterday. I'm almost impressed." |
| Same | within 10% | "Exactly yesterday's pace. Groundbreaking." · "Copy-paste of yesterday." · "Same as yesterday. Riveting stuff." |
| Worse | 10%+ more | "Ahead of yesterday. Not a race you want to win." · "Yesterday-you is judging you." · "Worse than yesterday. Bold strategy." |
| Over limit | count > today's limit | "{count}. You said {limit}." · "{count}. Sure, one more." · "{count}. The limit was a suggestion, apparently." (red, eyes in the current over-limit mood) |
| No yesterday data | first day, or Notch was off yesterday | the mood's normal tap line, no comparison line |

- Pick one line per situation per day, and never show the same line two days in a row. The line stays the same for the whole day within a situation.
- Keep all lines in one strings file so more can be added later.

## Other states (from `Stats.dc.html`)

- **Notch is off**: red banner on top, "Notch is asleep" / "Reels aren't being counted right now." with a white "Wake up" button (opens Accessibility settings). Eyes closed with floating z's, "Not watching.", "Your phone turned Notch off. Tap Wake up, then switch Notch back on." Today's numbers dimmed.
- **Before data starts**: relaxed eyes, "Your stats start tomorrow." (or the date if later), "Scroll the way you normally do. Don't try to impress me.", then the locked cost card at 0 of 3 days.
