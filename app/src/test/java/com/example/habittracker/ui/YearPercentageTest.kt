package com.example.habittracker.ui

import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Goal
import com.example.habittracker.domain.GoalChoice
import com.example.habittracker.domain.GoalTarget
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.Outcome
import com.example.habittracker.domain.Ranking
import com.example.habittracker.domain.TrackerData
import com.example.habittracker.domain.Year
import com.example.habittracker.domain.YearProgress
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 013: the last month's figure beside the name, its TalkBack sentence, the one-line readout, and Month's rows. */
class YearPercentageTest {
    private val dec19 = LocalDate.of(2026, 12, 19)
    private val dec = YearMonth.of(2026, 12)
    private fun month(m: Int) = YearMonth.of(2026, m)
    private val english = Ranking.names(Locale.ENGLISH)

    /** [days] ticked in [month] for [id], from the 1st. */
    private fun ticks(id: String, month: YearMonth, days: Int) = (1..days).map { Completion(month.atDay(it), id) }

    private fun card(data: TrackerData, id: String, today: LocalDate = dec19): YearProgress =
        InsightsViewModel.insights(data, today, InsightsView.Year, english).year.single { it.habit.id == id }.year

    /** Quran from March: 80 % of each month to October, all of November, December 18 of 18. */
    private val quran = TrackerData(
        habits = listOf(Habit("q", "Quran")),
        links = mapOf(month(3) to listOf("q")),
        completions = ((3..10).flatMap { m -> ticks("q", month(m), Math.round(month(m).lengthOfMonth() * 0.8).toInt()) } +
            ticks("q", month(11), 30) + ticks("q", dec, 18)).toSet(),
    )

    /** Walk from October: 28 of 31 (90 %), 18 of 30 (60 %), December 8 of 18 (44 %). */
    private val walk = TrackerData(
        habits = listOf(Habit("w", "Walk")),
        links = mapOf(month(10) to listOf("w")),
        completions = (ticks("w", month(10), 28) + ticks("w", month(11), 18) + ticks("w", dec, 8)).toSet(),
    )

    /** Meditate, last tracked in October, 28 of 31 days (90 %). */
    private val meditate = TrackerData(
        habits = listOf(Habit("m", "Meditate")),
        links = mapOf(month(9) to listOf("m"), month(11) to emptyList()),
        completions = (ticks("m", month(9), 30) + ticks("m", month(10), 28)).toSet(),
    )

