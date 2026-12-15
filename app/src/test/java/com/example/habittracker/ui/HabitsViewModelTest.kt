package com.example.habittracker.ui

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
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
import org.junit.Assert.assertFalse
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
            listOf(Completion(dec.atDay(10), "walk"), Completion(dec.atDay(11), "walk"), Completion(oct.atDay(5), "med")),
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
    private fun HabitsViewModel.create(name: String) = (createHabit(name) as CreateResult.Created).habit
    private val creationOrder = listOf("water", "read", "walk", "med", "stretch")

    private fun TestScope.opened(data: TrackerData = canvas, clock: MutableClock = MutableClock(dec13)): HabitsViewModel {
        val vm = vm(data, clock)
        runCurrent()
        return vm
    }

    @Test fun `003 AC2 - every library habit is listed in creation order with when it was last used`() = runTest {
        val vm = opened()
        assertEquals(creationOrder, vm.order())
        assertTrue(vm.row("water").inUse)
        assertEquals(HabitStatus.LastTracked(oct), vm.row("med").status)
        assertEquals(HabitStatus.NeverTracked, vm.row("stretch").status)
    }

    @Test fun `003 AC26 - a habit removed this month shows its kept checkmarks, not never tracked`() = runTest {
        val vm = opened(canvas.copy(links = mapOf(dec to listOf("water", "walk"))))
        assertEquals(HabitStatus.OffKept(10), vm.row("read").status)
    }

    @Test fun `003 AC3 AC4 - creating adds to the library only and the shortcut adds it to the month`() = runTest {
        val vm = opened()
        val yoga = vm.create(" Yoga ")
        runCurrent()
        assertEquals(Habit("id1", "Yoga"), yoga)
        assertEquals(creationOrder + "id1", vm.order())
        assertEquals(HabitStatus.NeverTracked, vm.row("id1").status)
        assertNull(vm.addToCurrentMonth("id1")); runCurrent()
        assertEquals(HabitStatus.Tracking(0, 13), vm.row("id1").status)
    }

    @Test fun `the add shortcut uses the month that is current when tapped`() = runTest {
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val vm = opened(clock = clock)
        val yoga = vm.create("Yoga")
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        assertNull(vm.addToCurrentMonth(yoga.id))
        advanceTimeBy(1_500)
        assertEquals(YearMonth.of(2027, 1), vm.ready().month)
        assertEquals(HabitStatus.Tracking(0, 1), vm.row(yoga.id).status)
    }

    @Test fun `003 AC8 - the month is empty card shows until a habit is added`() = runTest {
        val vm = opened(TrackerData(habits = listOf(water, read)))
        assertTrue(vm.ready().monthIsEmpty)
        vm.addToCurrentMonth("water"); runCurrent()
        assertFalse(vm.ready().monthIsEmpty)
        assertFalse(opened(TrackerData()).ready().monthIsEmpty) // nothing to choose from yet
    }

    @Test fun `002 AC10 - rename applies and refuses taken names`() = runTest {
        val vm = opened()
        assertNull(vm.renameHabit("read", "Read 20 pages")); runCurrent()
        assertEquals("Read 20 pages", vm.row("read").habit.name)
        assertEquals(HabitError.DuplicateName, vm.renameHabit("read", "drink WATER"))
    }

    @Test fun `003 AC9 - a habit in use can't be archived`() = runTest {
        val vm = opened()
        assertEquals(HabitError.InUse, vm.archiveHabit("walk")); runCurrent()
        assertEquals(creationOrder, vm.order())
    }

    @Test fun `archiving is decided for the month that is current when tapped`() = runTest {
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        // Read isn't in December any more, but December's other habits carry over to January.
        val vm = opened(canvas.copy(links = mapOf(dec to listOf("water"))), clock)
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        assertEquals(HabitError.InUse, vm.archiveHabit("water"))
        assertNull(vm.archiveHabit("read"))
    }

    @Test fun `003 AC10 - archiving moves a habit to Archived and undo puts it back in place`() = runTest {
        val vm = opened()
        assertNull(vm.archiveHabit("med")); runCurrent()
        assertEquals(creationOrder - "med", vm.order())
        assertEquals(listOf(HabitRow(meditate.copy(archived = true), HabitStatus.LastTracked(oct))), vm.ready().archived)
        assertNull(vm.restoreHabit("med")); runCurrent()
        assertEquals(creationOrder, vm.order())
        assertTrue(vm.ready().archived.isEmpty())
    }

    @Test fun `003 AC18 - an archived name can't be created and is offered for restoring`() = runTest {
        val vm = opened()
        vm.archiveHabit("med"); runCurrent()
        assertEquals(CreateResult.Rejected(HabitError.DuplicateName), vm.createHabit("meditate "))
        assertEquals("med", HabitRules.nameProblem(vm.ready().names, "meditate ")?.existing?.id)
        assertNull(vm.restoreHabit("med")); runCurrent()
        assertEquals(creationOrder, vm.order())
    }

    @Test fun `003 AC25 - restoring onto a taken name needs a new one, and the latest of several is offered`() = runTest {
        val sep = YearMonth.of(2026, 9)
        val vm = opened(
            TrackerData(
                habits = listOf(Habit("old", "Run", true), Habit("recent", "Run", true), Habit("r1", "Read", true), read),
                links = mapOf(sep to listOf("old"), oct to listOf("recent"), YearMonth.of(2026, 11) to emptyList()),
            ),
        )
        assertEquals("recent", HabitRules.nameProblem(vm.ready().names, "run")?.existing?.id)
        assertEquals(HabitError.DuplicateName, vm.restoreHabit("r1"))
        assertNull(vm.restoreHabit("r1", "Read old")); runCurrent()
        assertEquals(listOf("r1", "read"), vm.order())
    }

    @Test fun `004 AC4 - the snackbar after the sheet closes is about the last habit added`() = runTest {
        val vm = opened()
        assertNull(vm.newHabitSheetClosed()) // nothing added
        vm.create("Run"); val yoga = vm.create("Yoga")
        assertEquals(Added(yoga, restored = false), vm.newHabitSheetClosed())
        assertNull(vm.newHabitSheetClosed()) // only once
        assertNull(vm.addToCurrentMonth(yoga.id)); runCurrent()
        assertTrue(vm.row(yoga.id).inUse)
    }

    @Test fun `004 AC4 - with an empty month there is only the card`() = runTest {
        val vm = opened(TrackerData(habits = listOf(water)))
        vm.create("Run"); runCurrent()
        assertNull(vm.newHabitSheetClosed())
        assertTrue(vm.ready().monthIsEmpty)
    }

    @Test fun `004 R8 - a habit restored in the sheet counts as added, one restored outside it doesn't`() = runTest {
        val vm = opened()
        vm.archiveHabit("med"); vm.restoreHabit("med")
        assertNull(vm.newHabitSheetClosed())
        vm.archiveHabit("med"); runCurrent()
        assertNull(vm.restoreFromSheet(meditate.copy(archived = true)))
        assertEquals(Added(meditate, restored = true), vm.newHabitSheetClosed())
        runCurrent()
        assertEquals(creationOrder, vm.order())
    }

    @Test fun `004 AC5 AC7 - a never ticked habit is deleted with undo, unless it is in use`() = runTest {
        val vm = opened()
        assertFalse("stretch" in vm.ready().usedIds)
        assertTrue("med" in vm.ready().usedIds)
        assertNull(vm.deleteHabit("med"))
        vm.addToCurrentMonth("stretch")
        assertNull(vm.deleteHabit("stretch")) // in use
        val vm2 = opened()
        val deleted = vm2.deleteHabit("stretch")!!
        runCurrent()
        assertEquals(creationOrder - "stretch", vm2.order())
        assertTrue(vm2.ready().archived.isEmpty())
        assertNull(HabitRules.nameProblem(vm2.ready().names, "Stretch"))
        assertNull(vm2.undoDelete(deleted)); runCurrent()
        assertEquals(creationOrder, vm2.order())
    }

    @Test fun `editing while data is still loading is rejected`() = runTest {
        val vm = vm(canvas, MutableClock(dec13))
        assertEquals(CreateResult.Rejected(HabitError.NotReady), vm.createHabit("Run"))
        assertEquals(HabitError.NotReady, vm.archiveHabit("med"))
    }
}
