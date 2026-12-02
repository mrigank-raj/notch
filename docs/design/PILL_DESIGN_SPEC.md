# Notch pill: design spec (v2, "sassy eyes")

Source of truth for how the pill looks and moves. Designed in Claude Design:
https://claude.ai/artifact/R5LDtqkqfifA5izD5Pwv1s
(artboards "Notch, animated" and "Tap to peek" are the final ones; the others are rejected explorations).

Reference markup with the exact SVG geometry and CSS keyframes is in this folder:
- `Cartoon.dc.html`: the 5 moods, animated
- `Peek.dc.html`: tap-to-peek and limit-crossed cards

These files are design references, not code to ship. Rebuild them natively on Android.

---

## 1. What changed from the current build

| Before | Now |
|---|---|
| Pill shows ▶ + count | Pill shows two animated cartoon eyes + count. No ▶. |
| Green / yellow / red colour states | 5 moods shown by the eyes. Everything is black and white, except Angry, which glows red. |
| Expanded nudge "Limit crossed. {count} reels today" | New limit-crossed card: "{count}. You said {limit}." / "Wow. About {min} min today." |
| All touches pass through the pill | The pill is now tappable (tap to peek). Touches outside the pill still pass through. |

Everything else (counting, limits, friction, daily reset, position at top-centre) is unchanged.

## 2. Moods and when they show

`pct = today's count / today's limit`

| Mood | When | Feeling |
|---|---|---|
| Unbothered | pct < 50% | lazy, relaxed |
| Side-eye | 50% ≤ pct < 75% | suspicious, it's noticed |
| Really? | 75% ≤ pct ≤ 100% | disbelief |
| Eye-roll | 100% < pct ≤ 125% | done with you |
| Angry | pct > 125% | furious |

The mood changes the moment a counted reel crosses a threshold. Thresholds live in config.

## 3. Collapsed pill (real size)

- Black (#000) rounded pill, height 40dp, corner radius 20dp, top-centre, 3dp from the top of the screen.
- Padding: 12dp left, 16dp right. Gap between eyes and number: 10dp.
- Eyes block: 66 × 36dp, drawn from the 80 × 44 viewBox below.
- Count: white, 18sp, weight 900, tabular numbers.

### Eye geometry (viewBox 0 0 80 44)

- Eye whites: ellipses at (24, 25) and (56, 25), radii 13 × 15, white.
- Pupils: circle r 7.5, black, centred at (24, 26) and (56, 26). Shine: white circle r 2.4 at (+3, −3) from each pupil centre. Pupils move as one group with their shine.
- Eyelids: black rectangles x 8–40 (left) and 40–72 (right), y 9, height 32, clipped to each eye ellipse. A lid's "closedness" is scaleY from its top edge: 0 = fully open, 1 = fully closed.
- Brows: white stroked curves, width 4, round caps. Left: M13 7 Q24 1 35 6. Right: M45 6 Q56 1 67 7. Brows rotate around their own centre.

## 4. Animations per mood

Units below are viewBox units (multiply by 66/80 for dp at real size). All loops repeat forever while the mood is active.

**Unbothered**
- Pupils drift: 6s ease-in-out. 0% (0,0) → 25–45% (−5,+1) → 65–85% (+4,−1) → 100% (0,0).
- Lids: resting scaleY 0.22. Lazy double blink every 5s: 88% close (1), 91% open, 94% close, 97% open.
- Whole island breathes: scale 1 → 1.04 → 1, 3s.

**Side-eye**
- Pupils parked at the corner (+6.5, +1); at 66% glance back to centre, then at 88% dart back with overshoot (+8.5) and settle. 4.5s loop.
- Lids: resting 0.45, a quick suspicious squint to 0.8 at 53%.
- Right brow arches: up 5 units and rotate −12° from 25% to 70%.
- Island tilts −3° in sync with the brow.

**Really?**
- Left eye squints: lid 0.55 ↔ 0.72, 2.4s. Right eye wide open (lid 0.05).
- Left brow lowered: down 3, rotate +10°.
- Right brow springs up with a bounce: −10 and −16° at 8%, settles at −8/−13° until 42%, drops back by 52%. 2.4s.
- Island double take: scale 1 → 1.09 → 0.96 → 1 in the first 20% of each 2.4s loop.

**Eye-roll**
- Pupils roll: (0,0) → (−8,0) → (−6,−8) → (2,−11) → (7,−7) → hold up at (1,−11) from 65–85% → back. 3.2s.
- Lids: 0.3, dropping to 0.44 while the eyes are rolled up.
- Brows sink 3 units while rolled up.
- Island slumps: down 3 and squash (scaleX 1.04, scaleY 0.92) while rolled up.

**Angry**
- Pupils shrink to 72% and tremble ±1 unit, 0.22s loop.
- Lids slanted toward the nose: left rotate +16°, right −16°, both at scaleY 0.5.
- Brows in a V: left down 4 + rotate 22°, right down 4 + rotate −22°, throbbing to 6 / 28° every 1.2s.
- Island shakes (±5, ±4) between 70–90% of a 2s loop.
- Island glows red: a 4dp #FF3B30 ring pulsing 0 → 90% opacity → 0 every 1.2s.

**On every counted reel (all moods):** the existing pop (scale 1.15, 200ms) stays.

## 5. Tap to peek

- Tapping the pill expands it for **1.5s**, then it collapses back.
- Expand animation: springs open from the pill, 380ms, slight overshoot (scale 0.4/0.5 → 1.04 → 1, origin top-centre).
- Expanded card: black, corner radius 24dp, about 300dp wide (fit to screen width with 12dp margins), padding 12dp × 14dp.
  - Row 1: the same animated eyes (60 × 33dp), same mood, then the mood line (white, 15sp, weight 900).
  - Row 2: details line (#A8A8A8, 12sp, weight 600).
  - Row 3: progress bar, 4dp tall, track #2A2A2A, fill = min(pct, 100%). Fill is white; red #FF453A in Angry.
- Tapping again while open restarts the 1.5s.

| Mood | Mood line | Details line |
|---|---|---|
| Unbothered | "{count}. Cute." | "{count} of {limit} today · about {min} min" |
| Side-eye | "{count}. I see you." | "{count} of {limit} today · about {min} min" |
| Really? | "{count} of {limit}. Really?" | "{left} left · about {min} min today" |
| Eye-roll | "{count}. Sure, one more." | "{over} over · about {min} min today" |
| Angry | "{count}. Put. It. Down." | "{over} over · about {min} min today" |

`{min}` is today's real tracked watch time in minutes, rounded. Never estimate it from the count.

## 6. Limit crossed

- On the counted reel that first takes the count past today's limit, the card opens by itself for **4s**, with one 300ms vibration.
- Same card layout as the peek, with a 2dp white border, eyes doing the Eye-roll animation.
- Line 1: "{count}. You said {limit}." Line 2: "Wow. About {min} min today." Progress bar full, white.
- Same one-nudge-per-limit rules as before (P-decisions on the nudge stay).

## 7. Touch behaviour

- The pill's own bounds (collapsed or expanded) receive taps. Everything outside still passes through to the app underneath.
- Known trade-off: swiping down to open notifications starting exactly on the pill won't work. Starting anywhere else works.

## 8. Accessibility

- Content description on the pill: "Notch: {count} reels today. Tap to see details."
- Respect the system "Remove animations" setting: show each mood as a static pose (its resting lid, brow and pupil positions) with no looping motion.
