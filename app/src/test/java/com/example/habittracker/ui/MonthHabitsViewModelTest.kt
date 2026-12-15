package com.example.habittracker.ui

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.TrackerData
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class MonthHabitsViewModelTest {
    private val dec13 = LocalDate.of(2026, 12, 13)
    private val dec = YearMonth.of(2026, 12)
    private val oct = YearMonth.of(2026, 10)
    private val water = Habit("water", "Drink water")
    private val read = Habit("read", "Read")
    private val walk = Habit("walk", "Walk 30 min")
    private val meditate = Habit("med", "Meditate")
    private val stretch = Habit("stretch", "Stretch")

    /** The design canvas's example: three tracked, one last tracked in October, one never. */
    private val canvas = TrackerData(
        habits = listOf(water, read, walk, meditate, stretch),
        links = mapOf(oct to listOf("med"), YearMonth.of(2026, 11) to emptyList(), dec to listOf("water", "read", "walk")),
        completions = (1..12).map { Completion(dec.atDay(it), "water") }.toSet() +
            (1..10).map { Completion(dec.atDay(it), "read") } +
            listOf(Completion(dec.atDay(10), "walk"), Completion(dec.atDay(11), "walk")),
    )

    private val start = listOf("water", "read", "walk") to listOf("med", "stretch")

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.opened(
        data: TrackerData = canvas,
        clock: MutableClock = MutableClock(dec13),
        store: MemoryStore = MemoryStore(data),
    ): MonthHabitsViewModel {
        val vm = MonthHabitsViewModel(HabitRepository(store, backgroundScope), clock, clockPollMillis = 1_000)
        vm.uiState.launchIn(backgroundScope)
        runCurrent()
        return vm
    }

    private fun MonthHabitsViewModel.ready() = uiState.value as MonthHabitsUiState.Ready
    private fun MonthHabitsViewModel.sections() = ready().linked.map { it.habit.id } to ready().library.map { it.habit.id }
    private fun MonthHabitsViewModel.status(id: String) =
        (ready().linked + ready().library).single { it.habit.id == id }.status

    @Test fun `003 R8 R9 - two sections with their subtitles`() = runTest {
        val vm = opened()
        assertEquals(start, vm.sections())
        assertEquals(HabitStatus.Tracking(12, 13), vm.status("water"))
        assertEquals(HabitStatus.LastTracked(oct), vm.status("med"))
        assertEquals(HabitStatus.NeverTracked, vm.status("stretch"))
    }

    @Test fun `003 AC5 - adding moves a habit to the end of the month`() = runTest {
        val vm = opened()
        assertNull(vm.link("med")); runCurrent()
        assertEquals(listOf("water", "read", "walk", "med") to listOf("stretch"), vm.sections())
    }

    @Test fun `003 AC6 - removing keeps the checkmarks and undo restores the column`() = runTest {
        val vm = opened()
        val unlinked = vm.unlink("read")!!
        assertEquals(Unlinked("read", "Read", dec, 10, position = 1), unlinked)
        runCurrent()
        assertEquals(listOf("water", "walk") to listOf("read", "med", "stretch"), vm.sections())
        assertEquals(HabitStatus.OffKept(10), vm.status("read"))

        assertNull(vm.undoUnlink(unlinked)); runCurrent()
        assertEquals(start, vm.sections())
        assertEquals(HabitStatus.Tracking(10, 13), vm.status("read"))
    }

    @Test fun `003 AC7 - the sections are the same after saving and loading`() = runTest {
        val store = MemoryStore(canvas)
        val vm = opened(store = store)
        vm.unlink("water"); vm.link("stretch"); vm.link("water"); runCurrent()
        assertEquals(listOf("read", "walk", "stretch", "water") to listOf("med"), vm.sections())
        assertEquals(vm.sections(), opened(store = store).sections())
    }

    @Test fun `archived habits are in neither section`() = runTest {
        val vm = opened(canvas.copy(habits = listOf(water, read, walk, meditate.copy(archived = true), stretch)))
        assertEquals(listOf("water", "read", "walk") to listOf("stretch"), vm.sections())
    }

    @Test fun `removing a habit that is not in the month reports nothing`() = runTest {
        assertNull(opened().unlink("stretch"))
    }

    @Test fun `undo after a month rollover does not link into the new month`() = runTest {
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val vm = opened(clock = clock)
        val unlinked = vm.unlink("read")!!
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(HabitError.NotCurrentMonth, vm.undoUnlink(unlinked)); runCurrent()
        assertEquals(YearMonth.of(2027, 1), vm.ready().month)
        assertEquals(listOf("water", "walk") to listOf("read", "med", "stretch"), vm.sections())
        assertEquals(HabitStatus.LastTracked(dec), vm.status("read")) // 003 AC24
    }

    @Test fun `month rollover while open moves to the new month with inherited links`() = runTest {
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val vm = opened(clock = clock)
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(YearMonth.of(2027, 1), vm.ready().month)
        assertEquals(start, vm.sections())
        assertEquals(HabitStatus.Tracking(0, 1), vm.status("water"))
    }

    @Test fun `midnight while open moves subtitles to the new day`() = runTest {
        val clock = MutableClock(dec13, hour = 23)
        val vm = opened(clock = clock)
        clock.set(dec13.plusDays(1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(HabitStatus.Tracking(12, 14), vm.status("water"))
    }
}
