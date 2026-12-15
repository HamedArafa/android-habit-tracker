package com.example.habittracker.ui

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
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

/** From the first launch to the first checkmark, on the view models of both tabs (005 R2, R11). */
@OptIn(ExperimentalCoroutinesApi::class)
class NewUserFlowTest {
    private val dec15 = LocalDate.of(2026, 12, 15)

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test fun `005 AC3 AC17 - a new user creates habits, lands on this month and ticks today`() = runTest {
        val repository = HabitRepository(MemoryStore(TrackerData()), backgroundScope)
        val ids = listOf("water", "read").iterator()
        val habits = HabitsViewModel(repository, MutableClock(dec15), idGenerator = ids::next, clockPollMillis = 1_000)
        val month = MonthViewModel(repository, MutableClock(dec15), clockPollMillis = 1_000)
        habits.uiState.launchIn(backgroundScope)
        month.uiState.launchIn(backgroundScope)
        runCurrent()
        fun monthState() = month.uiState.value as MonthUiState.Ready
        assertTrue(monthState().libraryIsEmpty)
        month.previousMonth(); runCurrent() // Month was left on November

        habits.createHabit("Water", track = true)
        habits.createHabit("Read", track = true)
        runCurrent()
        assertTrue(habits.opensMonthAfterCreating(hadNoHabits = true))
        month.showCurrentMonth(); runCurrent() // what MainActivity does then

        assertEquals(YearMonth.of(2026, 12), monthState().month)
        assertEquals(listOf("Water", "Read"), monthState().habits.map { it.name })
        assertFalse((habits.uiState.value as HabitsUiState.Ready).monthIsEmpty)
        month.setCompleted(dec15, "water", true); runCurrent()
        assertEquals(setOf("water"), monthState().todayDone)
    }
}
