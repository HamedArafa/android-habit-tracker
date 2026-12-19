package com.example.habittracker.ui

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** From the first launch to the first checkmark, which all happens on Month (006 R10). */
@OptIn(ExperimentalCoroutinesApi::class)
class NewUserFlowTest {
    private val dec15 = LocalDate.of(2026, 12, 15)
    private val dec = YearMonth.of(2026, 12)

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    /** The two view models behind the Month screen, wired as in MainActivity. */
    private fun TestScope.monthScreen(store: MemoryStore): Pair<MonthViewModel, MonthHabitsViewModel> {
        val repository = HabitRepository(store, backgroundScope)
        val ids = listOf("water", "read").iterator()
        val month = MonthViewModel(repository, MutableClock(dec15), clockPollMillis = 1_000)
        val habits = MonthHabitsViewModel(repository, month.shownMonth, month.unlocked, MutableClock(dec15), ids::next, clockPollMillis = 1_000)
        month.uiState.launchIn(backgroundScope)
        habits.uiState.launchIn(backgroundScope)
        runCurrent()
        return month to habits
    }

    private fun MonthViewModel.ready() = uiState.value as MonthUiState.Ready

    @Test fun `006 AC14 - a new user creates habits on Month and ticks today`() = runTest {
        val (month, habits) = monthScreen(MemoryStore(TrackerData()))
        assertEquals(dec, month.ready().month)
        assertTrue(month.ready().hasNoHabits)

        assertTrue(habits.createHabit("Water") is CreateResult.Created); runCurrent()
        assertFalse(month.ready().hasNoHabits)
        assertTrue(habits.createHabit("Read") is CreateResult.Created); runCurrent() // the sheet is still open

        assertEquals(dec, month.ready().month)
        assertEquals(listOf("Water", "Read"), month.ready().habits.map { it.name })
        month.setCompleted(dec15, "water", true); runCurrent()
        assertEquals(setOf("water"), month.ready().days.single { it.isToday }.completed)
    }

    @Test fun `006 R10 - the first habit can also be created for a past month while older days are unlocked`() = runTest {
        val store = MemoryStore(TrackerData())
        val (month, habits) = monthScreen(store)
        month.previousMonth(); month.unlock(); runCurrent()
        assertTrue(month.ready().hasNoHabits)
        assertEquals(dec.minusMonths(1), (habits.uiState.value as MonthHabitsUiState.Ready).month) // the sheet's title
        habits.createHabit("Water"); runCurrent()
        assertEquals(listOf("Water"), month.ready().habits.map { it.name })
        assertEquals(emptyList<String>(), store.data.linkedIds(dec))
    }
}
