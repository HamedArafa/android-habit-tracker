package com.example.habittracker.ui

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.Outcome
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
    private fun HabitsViewModel.create(name: String, track: Boolean = false) = (createHabit(name, track) as CreateResult.Created).habit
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

    // Replaces 003 AC3 and AC4: creating can track at once.
    @Test fun `005 AC1 - creating with the checkbox ticked adds the habit as the month's last column`() = runTest {
        val store = MemoryStore(canvas)
        val vm = vm(HabitRepository(store, backgroundScope), MutableClock(dec13)); runCurrent()
        val yoga = Habit("id1", "Yoga")
        assertEquals(CreateResult.Created(yoga, trackedIn = dec), vm.createHabit(" Yoga ", track = true))
        runCurrent()
        assertEquals(creationOrder + "id1", vm.order())
        assertEquals(HabitStatus.Tracking(0, 13), vm.row("id1").status)
        assertEquals(listOf("water", "read", "walk", "id1"), store.data.linkedIds(dec))
        assertEquals(canvas.links - dec, store.data.links - dec)
    }

    @Test fun `005 AC2 - creating with the checkbox not ticked changes no month`() = runTest {
        val store = MemoryStore(canvas)
        val vm = vm(HabitRepository(store, backgroundScope), MutableClock(dec13)); runCurrent()
        assertEquals(CreateResult.Created(Habit("id1", "Yoga"), trackedIn = null), vm.createHabit("Yoga", track = false))
        runCurrent()
        assertEquals(HabitStatus.NeverTracked, vm.row("id1").status)
        assertEquals(canvas.links, store.data.links)
        assertNull(vm.addToCurrentMonth("id1")); runCurrent()
        assertEquals(HabitStatus.Tracking(0, 13), vm.row("id1").status)
    }

    @Test fun `005 R2 - a refused name changes nothing, also with the checkbox ticked`() = runTest {
        val store = MemoryStore(canvas)
        val vm = vm(HabitRepository(store, backgroundScope), MutableClock(dec13)); runCurrent()
        assertEquals(CreateResult.Rejected(HabitError.DuplicateName), vm.createHabit("READ", track = true))
        assertEquals(CreateResult.Rejected(HabitError.BlankName), vm.createHabit(" ", track = true))
        runCurrent()
        assertEquals(canvas, store.data)
    }

    @Test fun `005 AC5 - restoring in the sheet with the checkbox ticked tracks it with its checkmarks`() = runTest {
        val yoga = Habit("yoga", "Yoga", archived = true)
        val data = canvas.copy(
            habits = canvas.habits + yoga,
            completions = canvas.completions + (1..3).map { Completion(dec.atDay(it), "yoga") },
        )
        val restored = yoga.copy(archived = false)
        val vm = opened(data)
        assertEquals(CreateResult.Created(restored, trackedIn = dec), vm.restoreFromSheet("yoga", track = true))
        runCurrent()
        assertEquals(HabitStatus.Tracking(3, 13), vm.row("yoga").status)

        val vm2 = opened(data)
        assertEquals(CreateResult.Created(restored, trackedIn = null), vm2.restoreFromSheet("yoga", track = false))
        runCurrent()
        assertFalse(vm2.row("yoga").inUse)
        assertEquals(CreateResult.Rejected(HabitError.UnknownHabit), vm2.restoreFromSheet("yoga", track = true)) // a second tap
    }

    @Test fun `005 R2 - the month is the one that is current when Create or Track in is tapped`() = runTest {
        val jan = YearMonth.of(2027, 1)
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val vm = opened(clock = clock)
        val run = vm.create("Run")
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        assertEquals(CreateResult.Created(Habit("id2", "Yoga"), trackedIn = jan), vm.createHabit("Yoga", track = true))
        assertNull(vm.addToCurrentMonth(run.id))
        advanceTimeBy(1_500)
        assertEquals(jan, vm.ready().month)
        assertEquals(HabitStatus.Tracking(0, 1), vm.row("id2").status)
        assertEquals(HabitStatus.Tracking(0, 1), vm.row(run.id).status)
    }

    // Replaces 003 AC8, which was about the card.
    @Test fun `005 AC7 - the button shows while habits exist and none is tracked this month`() = runTest {
        val vm = opened(TrackerData(habits = listOf(water, read)))
        assertTrue(vm.ready().monthIsEmpty)
        vm.addToCurrentMonth("water"); runCurrent()
        assertFalse(vm.ready().monthIsEmpty)
        assertFalse(opened(TrackerData()).ready().monthIsEmpty) // the first launch view instead
    }

    @Test fun `005 AC8 - the button depends on tracking, not on checkmarks`() = runTest {
        val ticked = setOf(Completion(dec.atDay(2), "water"))
        // Tracking Water was stopped: its checkmark is kept, the month tracks nothing.
        assertTrue(opened(TrackerData(listOf(water), mapOf(dec to emptyList()), ticked)).ready().monthIsEmpty)
        // Tracked and never ticked.
        assertFalse(opened(TrackerData(listOf(water), mapOf(dec to listOf("water")))).ready().monthIsEmpty)
    }

    @Test fun `005 AC17 - closing the sheet opens Month only for a new user who tracks something`() = runTest {
        val vm = opened(TrackerData())
        assertFalse(vm.opensMonthAfterCreating(hadNoHabits = true)) // closed without creating
        vm.create("Run", track = false)
        assertFalse(vm.opensMonthAfterCreating(hadNoHabits = true)) // nothing to tick in Month
        vm.create("Water", track = true)
        assertTrue(vm.opensMonthAfterCreating(hadNoHabits = true))
        assertFalse(vm.opensMonthAfterCreating(hadNoHabits = false))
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
        assertEquals(CreateResult.Rejected(HabitError.DuplicateName), vm.createHabit("meditate ", track = true))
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

    @Test fun `005 AC18 AC19 - Delete is offered and works for a tracked habit until it is ticked`() = runTest {
        val vm = opened()
        val yoga = vm.create("Yoga", track = true); runCurrent()
        assertFalse(yoga.id in vm.ready().usedIds)
        assertTrue("med" in vm.ready().usedIds)
        assertNull(vm.deleteHabit("med")) // ticked in October
        assertNull(vm.deleteHabit("read")) // ticked and tracked

        val deleted = vm.deleteHabit(yoga.id)!!
        runCurrent()
        assertEquals(creationOrder, vm.order())
        assertTrue(vm.ready().archived.isEmpty())
        assertNull(HabitRules.nameProblem(vm.ready().names, "Yoga"))
        assertNull(vm.undoDelete(deleted)); runCurrent()
        assertEquals(creationOrder + yoga.id, vm.order())
        assertTrue(vm.row(yoga.id).inUse)
    }

    @Test fun `005 R12 - whether a habit can be deleted is decided when Delete is tapped`() = runTest {
        val repository = HabitRepository(MemoryStore(canvas), backgroundScope)
        val vm = vm(repository, MutableClock(dec13)); runCurrent()
        assertFalse("stretch" in vm.ready().usedIds) // the menu says Delete
        repository.apply { Outcome.Ok(it.copy(completions = it.completions + Completion(dec.atDay(13), "stretch"))) }
        assertNull(vm.deleteHabit("stretch"))
        runCurrent()
        assertEquals(creationOrder, vm.order())
    }

    @Test fun `editing while data is still loading is rejected`() = runTest {
        val vm = vm(canvas, MutableClock(dec13))
        assertEquals(CreateResult.Rejected(HabitError.NotReady), vm.createHabit("Run", track = true))
        assertEquals(HabitError.NotReady, vm.archiveHabit("med"))
    }
}
