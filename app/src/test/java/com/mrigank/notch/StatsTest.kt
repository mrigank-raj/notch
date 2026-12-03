package com.mrigank.notch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class StatsTest {
    private val today = LocalDate.parse("2026-12-20")
    private fun day(back: Int) = today.minusDays(back.toLong()).toString()
    private fun yt(back: Int, seconds: Int, count: Int = 10) = DayRow(day(back), Surface.YOUTUBE, count, seconds)
    private fun stats(rows: List<DayRow>, activeBack: List<Int>, starts: String = "2026-12-04") =
        Stats(rows, activeBack.map(::day).toSet(), today, starts)

    // --- projections (P23, E21, E22, P78): full days only, a partial first day is left out ---
    /** Data starts on the earliest listed day, and Notch was already running the day before: every listed day is full. */
    private fun full(rows: List<DayRow>, activeBack: List<Int>) =
        Stats(rows, (activeBack + (activeBack.max() + 1)).map(::day).toSet(), today, day(activeBack.max()))

    @Test fun `2 hours a day gives 730 hours, 46 waking days, 15_2 waking months`() {
        val p = full((1..7).map { yt(it, 7200) }, (1..7).toList()).projection()!!
        assertEquals("730 hours", p.hours)
        assertEquals("That's 46 full days, from wake-up to bedtime, spent on reels.", p.fullDaysLine)
        assertEquals("In 10 years: 15.2 months of your life. Gone scrolling through someone else's life.", p.tenYearLine)
        assertEquals("Based on your average of 120 min a day. A \"day\" here means 16 waking hours.", p.basedOn)
    }

    @Test fun `the average starts after one full day and today never counts`() {
        assertNull(full(listOf(yt(0, 7200)), listOf(0)).projection())
        val p = full(listOf(yt(1, 3600), yt(0, 99999)), listOf(0, 1)).projection()!!
        assertEquals(1, p.days); assertEquals(1.0, p.hoursPerDay, 1e-9)
        assertEquals("Based on your average of 60 min a day over 1 day. A \"day\" here means 16 waking hours.", p.basedOn)
    }

    @Test fun `a partial install day is left out of the average`() {
        // installed 3 days back (the day before had no heartbeat): only days 2 and 1 are full
        val s = stats(listOf(yt(3, 100), yt(2, 3600), yt(1, 7200)), listOf(1, 2, 3))
        val p = s.projection()!!
        assertEquals(2, p.days); assertEquals(1.5, p.hoursPerDay, 1e-9)
        assertNull(stats(listOf(yt(1, 100)), listOf(0, 1)).projection()) // only the partial install day has ended
    }

    @Test fun `up to 7 full days, zero days count, days without a heartbeat are left out`() {
        val p = full((1..7).map { yt(it, 3600) } + yt(8, 36000), (1..8).toList()).projection()!!
        assertEquals(7, p.days); assertEquals(1.0, p.hoursPerDay, 1e-9)
        assertEquals(7200 / 3600.0 / 3, full(listOf(yt(1, 7200)), listOf(1, 2, 3)).projection()!!.hoursPerDay, 1e-9)
        assertEquals(3, full(listOf(yt(1, 7200), yt(3, 7200), yt(5, 7200)), listOf(1, 3, 5)).projection()!!.days)
    }

    @Test fun `day one floor needs 10 reels today and says it is a floor`() {
        assertNull(stats(listOf(yt(0, 600, 9)), listOf(0)).todayFloor())
        val f = stats(listOf(yt(0, 1440, 40)), listOf(0)).todayFloor()!!
        assertEquals("146 hours", f.hours)
        assertEquals("Based on today so far: 24 min. Even if you stop now, that's the minimum. It gets sharper every day.", f.basedOn)
    }

    // --- data starts (P65) ---
    @Test fun `rows and heartbeat days before data starts are ignored`() {
        val starts = day(2) // only days 2 and 1 are on or after it (day 2 is full: Notch ran on day 3)
        val s = stats((1..10).map { yt(it, 7200) }, (1..10).toList(), starts)
        assertEquals(2, s.projection()!!.days) // P78: averages from the first full day, no 3-day lock
        assertEquals(20, s.split(today.minusDays(29)).getValue(Surface.YOUTUBE).count)
        val t = s.trend(7)
        assertEquals(listOf(null, null, null, null, 10, 10, null), t.map { it.count }) // today: no heartbeat, no rows
    }

    @Test fun `before data starts nothing has started`() {
        assertEquals(false, Stats(emptyList(), emptySet(), LocalDate.parse("2026-12-03"), "2026-12-04").started)
        assertEquals(true, Stats(emptyList(), emptySet(), LocalDate.parse("2026-12-04"), "2026-12-04").started)
    }

    // --- trend and split (P15, P18, E73) ---
    @Test fun `trend shows 0 for a heartbeat day with no reels and a gap for a day without one`() {
        val t = stats(listOf(yt(0, 600, 5)), listOf(0, 2)).trend(3)
        assertEquals(listOf(today.minusDays(2), today.minusDays(1), today), t.map { it.date })
        assertEquals(listOf(0, null, 5), t.map { it.count })
        assertEquals(listOf(0, null, 600), t.map { it.seconds })
    }

    @Test fun `split sums each app over the range`() {
        val rows = listOf(yt(0, 60, 3), yt(1, 120, 4), yt(9, 999, 99), DayRow(day(0), Surface.CHROME, 2, 30))
        val s = stats(rows, listOf(0, 1, 9)).split(today.minusDays(6))
        assertEquals(AppTotal(7, 180), s[Surface.YOUTUBE])
        assertEquals(AppTotal(2, 30), s[Surface.CHROME])
        assertEquals(AppTotal(0, 0), s[Surface.INSTAGRAM])
    }

    @Test fun `durations round to whole minutes`() {
        assertEquals("0 min", formatDuration(29))
        assertEquals("1 min", formatDuration(30))
        assertEquals("59 min", formatDuration(3569))
        assertEquals("1 h 5 min", formatDuration(3900))
    }

    // --- session timer (L22, P4, E9) ---
    private val credited = mutableMapOf<String, Int>()
    private val timer = SessionTimer(120_000L, ZoneOffset.UTC) { d, s, secs ->
        assertEquals(Surface.YOUTUBE, s); credited.merge(d, secs, Int::plus)
    }
    private val t0 = LocalDate.parse("2026-12-10").atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + 3_600_000 // 01:00

    @Test fun `timer counts while viewing with swipes`() {
        timer.viewing(Surface.YOUTUBE, t0); timer.swipe(t0 + 30_000); timer.swipe(t0 + 60_000); timer.stop(t0 + 65_500)
        assertEquals(65, credited["2026-12-10"])
    }

    @Test fun `no swipe for 2 minutes pauses the timer and those 2 minutes count`() {
        timer.viewing(Surface.YOUTUBE, t0); timer.stop(t0 + 300_000)
        assertEquals(120, credited["2026-12-10"])
    }

    @Test fun `a swipe after an idle pause resumes from the swipe`() {
        timer.viewing(Surface.YOUTUBE, t0)
        timer.swipe(t0 + 200_000)                // paused at 120 s, resumes at 200 s
        timer.viewing(Surface.YOUTUBE, t0 + 210_000) // pill updates while running change nothing
        timer.stop(t0 + 230_000)
        assertEquals(150, credited["2026-12-10"])
    }

    @Test fun `screen off stops, screen on starts again`() {
        timer.viewing(Surface.YOUTUBE, t0); timer.stop(t0 + 10_000)
        timer.viewing(Surface.YOUTUBE, t0 + 60_000); timer.stop(t0 + 70_000)
        assertEquals(20, credited["2026-12-10"])
    }

    @Test fun `repeated flushes keep sub-second remainders`() {
        timer.viewing(Surface.YOUTUBE, t0)
        for (i in 1..20) timer.flush(t0 + i * 500L) // 20 x 0.5 s
        assertEquals(10, credited["2026-12-10"])
    }

    @Test fun `a session across midnight is split across the two days`() {
        val nearMidnight = t0 + 23 * 3_600_000L - 30_000 // 23:59:30
        timer.viewing(Surface.YOUTUBE, nearMidnight); timer.swipe(nearMidnight + 60_000); timer.stop(nearMidnight + 75_000)
        assertEquals(30, credited["2026-12-10"])
        assertEquals(45, credited["2026-12-11"])
    }

    // --- redesign (P69, P70) ---
    @Test fun `chart days carry their own limit and over flag`() {
        val rows = listOf(yt(1, 60, 52), yt(0, 60, 40))
        val t = Stats(rows, setOf(day(1), day(0), day(2)), today, "2026-12-04", mapOf(day(1) to 50, day(2) to 30), todayLimit = 45).trend(3)
        assertEquals(listOf(30, 50, 45), t.map { it.limit })
        assertEquals(listOf(false, true, false), t.map { it.over })
    }

    @Test fun `days before the first day are no data yet, later days without a heartbeat are off`() {
        val t = stats(emptyList(), listOf(0, 2), day(4)).trend(4)
        assertEquals(listOf(true, false, false, false), t.map { it.beforeStart }) // day 3 before the first day; day 1 off
        assertEquals(listOf(null, 0, null, 0), t.map { it.count })
    }

    @Test fun `day one wording for the streak and busiest hours`() {
        val s = stats(listOf(yt(0, 60, 3)), listOf(0))
        assertEquals("Stay under 100 today and it starts tonight.", s.streak().sub)
        assertEquals(true, s.firstDataDay)
    }

    @Test fun `guess reveal after the first full day, spot on within 5`() {
        val partial = stats(listOf(yt(2, 60, 5), yt(1, 60, 47)), listOf(0, 1, 2)) // installed 2 days back
        val r = partial.guessReveal(30)!!
        assertEquals(today.minusDays(1), r.day)
        assertEquals("Your first full day: 47 reels.", r.title); assertEquals("You guessed 30. Off by 17.", r.line)
        assertEquals("You guessed 44. Spot on.", partial.guessReveal(44)!!.line)
        assertNull(stats(listOf(yt(1, 60, 5)), listOf(0, 1)).guessReveal(30)) // first full day is today, not over
        assertNull(partial.guessReveal(null))
    }

    @Test fun `battery card after a whole day without a heartbeat`() {
        assertEquals(true, stats(emptyList(), listOf(0, 1, 3)).batteryGap())
        assertEquals(false, stats(emptyList(), listOf(0, 1, 2, 3)).batteryGap())
    }

    @Test fun `asked-later cards keep their order and show at most two`() {
        assertEquals(listOf(AskCard.BATTERY, AskCard.GUESS), askedLaterCards(true, true, true))
        assertEquals(listOf(AskCard.GUESS, AskCard.NOTIFY), askedLaterCards(false, true, true))
        assertEquals(listOf(AskCard.NOTIFY), askedLaterCards(false, false, true))
    }

    @Test fun `singular hour and day`() {
        val p = Projection(7, 1.0 / 365)
        assertEquals("1 hour", p.hours)
        assertEquals("That's 0 full days, from wake-up to bedtime, spent on reels.", p.fullDaysLine)
    }

    // --- step b: quarter hours, busiest hours, mood line (P70) ---
    private fun quarters(vararg pairs: Pair<Int, Int>) = IntArray(96).also { q -> pairs.forEach { (i, n) -> q[i] += n } }

    @Test fun `busiest window can wrap past midnight and reports its share`() {
        val qs = mapOf(day(0) to quarters(23 * 4 to 5, 0 to 3, 40 to 2), day(1) to quarters(23 * 4 + 1 to 5, 2 to 5))
        val b = Stats(emptyList(), setOf(day(0), day(1)), today, "2026-12-04", quarters = qs).busiest()
        assertEquals(23, b.start)
        assertEquals(90, b.share) // 18 of 20
        assertEquals("Your busiest hours: 11 pm to 1 am, 90% of your reels.", b.headline)
    }

    @Test fun `busiest uses the last 7 days only, earliest start wins a tie, none without reels`() {
        val qs = mapOf(day(7) to quarters(0 to 50), day(3) to quarters(8 * 4 to 4, 20 * 4 to 4))
        val b = Stats(emptyList(), setOf(day(10)), today, "2026-12-04", quarters = qs).busiest()
        assertEquals(7, b.start) // 7-9 am and 8-10 am both hold the 8 am reels; 7 comes first
        assertNull(Stats(emptyList(), emptySet(), today, "2026-12-04").busiest().headline)
    }

    @Test fun `by this time yesterday counts whole quarters plus the current one in proportion`() {
        val qs = mapOf(day(1) to quarters(0 to 10, 56 to 6, 57 to 100))
        val s = Stats(emptyList(), setOf(day(1)), today, "2026-12-04", quarters = qs)
        assertEquals(10, s.byThisTimeYesterday(java.time.LocalTime.of(14, 0)))
        assertEquals(13, s.byThisTimeYesterday(java.time.LocalTime.of(14, 7, 30))) // 10 + 6 x half
        assertEquals(116, s.byThisTimeYesterday(java.time.LocalTime.of(23, 59)))
    }

    @Test fun `no yesterday data when Notch was off or before data starts`() {
        assertNull(Stats(emptyList(), setOf(day(0)), today, "2026-12-04").byThisTimeYesterday(java.time.LocalTime.NOON))
        assertNull(Stats(emptyList(), setOf(day(1)), today, day(0)).byThisTimeYesterday(java.time.LocalTime.NOON))
        assertEquals(0, Stats(emptyList(), setOf(day(1)), today, "2026-12-04").byThisTimeYesterday(java.time.LocalTime.NOON))
    }

    @Test fun `mood situations follow the 10 percent rule, over the limit wins`() {
        assertEquals(MoodSituation.BETTER, moodSituation(33, 50, 41))
        assertEquals(MoodSituation.BETTER, moodSituation(9, 50, 10))   // exactly 10% fewer
        assertEquals(MoodSituation.SAME, moodSituation(33, 50, 31))
        assertEquals(MoodSituation.WORSE, moodSituation(11, 50, 10))   // exactly 10% more
        assertEquals(MoodSituation.WORSE, moodSituation(6, 50, 0))     // 5+ today vs 0 (P71)
        assertEquals(MoodSituation.WORSE, moodSituation(33, 50, 22))
        assertEquals(MoodSituation.OVER, moodSituation(51, 50, 38))
        assertEquals(MoodSituation.OVER, moodSituation(51, 50, null))
        assertEquals(MoodSituation.NO_COMPARISON, moodSituation(33, 50, null))
    }

    @Test fun `line of the day never repeats on consecutive days and holds all day`() {
        val start = LocalDate.parse("2026-12-04").toEpochDay()
        for (d in start until start + 60) {
            assertTrue(lineOfDay(d, 3) != lineOfDay(d + 1, 3))
            assertTrue(lineOfDay(d, 2) != lineOfDay(d + 1, 2))
        }
        assertEquals(0, lineOfDay(start, 1))
    }

    @Test fun `hour labels`() {
        assertEquals(listOf("12 am", "1 am", "11 am", "12 pm", "1 pm", "11 pm"), listOf(0, 1, 11, 12, 13, 23).map(::hourLabel))
    }

    // --- P71: no comparison under 5 reels ---
    @Test fun `no comparison while both today and yesterday-by-now are under 5 reels`() {
        assertEquals(MoodSituation.NO_COMPARISON, moodSituation(3, 50, 4))
        assertEquals(MoodSituation.NO_COMPARISON, moodSituation(0, 50, 0))
        assertEquals(MoodSituation.NO_COMPARISON, moodSituation(4, 50, 0))
        assertEquals(MoodSituation.WORSE, moodSituation(5, 50, 0))       // today reached 5
        assertEquals(MoodSituation.BETTER, moodSituation(1, 50, 5))      // yesterday-by-now reached 5
        assertEquals(MoodSituation.SAME, moodSituation(5, 50, 5))
        assertEquals(5, LimitRules.COMPARE_MIN_REELS)
    }

    // --- step c: streak and week-over-week ---
    private fun counts(vararg byBack: Pair<Int, Int>) = byBack.map { (b, n) -> yt(b, 60, n) }

    @Test fun `streak counts finished days under their own limit, off days neither count nor break`() {
        // back 1: 40/50 ok, 2: off, 3: 30 vs its limit 30 ok (equal is not over), 4: 60/50 over
        val s = Stats(counts(1 to 40, 3 to 30, 4 to 60, 0 to 99), setOf(day(0), day(1), day(3), day(4)), today, "2026-12-04",
            mapOf(day(1) to 50, day(3) to 30, day(4) to 50), todayLimit = 50).streak()
        assertEquals(2, s.days); assertEquals(false, s.broken)
        assertEquals("2 days", s.headline); assertEquals("under 50 in a row", s.sub)
        assertEquals(listOf(StreakDot.OFF, StreakDot.OFF, StreakDot.OVER, StreakDot.UNDER, StreakDot.OFF, StreakDot.UNDER, StreakDot.TODAY),
            s.dots.map { it.second })
    }

    @Test fun `yesterday over the limit breaks the streak`() {
        val s = Stats(counts(1 to 51, 2 to 10), setOf(day(1), day(2)), today, "2026-12-04", todayLimit = 50).streak()
        assertEquals(0, s.days); assertEquals(true, s.broken)
        assertEquals("0 days", s.headline); assertEquals("Streak's gone. Tomorrow's a clean slate.", s.sub)
    }

    @Test fun `day 1 is a streak of 0 that isn't broken, and today never counts`() {
        val s = Stats(counts(0 to 99), setOf(day(0)), today, today.toString(), todayLimit = 50).streak()
        assertEquals(0, s.days); assertEquals(false, s.broken)
        assertEquals(List(6) { StreakDot.OFF } + StreakDot.TODAY, s.dots.map { it.second })
        assertEquals("1 day", Stats(counts(1 to 1), setOf(day(1)), today, "2026-12-04").streak().headline)
    }

    @Test fun `streak stops at data starts`() {
        assertEquals(1, Stats(counts(1 to 1, 2 to 1, 3 to 1), setOf(day(1), day(2), day(3)), today, day(1)).streak().days)
    }

    @Test fun `week over week compares reels per day with data, ended days only`() {
        val thisWeek = (1..7).map { it to 40 }; val lastWeek = (8..14).map { it to 50 }
        val active = (1..14).map(::day).toSet() + day(0)
        val w = Stats(counts(*(thisWeek + lastWeek + (0 to 500)).toTypedArray()), active, today, "2026-11-01").weekOverWeek()!!
        assertEquals(20, w.percent); assertEquals(true, w.fewer)
        assertEquals("20% fewer reels", w.headline); assertEquals("a day than last week", w.sub)
        val up = Stats(counts(*(thisWeek.map { it.first to 60 } + lastWeek).toTypedArray()), active, today, "2026-11-01").weekOverWeek()!!
        assertEquals("20% more reels", up.headline)
    }

    @Test fun `week over week ignores off days, needs 3 data days per week, and says same at 0 percent`() {
        // this week: only 3 data days (off days excluded from the average), last week 3 data days
        val w = Stats(counts(1 to 30, 2 to 30, 3 to 30, 8 to 30, 9 to 30, 10 to 31), (listOf(1, 2, 3, 8, 9, 10)).map(::day).toSet(), today, "2026-11-01").weekOverWeek()!!
        assertEquals(1, w.percent)
        val same = Stats(counts(1 to 100, 2 to 100, 3 to 100, 8 to 100, 9 to 100, 10 to 100), (listOf(1, 2, 3, 8, 9, 10)).map(::day).toSet(), today, "2026-11-01").weekOverWeek()!!
        assertEquals("About the same as last week", same.headline); assertNull(same.sub)
        assertNull(Stats(counts(1 to 30, 2 to 30, 8 to 30, 9 to 30, 10 to 30), (listOf(1, 2, 8, 9, 10)).map(::day).toSet(), today, "2026-11-01").weekOverWeek())
        assertNull(Stats(counts(1 to 30, 2 to 30, 3 to 30), (listOf(1, 2, 3, 8, 9, 10)).map(::day).toSet(), today, "2026-11-01").weekOverWeek()) // last week all 0
    }
}
