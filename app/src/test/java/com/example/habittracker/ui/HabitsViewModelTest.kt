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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class HabitsViewModelTest {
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

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.vm(data: TrackerData, clock: MutableClock): HabitsViewModel =
        vm(HabitRepository(MemoryStore(data), backgroundScope), clock)

    private fun TestScope.vm(repo: HabitRepository, clock: MutableClock): HabitsViewModel {
        val ids = generateSequence(1) { it + 1 }.map { "id$it" }.iterator()
        val viewModel = HabitsViewModel(repo, clock, idGenerator = { ids.next() }, clockPollMillis = 1_000)
        viewModel.uiState.launchIn(backgroundScope)
        return viewModel
    }

    private fun HabitsViewModel.ready() = uiState.value as HabitsUiState.Ready
    private fun HabitsViewModel.row(id: String) = ready().rows.single { it.habit.id == id }
    private fun HabitsViewModel.order() = ready().rows.map { it.habit.id }
    private val creationOrder = listOf("water", "read", "walk", "med", "stretch")

    private fun TestScope.opened(data: TrackerData = canvas, clock: MutableClock = MutableClock(dec13)): HabitsViewModel {
        val vm = vm(data, clock)
        runCurrent()
        return vm
    }

    @Test fun `002 R15 - every library habit is listed once in creation order with its state`() = runTest {
        val vm = opened()
        val ready = vm.ready()
        assertEquals(creationOrder, vm.order())
        assertEquals(3, ready.linkedCount)
        assertEquals(HabitStatus.Tracking(12, 13), vm.row("water").status)
        assertEquals(HabitStatus.Tracking(2, 13), vm.row("walk").status)
        assertEquals(HabitStatus.LastTracked(oct), vm.row("med").status)
        assertEquals(HabitStatus.NeverTracked, vm.row("stretch").status)
    }

    @Test fun `002 AC13 R16 - rows stay in creation order across toggles and reopening`() = runTest {
        val repo = HabitRepository(MemoryStore(canvas), backgroundScope)
        val clock = MutableClock(dec13)
        val vm = vm(repo, clock)
        runCurrent()
        vm.unlink("read")
        vm.link("stretch")
        vm.link("med")
        runCurrent()
        assertEquals(creationOrder, vm.order())
        assertEquals(false, vm.row("read").linked)
        assertEquals(true, vm.row("med").linked)
        assertEquals(4, vm.ready().linkedCount)
        assertEquals(HabitStatus.OffKept(10), vm.row("read").status)
        vm.link("read")
        vm.unlink("water")
        runCurrent()
        assertEquals(creationOrder, vm.order())

        // Reopening the screen (a new ViewModel over the same data) shows the same order.
        val reopened = vm(repo, clock)
        runCurrent()
        assertEquals(creationOrder, reopened.order())
    }

    @Test fun `002 AC13 - a habit created on the screen is last with its switch matching track`() = runTest {
        val vm = opened()
        vm.unlink("water")
        assertNull(vm.createHabit("Journal", link = true))
        runCurrent()
        assertEquals(creationOrder + "id1", vm.order())
        assertEquals(true, vm.row("id1").linked)
        assertNull(vm.createHabit("Run", link = false))
        runCurrent()
        assertEquals(creationOrder + listOf("id1", "id2"), vm.order())
        assertEquals(false, vm.row("id2").linked)
    }

    @Test fun `002 AC13 - track instead turns the existing row on in place`() = runTest {
        val vm = opened()
        // The New habit sheet's "Track Meditate in December instead" calls link on the existing habit.
        assertNull(vm.link("med"))
        runCurrent()
        assertEquals(creationOrder, vm.order())
        assertEquals(true, vm.row("med").linked)
        assertEquals(1, vm.ready().libraryHabits.count { it.name == "Meditate" })
    }

    @Test fun `002 AC5 AC6 - unlink reports the kept checkmarks and undo brings them back`() = runTest {
        val vm = opened()
        val unlinked = vm.unlink("read")!!
        assertEquals(Unlinked("read", "Read", dec, 10, position = 1), unlinked)
        runCurrent()
        assertEquals(false, vm.row("read").linked)

        assertNull(vm.undoUnlink(unlinked))
        runCurrent()
        assertEquals(true, vm.row("read").linked)
        assertEquals(HabitStatus.Tracking(10, 13), vm.row("read").status)
        assertEquals(creationOrder, vm.order())
    }

    @Test fun `unlinking a habit that is not linked reports nothing`() = runTest {
        val vm = opened()
        assertNull(vm.unlink("stretch"))
    }

    @Test fun `undo after a month rollover does not link into the new month`() = runTest {
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val vm = opened(clock = clock)
        val unlinked = vm.unlink("read")!!
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(HabitError.NotCurrentMonth, vm.undoUnlink(unlinked))
        runCurrent()
        assertEquals(YearMonth.of(2027, 1), vm.ready().month)
        assertEquals(false, vm.row("read").linked)
    }

    @Test fun `month rollover while open moves the switches to the new month with inherited links on`() = runTest {
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val vm = opened(clock = clock)
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        advanceTimeBy(1_500)
        val ready = vm.ready()
        assertEquals(YearMonth.of(2027, 1), ready.month)
        assertEquals(setOf("water", "read", "walk"), ready.linkedNow)
        assertEquals(HabitStatus.Tracking(0, 1), vm.row("water").status)
    }

    @Test fun `midnight while open moves row subtitles to the new day`() = runTest {
        val clock = MutableClock(dec13, hour = 23)
        val vm = opened(clock = clock)
        clock.set(dec13.plusDays(1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(HabitStatus.Tracking(12, 14), vm.row("water").status)
    }

    @Test fun `002 AC1 AC2 - new habits from the habits screen follow the track switch`() = runTest {
        val vm = opened()
        assertNull(vm.createHabit("Journal", link = true))
        assertNull(vm.createHabit("Run", link = false))
        runCurrent()
        val journal = vm.ready().libraryHabits.single { it.name == "Journal" }
        val run = vm.ready().libraryHabits.single { it.name == "Run" }
        assertEquals(true, vm.row(journal.id).linked)
        assertEquals(false, vm.row(run.id).linked)
        assertEquals(HabitError.DuplicateName, vm.createHabit(" meditate", link = true))
    }

    @Test fun `002 AC10 - rename applies everywhere`() = runTest {
        val vm = opened()
        assertNull(vm.renameHabit("read", "Read 20 pages"))
        runCurrent()
        assertEquals("Read 20 pages", vm.row("read").habit.name)
        assertEquals(HabitError.DuplicateName, vm.renameHabit("read", "drink WATER"))
    }

    @Test fun `002 AC12 - delete removes the habit from the library and the month`() = runTest {
        val vm = opened()
        assertEquals(2, vm.row("walk").checkmarksThisMonth)
        assertNull(vm.deleteHabit("walk"))
        runCurrent()
        val ready = vm.ready()
        assertTrue(ready.libraryHabits.none { it.id == "walk" })
        assertTrue(ready.rows.none { it.habit.id == "walk" })
        assertEquals(2, ready.linkedCount)
    }
}