    private fun sentence(year: YearProgress, title: String) = yearSentence(
        title, year,
        none = "%1\$s. Not tracked in the last 12 months.",
        now = "%1\$s. %2\$s so far, %3\$d of %4\$d days, %5\$d percent.",
        month = "%1\$s. %2\$s, %3\$d of %4\$d days, %5\$d percent.",
        from = "%1\$s. %2\$s so far. Percentage from %3\$s.",
        monthName = { it.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH) },
        fromDay = { "${it.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} 3" },
    )

    @Test fun `013 AC1 - Quran at 80 percent to October, 100 in November and December so far shows 100, December's point`() {
        val year = card(quran, "q")
        assertTrue(year.months.mapNotNull { it.percentage }.take(8).all { it in 80..81 }) // 24 of 30, 25 of 31
        assertEquals(listOf(100, 100), year.months.mapNotNull { it.percentage }.takeLast(2))
        assertEquals(100, year.percentage)
        assertEquals(year.current.percentage, year.percentage)
        assertNull("this month's figure names no month (R14)", year.figureMonth())
    }

    @Test fun `013 AC2 - Walk at 90, 60 and December 8 of 18 shows 44 percent`() {
        val year = card(walk, "w")
        assertEquals(listOf(90, 60, 44), year.months.mapNotNull { it.percentage })
        assertEquals(44, year.percentage)
    }

    @Test fun `013 AC3 and R14 - Meditate last tracked in October shows Oct 90 percent, October's point`() {
        val year = card(meditate, "m")
        assertEquals(month(10), year.figure!!.month)
        assertEquals(90, year.percentage)
        assertEquals(year.months.single { it.month == month(10) }.percentage, year.percentage)
        assertEquals(month(10), year.figureMonth())
    }

    @Test fun `013 AC4 - ticking today changes nothing until midnight, and December 20 counts the 19th`() {
        val ticked = walk.copy(completions = walk.completions + Completion(dec19, "w"))
        assertEquals(44, card(ticked, "w").percentage)
        val dec20 = LocalDate.of(2026, 12, 20)
        assertEquals(42, card(walk, "w", dec20).percentage) // 8 of 19
        assertEquals(47, card(ticked, "w", dec20).percentage) // 9 of 19
    }

    @Test fun `013 AC5 - on December 2 a habit tracked this month shows a dash and Percentage from Dec 3`() {
        val dec2 = LocalDate.of(2026, 12, 2)
        val year = card(walk.copy(completions = ticks("w", month(11), 30).toSet()), "w", dec2)
        assertEquals(100, year.months.single { it.month == month(11) }.percentage)
        assertEquals(dec, year.figure!!.month)
        assertNull(year.percentage)
        assertNull(year.figureMonth())
        assertEquals("Walk. December so far. Percentage from Dec 3.", sentence(year, "Walk"))
    }

    @Test fun `013 AC6 - over made-up years the card shows its last month's figure, the label of its last point`() {
        val random = Random(13)
        repeat(5_000) { n ->
            val today = LocalDate.of(2026, 12, 1 + random.nextInt(31))
            val months = (0..14).map { YearMonth.from(today).minusMonths(it.toLong()) }
            val links = months.filter { random.nextInt(3) == 0 }
                .associateWith { if (random.nextInt(4) == 0) emptyList() else listOf("h") }
            val share = random.nextInt(11)
            val ticks = months.flatMap { m -> (1..m.lengthOfMonth()).filter { random.nextInt(10) < share }.map { Completion(m.atDay(it), "h") } }
            val year = Year.of(TrackerData(habits = listOf(Habit("h", "H")), links = links, completions = ticks.toSet()), "h", today)
            val last = year.months.lastOrNull { it.tracked }
            assertEquals("year $n", last?.percentage, year.percentage)
            // Its point is the last one drawn, unless this month has none yet (the 1st and 2nd): then the card has none.
            year.percentage?.let { assertEquals("year $n", year.months.last { p -> p.percentage != null }.percentage, it) }
        }
    }

    @Test fun `013 AC7 - cards at 100 and 44 percent come in that order, each showing the figure it was sorted by`() {
        val data = TrackerData(
            habits = walk.habits + quran.habits,
            links = mapOf(month(3) to listOf("q"), month(10) to listOf("q", "w")),
            completions = quran.completions + walk.completions,
        )
        val cards = InsightsViewModel.insights(data, dec19, InsightsView.Year, english).year
        assertEquals(listOf("Quran", "Walk"), cards.map { it.habit.name })
        assertEquals(listOf(100, 44), cards.map { it.year.percentage })
        assertEquals(cards.map { it.year.lastTracked!!.percentage }, cards.map { it.year.percentage })
    }

    @Test fun `013 AC8 - TalkBack names the month, December so far for Quran, October for Meditate`() {
        assertEquals("Quran. December so far, 18 of 18 days, 100 percent.", sentence(card(quran, "q"), "Quran"))
        assertEquals("Meditate. October, 28 of 31 days, 90 percent.", sentence(card(meditate, "m"), "Meditate"))
        val old = TrackerData(habits = listOf(Habit("n", "Old")), links = mapOf(YearMonth.of(2024, 1) to listOf("n"), YearMonth.of(2025, 1) to emptyList()))
        assertEquals("Old. Not tracked in the last 12 months.", sentence(Year.of(old, "n", dec19), "Old"))
    }

    @Test fun `013 AC9 - Quran with 4 rubʿ since November opens on 12 months at 100 percent, 4 rubʿ since Nov`() {
        val two = Goal("g2", GoalTarget.Words("2 rubʿ"))
        val four = Goal("g4", GoalTarget.Words("4 rubʿ"))
        val data = quran.copy(
            habits = listOf(Habit("q", "Quran", listOf(two, four))),
            links = mapOf(month(3) to listOf("q"), month(11) to listOf("q")),
            monthGoals = mapOf(month(3) to mapOf("q" to "g2"), month(11) to mapOf("q" to "g4")),
        )
        val page = (InsightsViewModel.habitChart(data, "q", dec19, InsightsView.Year) as HabitChartUiState.Ready).year!!.year
        assertEquals(100, page.percentage)
        assertEquals(four, page.goalNow)
        assertEquals(month(11), page.goalSince)
        assertEquals(card(data, "q").percentage, page.percentage)
    }

    @Test fun `013 R5 - a habit joined from two counts each day of the month once`() {
        // As 012's join left it (the join is gone since 014): one habit, each day ticked once, with the goal it got.
        val joined = TrackerData(
            habits = listOf(Habit("q", "Quran", listOf(Goal("g", GoalTarget.Words("4 rubʿ"))))),
            links = mapOf(month(11) to listOf("q")),
            monthGoals = mapOf(month(11) to mapOf("q" to "g")),
            completions = (ticks("q", month(11), 30) + ticks("q", dec, 18)).toSet(),
        )
        val year = card(joined, "q")
        assertEquals(18 to 18, year.figure!!.done to year.figure!!.finished)
        assertEquals(100, year.percentage)
    }

    @Test fun `013 AC10 - the readout is one line, Sep 80, Sep 2 rubʿ 80, Dec so far 44, Jul not tracked`() {
        val soFar = "%1\$s so far"
        val notTracked = "%1\$s not tracked"
        val sep = card(walk.copy(links = mapOf(month(9) to listOf("w"))), "w").months.single { it.month == month(9) }
            .copy(done = 24, finished = 30)
        assertEquals(Readout("Sep", null, 80), readout(sep, false, "Sep", soFar, notTracked))
        val withGoal = sep.copy(goal = Goal("g2", GoalTarget.Words("2 rubʿ")))
        assertEquals(Readout("Sep", "2 rubʿ", 80), readout(withGoal, false, "Sep", soFar, notTracked))
        val year = card(walk, "w")
        assertEquals(Readout("Dec so far", null, 44), readout(year.current, true, "Dec", soFar, notTracked))
        val july = year.months.single { it.month == month(7) }
        assertEquals(Readout("Jul not tracked", null, null), readout(july, false, "Jul", soFar, notTracked))
        // The app's strings say the same, with no days (R6, the TL's decision of 2026-12-20).
        val xml = File("src/main/res/values/strings.xml").readText()
        assertTrue(xml.contains("<string name=\"insights_month_not_tracked\">$notTracked</string>"))
        assertTrue(xml.contains("<string name=\"insights_month_now\">$soFar</string>"))
    }

    @Test fun `013 R11 - the readout sits in a band above the 100 percent line that grows with the font`() {
        val chart = File("src/main/java/com/example/habittracker/ui/InsightsYearChart.kt").readText()
        // The band's sizes are YearGeometry.band's since 014 R29 (tested in ChangesAndFixesTest).
        assertTrue(chart.contains("val band = YearGeometry.band(pillHeight, labelBand)"))
        assertTrue(chart.contains("val top = band.toPx()"))
        assertTrue("100 % and the goal labels give way while touching", chart.contains("if (reading == null) drawText(ceilingText,"))
    }

    @Test fun `013 AC12 - Month draws no line between weeks, and keeps the line under the header`() {
        val month = File("src/main/java/com/example/habittracker/ui/MonthScreen.kt").readText()
        assertFalse(month.contains("DayOfWeek.MONDAY"))
        assertFalse(month.contains("weekLine"))
        assertTrue(month.contains("HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)"))
    }
}
