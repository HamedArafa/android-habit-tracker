package com.example.habittracker.ui

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.TrackerData
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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

/** The lock for older days, one for every month, and the + of a past month (008 R18, R20, R22). */
@OptIn(ExperimentalCoroutinesApi::class)
class OlderDaysTest {
    private val read = Habit("read", "Read")
    private val water = Habit("water", "Drink water")
    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)
    private val dec15 = dec.atDay(15)
    private val data = TrackerData(
        habits = listOf(water, read),
        links = mapOf(nov to listOf("water"), dec to listOf("water", "read")),
        completions = setOf(Completion(dec.atDay(9), "read")),
    )

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.month(store: MemoryStore = MemoryStore(data)): MonthViewModel {
        val vm = MonthViewModel(HabitRepository(store, backgroundScope), MutableClock(dec15), clockPollMillis = 1_000)
        vm.uiState.launchIn(backgroundScope)
        runCurrent()
        return vm
    }

    private fun MonthViewModel.ready() = uiState.value as MonthUiState.Ready
    private fun MonthViewModel.day(n: Int) = ready().days[n - 1]

    @Test fun `008 AC7 - a locked day ticks nothing, Unlock opens it, Done locks it again`() = runTest {
        val vm = month()
        assertEquals((1..12).toList(), vm.ready().days.filter { it.isLocked }.map { it.date.dayOfMonth })
        assertEquals((13..15).toList(), vm.ready().days.filter { it.isEditable }.map { it.date.dayOfMonth })
        assertFalse(vm.day(16).isLocked || vm.day(16).isEditable) // still to come: never opens (004 R7)

        vm.setCompleted(dec.atDay(10), "read", true); runCurrent()
        assertTrue(vm.day(10).completed.isEmpty())

        vm.unlock(); runCurrent()
        assertTrue(vm.ready().isUnlocked)
        assertTrue(vm.ready().days.none { it.isLocked })
        assertTrue(vm.day(10).isEditable)
        vm.setCompleted(dec.atDay(10), "read", true); runCurrent()
        assertEquals(setOf("read"), vm.day(10).completed)
        vm.setCompleted(dec.atDay(16), "read", true); runCurrent()
        assertTrue(vm.day(16).completed.isEmpty())

        vm.lock(); runCurrent()
        assertTrue(vm.day(10).isLocked)
        vm.setCompleted(dec.atDay(10), "read", false); runCurrent()
        assertEquals(setOf("read"), vm.day(10).completed) // stays gold, and can't be unticked
        vm.setCompleted(dec.atDay(13), "read", true); runCurrent()
        assertEquals(setOf("read"), vm.day(13).completed) // the last three days, as always
    }

    @Test fun `008 AC9 - the + works in the current month always, and in a past month only while unlocked`() = runTest {
        val vm = month()
        assertTrue(vm.ready().canManageHabits)
        vm.previousMonth(); runCurrent()
        assertFalse(vm.ready().canManageHabits)
        vm.unlock(); runCurrent()
        assertTrue(vm.ready().canManageHabits)
        vm.nextMonth(); vm.lock(); runCurrent()
        assertTrue(vm.ready().canManageHabits)
    }

    @Test fun `008 AC9 - a locked past month's habits can't be changed, even if its page were reached`() = runTest {
        val store = MemoryStore(data)
        val month = month(store)
        val monthHabits = MonthHabitsViewModel(
            HabitRepository(store, backgroundScope), month.shownMonth, month.unlocked, MutableClock(dec15), { "run" }, clockPollMillis = 1_000,
        )
        monthHabits.uiState.launchIn(backgroundScope)
        month.previousMonth(); runCurrent()
        assertEquals(nov, (monthHabits.uiState.value as MonthHabitsUiState.Ready).month)
        assertEquals(CreateResult.Rejected(HabitError.NotEditable), monthHabits.createHabit("Run"))
        assertEquals(HabitError.NotEditable, monthHabits.link("read"))
        runCurrent()
        assertEquals(data, store.data)

        month.unlock(); runCurrent()
        assertEquals(null, monthHabits.link("read")); runCurrent()
        assertEquals(listOf("water", "read"), store.data.linkedIds(nov))
    }

    @Test fun `008 AC9 - the + opens the habits of the month on screen`() = runTest {
        val month = month()
        val monthHabits = MonthHabitsViewModel(HabitRepository(MemoryStore(data), backgroundScope), month.shownMonth, month.unlocked, MutableClock(dec15))
        monthHabits.uiState.launchIn(backgroundScope)
        runCurrent()
        assertEquals(dec, (monthHabits.uiState.value as MonthHabitsUiState.Ready).month)
        month.previousMonth(); month.previousMonth(); runCurrent()
        assertEquals(YearMonth.of(2026, 10), (monthHabits.uiState.value as MonthHabitsUiState.Ready).month)
    }

    @Test fun `008 AC11 - unlocking in December opens November too, and a new start locks again`() = runTest {
        val store = MemoryStore(data)
        val vm = month(store)
        vm.unlock(); vm.previousMonth(); runCurrent()
        assertEquals(nov, vm.ready().month)
        assertTrue(vm.ready().isUnlocked && vm.ready().days.all { it.isEditable })
        vm.setCompleted(nov.atDay(3), "water", true); runCurrent()
        assertEquals(setOf("water"), vm.day(3).completed)

        val restarted = month(store)
        assertFalse(restarted.ready().isUnlocked)
        assertTrue(restarted.ready().days.filter { it.date < dec.atDay(13) }.all { it.isLocked })
    }

    @Test fun `008 AC10 - a past month without habits shows its card, and a current one the first habit`() = runTest {
        val vm = month()
        repeat(2) { vm.previousMonth() }; runCurrent()
        val october = vm.ready()
        assertTrue(october.habits.isEmpty() && !october.isCurrentMonth && !october.hasNoHabits)
    }

    @Test fun `009 R7 - Month's top bar ends with the +, except before the first habit, which changes 008 R24`() = runTest {
        val vm = month()
        assertTrue("December with habits", vm.ready().showsPlus)
        repeat(2) { vm.previousMonth() }; runCurrent()
        assertTrue("October, a past month without habits", vm.ready().showsPlus)

        val first = month(MemoryStore(TrackerData()))
        assertTrue(first.ready().hasNoHabits)
        assertFalse("before the first habit, its own button creates it", first.ready().showsPlus)
        first.previousMonth(); runCurrent()
        assertTrue("a past month, even before the first habit", first.ready().showsPlus)
    }
}
