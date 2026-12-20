package com.example.habittracker.ui

import com.example.habittracker.data.HabitJsonCodec
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.TrackerData
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The three screens' view models together, on one repository and wired as in MainActivity (004 R10). */
@OptIn(ExperimentalCoroutinesApi::class)
class EditPastMonthFlowTest {
    private val dec15 = LocalDate.of(2026, 12, 15)
    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)
    private val data = TrackerData(
        habits = listOf(Habit("water", "Water")),
        links = mapOf(nov to listOf("water")), // December carries it over
        completions = setOf(Completion(dec.atDay(1), "water")),
    )

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    /** Shows one screen for longer than the 5 s the others stay subscribed, as when the user is on it. */
    private inline fun <T> TestScope.onScreen(state: StateFlow<*>, visit: () -> T): T {
        val job = backgroundScope.launch { state.collect {} }
        advanceTimeBy(6_000)
        runCurrent()
        return visit().also { runCurrent(); job.cancel() }
    }

    @Test fun `006 AC1 AC8 - a habit created in an unlocked November is ticked there, and added to December with one tap`() = runTest {
        val store = MemoryStore(data)
        val repository = HabitRepository(store, backgroundScope)
        val clock = MutableClock(dec15)
        val month = MonthViewModel(repository, clock, clockPollMillis = 1_000)
        val habits = HabitsViewModel(repository, clock, clockPollMillis = 1_000)
        val monthHabits = MonthHabitsViewModel(repository, month.shownMonth, month.unlocked, clock, { "run" }, clockPollMillis = 1_000)
        fun monthState() = month.uiState.value as MonthUiState.Ready

        onScreen(month.uiState) { month.previousMonth(); month.unlock() }
        onScreen(monthHabits.uiState) {
            assertEquals(nov, (monthHabits.uiState.value as MonthHabitsUiState.Ready).month)
            assertTrue(monthHabits.createHabit("Run") is CreateResult.Created)
        }
        onScreen(month.uiState) {
            assertEquals(nov, monthState().month)
            assertTrue(monthState().isUnlocked)
            assertEquals(listOf("water", "run"), monthState().habits.map { it.id })
            month.setCompleted(nov.atDay(2), "run", true)
        }

        // What is on disk, read back the way the next start of the app does.
        val saved = HabitJsonCodec.decode(HabitJsonCodec.encode(store.data), dec)
        assertEquals(setOf("run"), saved.completedOn(nov.atDay(2)))
        assertEquals(listOf("water"), saved.linkedIds(dec))
        assertEquals(setOf("water"), saved.completedOn(dec.atDay(1)))

        // Unlocking isn't saved: a new start is on the current month with older days locked (008 R22).
        val restarted = MonthViewModel(HabitRepository(MemoryStore(saved), backgroundScope), clock, clockPollMillis = 1_000)
        onScreen(restarted.uiState) {
            val state = restarted.uiState.value as MonthUiState.Ready
            assertEquals(dec to false, state.month to state.isUnlocked)
        }

        // Habits lists it, and it is one tap away in December.
        onScreen(habits.uiState) {
            val state = habits.uiState.value as HabitsUiState.Ready
            assertEquals(HabitRow(Habit("run", "Run"), HabitStatus.LastTracked(nov), lastMonth = nov), state.rows.last())
            assertTrue(state.archived.isEmpty())
        }
        onScreen(month.uiState) { month.nextMonth() }
        onScreen(monthHabits.uiState) {
            val state = monthHabits.uiState.value as MonthHabitsUiState.Ready
            assertEquals(dec to listOf("run"), state.month to state.notTracked.map { it.habit.id })
            assertNull(monthHabits.link("run"))
        }
        onScreen(month.uiState) { assertEquals(listOf("water", "run"), monthState().habits.map { it.id }) }
    }
}
