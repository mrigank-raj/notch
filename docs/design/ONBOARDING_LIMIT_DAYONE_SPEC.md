# Notch: onboarding, daily limit screen and day-one stats (final)

Designed in Claude Design: https://claude.ai/artifact/R5LDtqkqfifA5izD5Pwv1s
Reference files in this folder (design references, not code to ship):
- `Onboarding.dc.html`: onboarding screens plus the "asked later" cards
- `Limit.dc.html`: the daily limit screen and the raise-today flow
- `Stats5.dc.html`: the stats screen on day one

This replaces the M8 onboarding built earlier (6 steps, 4 asks).

---

## Visual style (onboarding and limit screens)

- Black background, white text, greys #A8A8A8 / #8A8A8A / #6A6A6A, red #FF453A / #FF6B60.
- Left-aligned and type-led. Headlines in **Bricolage Grotesque** (weight 800, tight letter-spacing, ~46sp, two short lines). Body text in Inter / system sans, ~17sp, grey.
- Top bar: lowercase "notch" wordmark on the left, "1/3" style step count on the right (onboarding only).
- The pill's eyes **peek in from the right edge** of the screen (partly off-screen, ~190dp wide), near the top, looking at the content. Mood changes per screen.
- Main action: a big label (24sp, weight 800) on the left with an optional small grey line under it, and a 64dp white circle with a black arrow on the right. The whole row is the button. No full-width pill buttons.
- Secondary actions: plain underlined text.
- Number pickers: a big number (~96sp) with a **ruler** under it (tick marks, centre marker, the range values at each end). Drag or tap left/right to change in steps of 5.
- Notes and warnings: italic grey asides starting with "*". No warning boxes or icons.

## Onboarding: 3 screens, 1 permission

The only permission asked during onboarding is accessibility. The daily limit defaults to **100**.

**1/3 · The hook** (eyes: Side-eye)
- "Quick question."
- "How many reels and shorts do you think you watched yesterday?"
- Ruler, 0 to 500, starts at 30. A reaction next to the number: ≤10 "bold.", ≤40 "we will see.", ≤100 "honest. respect.", above "oh no."
- Action: **Lock it in** / "I'll tell you the real number tomorrow."
- Stores one number: the guess. Nothing else.

**2/3 · The one ask** (visual: a small tilted mock of the pill on a reel, top right)
- "Let me watch with you."
- "To spot each new reel I need Android's accessibility access. I only look at Instagram, YouTube and Chrome. Nothing leaves your phone."
- "* Android will warn you that I can see your screen. Sounds scary, it's normal for apps like me."
- Action: **Turn me on** / "Takes about 20 seconds." Opens Accessibility settings.
- Moves on by itself once Notch is on.

**2/3 · Only if Android blocked it** (eyes: Eye-roll)
- Shown only when the user returns from settings and Notch still isn't on.
- "Android blocked me."
- "It does that to apps from outside the Play Store. Two taps fix it."
- 1 "Open App info, tap ⋮ at the top right, then Allow restricted settings." 2 "Come back and try again."
- Action: **Open App info**. Underlined text: "Try again" (back to screen 2's settings link).

**3/3 · The magic moment** (eyes: looking around)
- "Now open any reel."
- "I'll pop up at the top of your screen. That's how you'll know it worked."
- "Instagram Reels / YouTube Shorts / Reels in Chrome" as large grey text.
- Spinner: "Waiting for your first reel". Underlined: "I don't see it" (help: check Notch is on, open settings).
- Moves on by itself when the pill first shows.

**Done** (eyes: Side-eye)
- "There you are."
- "I'll count every reel from now on. Tap me anytime to see today."
- Rows with hairlines: "Daily limit — 100 reels — Change" (opens the limit screen) and "Tomorrow — Your guess (N) vs reality".
- Action: **See my stats**.

## Asked later (cards on the stats screen, not in onboarding)

Same card style: black card, small eyes, bold title, grey line, "Action →".
- **Battery** — "Keep me awake" / "Your phone put me to sleep last night. One tap stops that." / Fix it →. Only shown after Android actually stopped Notch (heartbeat gap or service found off). Opens the battery-exemption dialog (OQ-42 b).
- **Notifications** — "Want a heads-up?" / "If an app update ever confuses me, I can tell you once." / Allow →. From day 2, dismissible; never asked again once answered.
- **The guess reveal** — day 2 only: "Yesterday: {n} reels." / "You guessed {g}. Off by {d}." (or "Spot on." if within 5). Dismissible.

## Daily limit screen

Default every-day limit for new users: **100**.

**Your daily limit** (eyes: Side-eye, back arrow + wordmark at the top)
- "Your daily limit."
- Big number with "reels a day", ruler 5 to 500.
- Live line under the ruler: unchanged "That is your current limit." (grey); lower "Applies right now. Proud of you." (white); higher "Starts tomorrow. Today stays {current}." (red).
- Action: **Save**.
- Bottom, after a hairline: "Need more today?" / "Costs 30 seconds and a little dignity." with underlined "Raise today".

**Raise today: wait** (eyes: Really?)
- "Really?"
- "Sit with it for 30 seconds. If you still want more after that, I'll let you."
- Countdown ring with the seconds in the middle. Leaving the screen restarts it.
- Action disabled while waiting: **Wait {n}s** / "Leave this screen and the timer starts over."

**Raise today: say it** (eyes: Eye-roll)
- "Fine. Say it."
- Text field on a plain white underline, label "Type: I want more reels today" (case and punctuation ignored).
- "Just for today" with − {n} + (default current + 10).
- Action: **Raise to {n}** / "Back to {limit} at midnight."

All existing limit rules stay (P-decisions on lowering, raising from tomorrow, the 30 s wait, the phrase).

## Stats screen on day one

Same screen as STATS_DESIGN_SPEC.md. Nothing is locked; each section uses whatever data exists and switches over by itself.

- **Cost section, fewer than 3 days of data**: label "IF EVERY DAY WAS LIKE TODAY". Hours = today's minutes so far × 365 / 60, then the same full-days and 10-years lines. Note: "Based on today so far: {m} min. Even if you stop now, that's the minimum. It gets sharper every day." Shown once today has 10+ reels; before that: "Watch a few reels and I'll do the maths." From 3 qualifying days it switches to the average and the label "IF YOU KEEP THIS UP" (replaces the locked 0-of-3 state).
- **Mood line**: no yesterday data → the mood's normal line.
- **Streak**: "0 days" / "Stay under {limit} today and it starts tonight."
- **Chart**: days without data are dashed and labelled "no data yet" (not "Notch was off" when they're before the user's first day).
- **Week-over-week**: until it's available: "Your week fills in day by day. From next week, I'll tell you if you're doing better."
- **When and where**: on day one, "Your busiest hours so far today: {start} to {end}, {p}% of today's reels." From day 2, the normal 7-day wording.
- **Apps**: today's split.
