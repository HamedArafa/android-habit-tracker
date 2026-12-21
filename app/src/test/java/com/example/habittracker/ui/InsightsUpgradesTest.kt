package com.example.habittracker.ui

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.Ranking
import com.example.habittracker.domain.TrackerData
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Insights' order, its two views, and a habit's page on the view chosen (011). */
@OptIn(ExperimentalCoroutinesApi::class)
class InsightsUpgradesTest {
    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)
    private val oct = YearMonth.of(2026, 10)
    private val dec19 = dec.atDay(19)
    private val english = Ranking.names(Locale.ENGLISH)

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private class Opened(val insights: InsightsViewModel, val month: MonthViewModel, val repository: HabitRepository, val clock: MutableClock)

    private fun TestScope.open(data: TrackerData, today: LocalDate = dec19): Opened {
        val clock = MutableClock(today)
        val repository = HabitRepository(MemoryStore(data), backgroundScope)
        val insights = InsightsViewModel(repository, clock, clockPollMillis = 1_000)
        val month = MonthViewModel(repository, clock, clockPollMillis = 1_000)
        insights.uiState.launchIn(backgroundScope)
        insights.habitState.launchIn(backgroundScope)
        month.uiState.launchIn(backgroundScope)
        runCurrent()
        return Opened(insights, month, repository, clock)
    }

    private fun Opened.ready() = insights.uiState.value as InsightsUiState.Ready
    private fun Opened.cards() = ready().cards.map { it.habit.name }
    private fun Opened.yearCards() = ready().year.map { it.habit.name }
    private fun Opened.chart() = insights.habitState.value as HabitChartUiState.Ready

    /** [count] ticks in [month], from the 1st. */
    private fun ticks(id: String, month: YearMonth, count: Int) = (1..count).map { Completion(month.atDay(it), id) }

    private fun habits(vararg names: String) = names.map { Habit(it.lowercase().replace(" ", "-"), it) }

    @Test fun `011 AC1 - on December 19 the cards are best first, and the name decides a tie`() = runTest {
        val all = habits("Drink water", "Read", "Walk", "Stretch", "Journal")
        val (water, read, walk, stretch, journal) = all
        val data = TrackerData(
            habits = all,
            links = mapOf(dec to all.map { it.id }),
            // Of 18 finished days: 16 (89 %), 8 (44 %), 9 (50 %), 8 (44 %) and 3 (17 %).
            completions = (ticks(water.id, dec, 16) + ticks(read.id, dec, 8) + ticks(walk.id, dec, 9) +
                ticks(stretch.id, dec, 8) + ticks(journal.id, dec, 3)).toSet(),
        )
        val opened = open(data)
        assertEquals(listOf(89, 44, 50, 44, 17), opened.month.uiState.value.let { it as MonthUiState.Ready }.let { m -> all.map { m.completion!![it.id] } })
        assertEquals(listOf("Drink water", "Walk", "Read", "Stretch", "Journal"), opened.cards())
    }

    @Test fun `011 AC2 - ticking today on Month doesn't move a card`() = runTest {
        val (read, walk) = habits("Read", "Walk")
        val data = TrackerData(
            habits = listOf(walk, read),
            links = mapOf(dec to listOf(walk.id, read.id)),
            completions = (ticks(read.id, dec, 9) + ticks(walk.id, dec, 9)).toSet(),
        )
        val opened = open(data)
        assertEquals("a tie at 50 %, so by name", listOf("Read", "Walk"), opened.cards())
        opened.month.setCompleted(dec19, walk.id, true); runCurrent()
        assertEquals("neither the dot's number", 9, opened.ready().cards.single { it.habit.id == walk.id }.progress.total)
        assertEquals("today is left out of the percentage, so the order waits for tomorrow", listOf("Read", "Walk"), opened.cards())
        opened.clock.set(dec.atDay(20)); advanceTimeBy(1_500)
        assertEquals("overnight, Walk's tick counts", listOf("Walk", "Read"), opened.cards())
    }

    @Test fun `011 AC3 - on January 2 the cards are alphabetical`() = runTest {
        val jan = YearMonth.of(2027, 1)
        val (water, read, walk) = habits("Drink water", "Read", "Walk 30 min")
        val data = TrackerData(
            habits = listOf(walk, read, water),
            links = mapOf(jan to listOf(walk.id, read.id, water.id)),
            completions = setOf(Completion(jan.atDay(1), walk.id), Completion(jan.atDay(2), walk.id)),
        )
        val opened = open(data, jan.atDay(2))
        assertEquals(listOf("Drink water", "Read", "Walk 30 min"), opened.cards())
    }

    @Test fun `011 AC4 - Read with 8 ticks before December 19 reads 8 over 18 by its dot, and today's tick changes nothing`() = runTest {
        val (read) = habits("Read")
        val data = TrackerData(listOf(read), mapOf(dec to listOf(read.id)), (ticks(read.id, dec, 8) + Completion(dec19, read.id)).toSet())
        val p = open(data).ready().cards.single().progress
        assertEquals("the dot is on yesterday, today left out", 8 to 18, p.total to p.lastDay)
        assertEquals("the same as the percentage's", p.done to p.finished, p.total to p.lastDay)
        val (text, first) = ChartGeometry.outOf("%1\$d / %2\$d", p.total.toString(), p.lastDay.toString())
        assertEquals("8 / 18", text)
        assertEquals("the days ticked, drawn in ink", "8", text.substring(first))
    }

    @Test fun `011 AC5 - 12 months shows only the year, is kept across tabs, and the app starts on This month`() = runTest {
        val (read, walk) = habits("Read", "Walk")
        val data = TrackerData(listOf(read, walk), mapOf(nov to listOf(walk.id), dec to listOf(read.id)), ticks(read.id, dec, 5).toSet())
        val opened = open(data)
        assertEquals(InsightsView.Month, opened.ready().view)
        assertEquals(listOf("Read"), opened.cards())

        opened.insights.choose(InsightsView.Year); runCurrent()
        assertEquals(InsightsView.Year, opened.ready().view)
        assertEquals("no month cards on the year's page", emptyList<String>(), opened.cards())
        assertEquals(listOf("Read", "Walk"), opened.yearCards())

        // The Habits tab: Insights stops being watched, then comes back.
        val habits = HabitsViewModel(opened.repository, opened.clock, clockPollMillis = 1_000)
        val habitsJob = habits.uiState.launchIn(backgroundScope)
        advanceTimeBy(10_000); habitsJob.cancel()
        assertEquals(InsightsView.Year, opened.ready().view)

        // A new process: a new ViewModel, on "This month".
        val restarted = InsightsViewModel(opened.repository, opened.clock, clockPollMillis = 1_000)
        restarted.uiState.launchIn(backgroundScope); runCurrent()
        assertEquals(InsightsView.Month, (restarted.uiState.value as InsightsUiState.Ready).view)
    }

    @Test fun `011 AC6 - a habit tracked only in October has a year card, an archived one has none`() = runTest {
        val (read, meditate, yoga) = habits("Read", "Meditate", "Yoga")
        val data = TrackerData(
            habits = listOf(read, meditate, yoga),
            links = mapOf(oct to listOf(meditate.id), nov to listOf(read.id)),
            completions = (ticks(meditate.id, oct, 4) + Completion(oct.atDay(9), yoga.id)).toSet(),
        )
        val opened = open(data)
        opened.insights.choose(InsightsView.Year); runCurrent()
        assertTrue("Meditate" in opened.yearCards())
        assertFalse("archived, though ticked once", "Yoga" in opened.yearCards())
    }

    @Test fun `011 AC7 - the year's cards by last month tracked, then percentage, then name`() = runTest {
        val (walk, meditate, yoga, read) = habits("Walk", "Meditate", "Yoga", "Read")
        val data = TrackerData(
            habits = listOf(walk, meditate, yoga, read),
            links = mapOf(oct to listOf(meditate.id), nov to listOf(yoga.id), dec to listOf(walk.id, read.id)),
            completions = (ticks(walk.id, dec, 9) + ticks(read.id, dec, 9) + ticks(meditate.id, oct, 28) + ticks(yoga.id, nov, 6)).toSet(),
        )
        val opened = open(data)
        opened.insights.choose(InsightsView.Year); runCurrent()
        val year = opened.ready().year.associate { it.habit.name to it.year.lastTracked!! }
        assertEquals(mapOf("Walk" to 50, "Read" to 50, "Meditate" to 90, "Yoga" to 20), year.mapValues { it.value.percentage })
        assertEquals(listOf("Read", "Walk", "Yoga", "Meditate"), opened.yearCards())
    }

    @Test fun `011 AC8 as 013 R1 changes it - Read from March to December 19 shows December's figure, 18 of 18 days`() = runTest {
        val (read) = habits("Read")
        val march = YearMonth.of(2026, 3)
        val months = (0..7).map { march.plusMonths(it.toLong()) }
        val data = TrackerData(
            habits = listOf(read),
            links = mapOf(march to listOf(read.id)),
            completions = (months.flatMap { ticks(read.id, it, 22) } + ticks(read.id, nov, 20) + ticks(read.id, dec, 18)).toSet(),
        )
        val opened = open(data)
        opened.insights.choose(InsightsView.Year); runCurrent()
        val year = opened.ready().year.single().year
        assertEquals(10, year.trackedMonths)
        assertEquals(dec, year.figure!!.month)
        assertEquals(18 to 18, year.figure!!.done to year.figure!!.finished)
        assertEquals(100, year.percentage)
        assertEquals("January and February are before the first data: blank", listOf(true, true), year.months.take(2).map { it.beforeData })
        assertFalse(YearGeometry.showsDash(year.months[0]))
    }

    @Test fun `011 AC10 - names sort with case and accents ignored, and Arabic by its alphabet`() {
        val (alef, ba, bz) = habits("alef", "Bā", "bz")
        val data = TrackerData(listOf(bz, ba, alef), mapOf(dec to listOf(bz.id, ba.id, alef.id)))
        val cards = InsightsViewModel.insights(data, dec.atDay(2), names = english).cards
        assertTrue(cards.all { it.progress.percentage == null })
        assertEquals(listOf("alef", "Bā", "bz"), cards.map { it.habit.name })

        val arabic = habits("ماء", "رياضة", "بيت", "Read")
        val data2 = TrackerData(arabic, mapOf(dec to arabic.map { it.id }))
        for (locale in listOf(Locale.forLanguageTag("ar"), Locale.ENGLISH)) {
            val names = InsightsViewModel.insights(data2, dec.atDay(2), names = Ranking.names(locale)).cards.map { it.habit.name }
            assertEquals("ba, ra, meem in $locale", listOf("بيت", "رياضة", "ماء"), names.filter { it != "Read" })
        }
    }

    @Test fun `011 AC12 R23 - on 12 months, a habit opened from Habits shows its year with the switch`() = runTest {
        val (read, journal) = habits("Read", "Journal")
        val data = TrackerData(listOf(read, journal), mapOf(dec to listOf(read.id)), ticks(read.id, dec, 8).toSet())
        val opened = open(data)
        opened.insights.choose(InsightsView.Year); runCurrent()
        opened.insights.open(read.id); runCurrent()
        val chart = opened.chart()
        assertEquals(InsightsView.Year, chart.view)
        assertTrue(chart.showsSwitch)
        assertEquals(8, chart.year!!.year.current.done)

        opened.insights.choose(InsightsView.Month); runCurrent()
        assertNull("one view at a time", opened.chart().year)
        assertEquals(InsightsView.Month, opened.ready().view)

        opened.insights.open(journal.id); runCurrent()
        assertFalse("never tracked: no switch (010 R21)", opened.chart().showsSwitch)
    }

    @Test fun `011 edge - an empty month still reaches 12 months, and both are empty with nothing in 12 months`() = runTest {
        val (read) = habits("Read")
        val opened = open(TrackerData(listOf(read), mapOf(nov to listOf(read.id), dec to emptyList())))
        assertTrue(opened.ready().isEmpty)
        opened.insights.choose(InsightsView.Year); runCurrent()
        assertFalse(opened.ready().isEmpty)
        assertEquals(listOf("Read"), opened.yearCards())

        val none = open(TrackerData(listOf(read), mapOf(YearMonth.of(2025, 6) to listOf(read.id), YearMonth.of(2025, 7) to emptyList())))
        none.insights.choose(InsightsView.Year); runCurrent()
        assertTrue(none.ready().isEmpty)
    }

    @Test fun `011 edge - on the 1st the year moves on a month, and the new one is a dash`() = runTest {
        val (read) = habits("Read")
        val jan = YearMonth.of(2027, 1)
        val opened = open(TrackerData(listOf(read), mapOf(YearMonth.of(2026, 1) to listOf(read.id))), dec.atDay(31))
        opened.insights.choose(InsightsView.Year); runCurrent()
        assertEquals(YearMonth.of(2026, 1), opened.ready().year.single().year.months.first().month)
        opened.clock.set(jan.atDay(1)); advanceTimeBy(1_500)
        val months = opened.ready().year.single().year.months
        assertEquals((1L..12L).map { YearMonth.of(2026, 1).plusMonths(it) }, months.map { it.month })
        assertNull(months.last().percentage)
        assertTrue(YearGeometry.showsDash(months.last()))
    }

    @Test fun `011 AC14 - on December 19 the bold day label is 18, under the dot`() = runTest {
        val (read) = habits("Read")
        val opened = open(TrackerData(listOf(read), mapOf(nov to listOf(read.id)), ticks(read.id, dec, 8).toSet()))
        val p = opened.ready().cards.single().progress
        assertEquals(18, ChartGeometry.boldDay(p))
        assertEquals("the dot's day", p.lastDay, ChartGeometry.boldDay(p))
        assertNull("a past month has no bold day", ChartGeometry.boldDay(com.example.habittracker.domain.Progress.of(opened.repositoryData(), read.id, nov, dec19)))
    }

    @Test fun `011 AC15 - touching today's column reads today, which counts tomorrow, and nothing after it`() = runTest {
        val (read) = habits("Read")
        val p = open(TrackerData(listOf(read), mapOf(dec to listOf(read.id)), ticks(read.id, dec, 8).toSet())).ready().cards.single().progress
        val w = 310f
        fun at(day: Int) = (day - 0.5f) / 31 * w
        assertEquals(18, ChartGeometry.dayAt(at(18), 31, w, rtl = false, lastDay = p.lastDay, today = p.today?.dayOfMonth))
        assertEquals("today", 19, ChartGeometry.dayAt(at(19), 31, w, rtl = false, lastDay = p.lastDay, today = p.today?.dayOfMonth))
        assertNull("tomorrow", ChartGeometry.dayAt(at(20), 31, w, rtl = false, lastDay = p.lastDay, today = p.today?.dayOfMonth))
        val chart = java.io.File("src/main/java/com/example/habittracker/ui/InsightsChart.kt").readText()
        assertTrue(chart.contains("R.string.insights_readout_today") && chart.contains("R.string.insights_readout_counts_tomorrow"))
        assertTrue(chart.contains("R.string.insights_day_today_a11y"))
    }

    @Test fun `011 AC16 - on January 1 each card has a dash, Percentage from Jan 3, and says its line starts tomorrow`() = runTest {
        val jan = YearMonth.of(2027, 1)
        val (water, read) = habits("Drink water", "Read")
        val opened = open(TrackerData(listOf(water, read), mapOf(jan to listOf(water.id, read.id)), setOf(Completion(jan.atDay(1), read.id))), jan.atDay(1))
        for (card in opened.ready().cards) {
            val p = card.progress
            assertNull("—", p.percentage)
            assertEquals(jan.atDay(3), p.percentageFrom)
            assertTrue(ChartGeometry.startsTomorrow(p))
            assertEquals("no line, no dot", emptyList<Int>(), p.totals)
            assertNull("no bold day", ChartGeometry.boldDay(p))
        }
        opened.clock.set(jan.atDay(2)); advanceTimeBy(1_500)
        val read2 = opened.ready().cards.single { it.habit.id == read.id }.progress
        assertFalse(ChartGeometry.startsTomorrow(read2))
        assertEquals("on the 2nd, day 1 and 1 / 1", 1 to 1, read2.total to read2.lastDay)
    }

    @Test fun `011 AC17 - a habit last tracked 14 months ago shows a dash and an empty year on its page`() = runTest {
        val (read, journal) = habits("Read", "Journal")
        val oct2025 = YearMonth.of(2025, 10)
        val data = TrackerData(listOf(read, journal), mapOf(oct2025 to listOf(journal.id), YearMonth.of(2025, 11) to listOf(read.id)), ticks(journal.id, oct2025, 5).toSet())
        val opened = open(data)
        opened.insights.choose(InsightsView.Year); runCurrent()
        opened.insights.open(journal.id); runCurrent()
        val year = opened.chart().year!!.year
        assertEquals(0, year.trackedMonths)
        assertNull("—", year.percentage)
        assertEquals("no dashes", emptyList<Int>(), YearGeometry.dashes(year))
        val chart = java.io.File("src/main/java/com/example/habittracker/ui/InsightsYearChart.kt").readText()
        assertTrue(chart.contains("R.string.insights_year_none") && chart.contains("R.string.insights_year_none_a11y"))
    }

    @Test fun `011 AC18 - an English phone writes 44% and 100%, with no space`() {
        assertEquals("44%", formatPercent(44, Locale.ENGLISH))
        assertEquals("100%", formatPercent(100, Locale.ENGLISH))
        for (file in listOf("InsightsChart.kt", "InsightsYearChart.kt")) {
            val text = java.io.File("src/main/java/com/example/habittracker/ui/$file").readText()
            assertFalse("$file formats percentages through formatPercent", text.contains("getPercentInstance"))
        }
        assertFalse(java.io.File("src/main/res/values/strings.xml").readText().contains("insights_ceiling_100"))
    }

    private fun Opened.repositoryData() = (repository.state.value as com.example.habittracker.data.RepositoryState.Loaded).data
}
