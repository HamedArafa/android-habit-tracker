package com.example.habittracker.ui

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.Progress
import com.example.habittracker.domain.TrackerData
import java.time.LocalDate
import java.time.YearMonth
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

/** Insights and a habit's own chart (010). */
@OptIn(ExperimentalCoroutinesApi::class)
class InsightsTest {
    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)
    private val dec19 = dec.atDay(19)
    private val water = Habit("water", "Drink water")
    private val read = Habit("read", "Read")
    private val walk = Habit("walk", "Walk 30 min")
    private val yoga = Habit("yoga", "Yoga")
    private val journal = Habit("journal", "Journal")

    /** December tracks Drink water, Read and Walk; Walk alone was last tracked in November; Yoga is archived... */
    private val data = TrackerData(
        habits = listOf(water, read, walk, yoga, journal),
        links = mapOf(nov to listOf("walk", "yoga"), dec to listOf("water", "read")),
        completions = (listOf(1, 2, 3, 5, 6, 7, 8, 9).map { Completion(dec.atDay(it), "read") } +
            (1..30).filter { it % 5 != 0 }.map { Completion(nov.atDay(it), "walk") }).toSet(),
    )

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private class Opened(val insights: InsightsViewModel, val month: MonthViewModel, val habits: MonthHabitsViewModel, val clock: MutableClock)

    private fun TestScope.open(data: TrackerData, today: LocalDate = dec19): Opened {
        val clock = MutableClock(today)
        val repository = HabitRepository(MemoryStore(data), backgroundScope)
        val insights = InsightsViewModel(repository, clock, clockPollMillis = 1_000)
        val month = MonthViewModel(repository, clock, clockPollMillis = 1_000)
        val habits = MonthHabitsViewModel(repository, month.shownMonth, month.unlocked, clock, clockPollMillis = 1_000)
        insights.uiState.launchIn(backgroundScope)
        insights.habitState.launchIn(backgroundScope)
        month.uiState.launchIn(backgroundScope)
        habits.uiState.launchIn(backgroundScope)
        runCurrent()
        return Opened(insights, month, habits, clock)
    }

    private fun Opened.ready() = insights.uiState.value as InsightsUiState.Ready
    private fun Opened.cards() = ready().cards.map { it.habit.id }
    private fun Opened.card(id: String) = ready().cards.single { it.habit.id == id }.progress
    private fun Opened.chart() = insights.habitState.value as HabitChartUiState.Ready
    private fun Opened.monthReady() = month.uiState.value as MonthUiState.Ready

    @Test fun `010 AC3 011 R8 - a card per habit December tracks, best first, which a move on Month doesn't change`() = runTest {
        val three = data.copy(links = data.links + (dec to listOf("water", "read", "walk")))
        val opened = open(three)
        assertEquals("Read 44 %, then the two at 0 % by name", listOf("read", "water", "walk"), opened.cards())
        assertEquals(null, opened.month.moveHabit("walk", 0)); runCurrent()
        assertEquals(listOf("read", "water", "walk"), opened.cards())
        assertFalse("not tracked in December, no card", "journal" in opened.cards())
    }

    @Test fun `010 AC6 - Insights and Month show the same percentage, on every day of the month, none on the 1st and 2nd`() = runTest {
        val ticks = TrackerData(
            habits = listOf(water, read),
            links = mapOf(dec to listOf("water", "read")),
            completions = (listOf(1, 2, 4, 7, 8, 11, 15, 16, 20, 29).map { Completion(dec.atDay(it), "read") } +
                (1..31 step 3).map { Completion(dec.atDay(it), "water") }).toSet(),
        )
        val opened = open(ticks, dec.atDay(1))
        for (day in 1..31) {
            opened.clock.set(dec.atDay(day)); advanceTimeBy(1_500)
            for (id in listOf("water", "read")) {
                assertEquals("December $day, $id", opened.monthReady().completion?.get(id), opened.card(id).percentage)
            }
            assertEquals(day >= 3, opened.monthReady().completion != null)
        }
    }

    @Test fun `010 AC8 - on the 3rd, a habit ticked on the 1st only is 50 percent, on Month too`() = runTest {
        val opened = open(data.copy(completions = setOf(Completion(dec.atDay(1), "read"))), dec.atDay(3))
        assertEquals(50, opened.card("read").percentage)
        assertEquals(50, opened.monthReady().completion!!["read"])
        assertEquals(dec.atDay(3), opened.monthReady().percentageFrom)
    }

    @Test fun `010 AC7 - a month with no habits has no cards, and Add habits opens the current month's habits`() = runTest {
        val opened = open(data.copy(links = data.links + (dec to emptyList())))
        assertEquals(emptyList<String>(), opened.cards())
        opened.month.previousMonth(); runCurrent()
        opened.month.showCurrentMonth(); runCurrent()
        assertEquals(dec, (opened.habits.uiState.value as MonthHabitsUiState.Ready).month)
    }

    @Test fun `010 AC9 - changing an older day's tick changes the line from that day on`() = runTest {
        val opened = open(data)
        val before = opened.card("read").totals
        opened.month.unlock(); opened.month.setCompleted(dec.atDay(4), "read", true); runCurrent()
        val after = opened.card("read").totals
        assertEquals(before.take(3), after.take(3))
        assertEquals(before.drop(3).map { it + 1 }, after.drop(3))
    }

    @Test fun `010 R22 011 R10 - an older day's tick moves both the card and the habit's page at once, today's waits for midnight`() = runTest {
        val opened = open(data)
        opened.insights.open("read"); runCurrent()
        opened.month.setCompleted(dec19, "read", true); runCurrent()
        assertEquals(8, opened.card("read").total)
        opened.month.setCompleted(dec.atDay(18), "read", true); runCurrent()
        assertEquals(9, opened.card("read").total)
        assertEquals(opened.card("read"), opened.chart().card!!.progress)
    }

    @Test fun `010 AC11 - Read's page shows December, the same card as on Insights`() = runTest {
        val opened = open(data)
        opened.insights.open("read"); runCurrent()
        val chart = opened.chart()
        assertEquals(read, chart.habit)
        assertFalse(chart.isPast)
        val p = chart.card!!.progress
        assertEquals(opened.card("read"), p)
        assertEquals(8 to 18, p.done to p.finished)
        assertEquals(44, p.percentage)
    }

    @Test fun `010 AC12 - Walk, last tracked in November, shows November whole, with no today, over 30 days`() = runTest {
        val opened = open(data)
        opened.insights.open("walk"); runCurrent()
        val chart = opened.chart()
        assertTrue(chart.isPast)
        val p = chart.card!!.progress
        assertEquals(nov, p.month)
        assertNull("no gold dot", p.today)
        assertEquals(30, p.totals.size)
        assertEquals(24 to 30, p.done to p.finished)
        assertEquals(80, p.percentage)
    }

    @Test fun `010 AC13 - an archived habit's page opens like any other`() = runTest {
        val opened = open(data.copy(links = mapOf(nov to listOf("yoga"), dec to listOf("water", "read"))))
        opened.insights.open("yoga"); runCurrent()
        assertEquals(nov, opened.chart().card!!.progress.month)
    }

    @Test fun `010 AC14 - a habit never tracked has nothing to draw`() = runTest {
        val opened = open(data)
        opened.insights.open("journal"); runCurrent()
        assertEquals(journal, opened.chart().habit)
        assertNull(opened.chart().card)
    }

    @Test fun `010 edge - a habit renamed keeps its chart, under its new name`() = runTest {
        val opened = open(data.copy(habits = data.habits.map { if (it.id == "read") it.copy(name = "Read a book") else it }))
        opened.insights.open("read"); runCurrent()
        assertEquals("Read a book", opened.chart().habit.name)
        assertEquals(44, opened.chart().card!!.progress.percentage)
    }

    @Test fun `010 edge - a habit deleted while its page is open closes the page`() = runTest {
        val opened = open(data)
        opened.insights.open("journal"); runCurrent()
        assertTrue("never ticked, so it can be deleted", opened.habits.deleteHabit("journal") != null)
        runCurrent()
        assertEquals(HabitChartUiState.Gone, opened.insights.habitState.value)
    }

    @Test fun `010 edge - at midnight on the 1st, Insights moves to the new month and a page to the month just ended`() = runTest {
        val opened = open(data.copy(links = data.links + (YearMonth.of(2027, 1) to listOf("water"))), dec.atDay(31))
        opened.insights.open("read"); runCurrent()
        assertEquals(dec, opened.chart().card!!.progress.month)
        opened.clock.set(LocalDate.of(2027, 1, 1)); advanceTimeBy(1_500)
        assertEquals(YearMonth.of(2027, 1), opened.ready().month)
        assertEquals(listOf("water"), opened.cards())
        assertNull(opened.card("water").percentage)
        assertTrue(opened.chart().isPast)
        assertEquals(dec, opened.chart().card!!.progress.month)
        assertEquals(31, opened.chart().card!!.progress.totals.size)
    }

    @Test fun `010 R1 - the card's numbers are the domain's, from the same code as Month's`() {
        val p = Progress.of(data, "read", dec, dec19)
        assertEquals(InsightsViewModel.insights(data, dec19).cards.single { it.habit.id == "read" }.progress, p)
    }
}
