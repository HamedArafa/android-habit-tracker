package com.example.habittracker.ui

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.Outcome
import com.example.habittracker.domain.TrackerData
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
        // The month on Month's screen, which is a past one only while older days are unlocked (008 R20, R22).
        editing: MutableStateFlow<YearMonth?> = MutableStateFlow(null),
        unlocked: Boolean = true,
    ): MonthHabitsViewModel {
        val ids = generateSequence(1) { it + 1 }.map { "id$it" }.iterator()
        val vm = MonthHabitsViewModel(
            HabitRepository(store, backgroundScope), editing, MutableStateFlow(unlocked), clock, { ids.next() }, clockPollMillis = 1_000,
        )
        vm.uiState.launchIn(backgroundScope)
        runCurrent()
        return vm
    }

    private fun MonthHabitsViewModel.ready() = uiState.value as MonthHabitsUiState.Ready
    private fun MonthHabitsViewModel.sections() = ready().linked.map { it.habit.id } to ready().notTracked.map { it.habit.id }
    private fun MonthHabitsViewModel.status(id: String) =
        (ready().linked + ready().notTracked).single { it.habit.id == id }.status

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

    @Test fun `removing a habit that is not in the month reports nothing`() = runTest {
        assertNull(opened().unlink("stretch"))
    }

    @Test fun `undo after a month rollover does not link into the new month`() = runTest {
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val vm = opened(clock = clock)
        val unlinked = vm.unlink("read")!!
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(HabitError.NotEditable, vm.undoUnlink(unlinked)); runCurrent()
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

    private val nov = YearMonth.of(2026, 11)

    /** The design canvas's November: Water ticked, Walk not, Yoga removed after a checkmark, December has Read. */
    private val november = TrackerData(
        habits = listOf(water, read, walk, meditate, Habit("yoga", "Yoga"), stretch),
        links = mapOf(oct to listOf("med"), nov to listOf("water", "walk"), dec to listOf("water", "read")),
        completions = setOf(Completion(nov.atDay(1), "water"), Completion(nov.atDay(2), "water"), Completion(nov.atDay(2), "yoga")),
    )

    @Test fun `006 R8 - a past month being edited shows its own habits, and all others as not tracked`() = runTest {
        val vm = opened(november, editing = MutableStateFlow(nov))
        assertEquals(nov, vm.ready().month)
        assertTrue(vm.ready().isPast)
        assertEquals(listOf("water", "walk") to listOf("read", "med", "yoga", "stretch"), vm.sections())
        assertEquals(HabitStatus.Tracking(2, 30), vm.status("water"))
        assertEquals(HabitStatus.Tracking(0, 30), vm.status("walk"))
        assertEquals(HabitStatus.OffKept(1), vm.status("yoga"))
        assertEquals(HabitStatus.LastTracked(dec), vm.status("read")) // not "Never tracked"
        assertEquals(HabitStatus.LastTracked(oct), vm.status("med"))
        assertEquals(HabitStatus.NeverTracked, vm.status("stretch"))
    }

    @Test fun `006 AC6 - a ticked habit is removed from a past month and put back, December stays`() = runTest {
        val store = MemoryStore(november)
        val vm = opened(store = store, editing = MutableStateFlow(nov))
        val unlinked = vm.unlink("water")!!
        assertEquals(Unlinked("water", "Drink water", nov, 2, position = 0), unlinked)
        runCurrent()
        assertEquals(listOf("walk"), vm.sections().first)
        assertEquals(HabitStatus.OffKept(2), vm.status("water"))
        assertEquals(listOf("water", "read"), store.data.linkedIds(dec))
        assertNull(vm.undoUnlink(unlinked)); runCurrent()
        assertEquals(november, store.data)
        assertNull(vm.link("yoga")); runCurrent() // archived, and back with its checkmark
        assertEquals(listOf("water", "walk", "yoga"), vm.sections().first)
        assertEquals(HabitStatus.Tracking(1, 30), vm.status("yoga"))
    }

    @Test fun `004 AC13 - without editing the screen is about the current month`() = runTest {
        val editing = MutableStateFlow<YearMonth?>(nov)
        val vm = opened(november, editing = editing)
        val unlinked = vm.unlink("walk")!!
        editing.value = null
        assertEquals(HabitError.NotEditable, vm.undoUnlink(unlinked)); runCurrent()
        assertEquals(dec, vm.ready().month)
        assertEquals(listOf("water", "read"), vm.sections().first)
    }

    @Test fun `the month being edited stays when the next month starts, as a past month`() = runTest {
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val vm = opened(clock = clock, editing = MutableStateFlow(dec))
        assertFalse(vm.ready().isPast)
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(dec, vm.ready().month)
        assertTrue(vm.ready().isPast)
        assertEquals(HabitStatus.Tracking(12, 31), vm.status("water"))
    }

    @Test fun `a clock moved back before the month being edited shows the current month`() = runTest {
        val vm = opened(clock = MutableClock(LocalDate.of(2026, 10, 5)), editing = MutableStateFlow(dec))
        assertEquals(oct, vm.ready().month)
        assertNull(vm.link("stretch")); runCurrent()
        assertEquals(listOf("med", "stretch"), vm.sections().first)
    }

    @Test fun `midnight while open moves subtitles to the new day`() = runTest {
        val clock = MutableClock(dec13, hour = 23)
        val vm = opened(clock = clock)
        clock.set(dec13.plusDays(1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(HabitStatus.Tracking(12, 14), vm.status("water"))
    }

    // ---- creating, renaming and deleting in a month (006 R1, R2, R11, R13, R16) --------------------

    private fun created(id: String, name: String, month: YearMonth) = CreateResult.Created(Habit(id, name), trackedIn = month)

    @Test fun `006 AC1 - creating while editing November adds it there only`() = runTest {
        val store = MemoryStore(november)
        val vm = opened(store = store, editing = MutableStateFlow(nov))
        assertEquals(created("id1", "Run", nov), vm.createHabit(" Run ")); runCurrent()
        assertEquals(listOf("water", "walk", "id1"), vm.sections().first)
        assertEquals(HabitStatus.Tracking(0, 30), vm.status("id1"))
        assertEquals(november.links - nov, store.data.links - nov)
    }

    @Test fun `006 AC2 - creating in December makes it December's last column`() = runTest {
        val store = MemoryStore(canvas)
        val vm = opened(store = store)
        assertEquals(created("id1", "Run", dec), vm.createHabit("Run")); runCurrent()
        assertEquals(listOf("water", "read", "walk", "id1"), vm.sections().first)
        assertEquals(canvas.links - dec, store.data.links - dec)
        assertFalse("id1" in vm.ready().usedIds) // the menu has Delete
    }

    @Test fun `a refused name makes no habit and tracks nothing`() = runTest {
        val store = MemoryStore(canvas)
        val vm = opened(store = store)
        for ((name, error) in listOf("READ" to HabitError.DuplicateName, "meditate " to HabitError.DuplicateName, " " to HabitError.BlankName)) {
            assertEquals(CreateResult.Rejected(error), vm.createHabit(name))
        }
        runCurrent()
        assertEquals(canvas, store.data)
    }

    @Test fun `006 R16 - Create uses the month that is current when it is tapped, and an edited month stays`() = runTest {
        val jan = YearMonth.of(2027, 1)
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val editing = MutableStateFlow<YearMonth?>(null)
        val vm = opened(clock = clock, editing = editing)
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        assertEquals(created("id1", "Run", jan), vm.createHabit("Run"))
        assertEquals(CreateResult.Created(stretch, trackedIn = jan), vm.trackFromSheet("stretch"))
        advanceTimeBy(1_500)
        assertEquals(jan, vm.ready().month) // and so the sheet's title
        editing.value = dec
        assertEquals(created("id2", "Swim", dec), vm.createHabit("Swim"))
    }

    @Test fun `006 AC4 - renaming changes the month being edited, refuses a name it has, and not a tracked habit`() = runTest {
        // Since 014, Rename is for the month's habits only, and changes that month (014 R2, R6).
        val vm = opened(november, editing = MutableStateFlow(nov))
        assertTrue(vm.renameInMonth("water", "Hydrate") is RenameResult.Done); runCurrent()
        assertEquals("Hydrate", vm.ready().linked.first().habit.name)
        assertEquals(RenameResult.Refused(HabitError.DuplicateName), vm.renameInMonth("walk", "HYDRATE"))
        assertEquals(RenameResult.Refused(HabitError.UnknownHabit), vm.renameInMonth("yoga", "Stretching"))
    }

    @Test fun `006 AC10 - an unticked habit is deleted from every month with undo, a ticked one can't be`() = runTest {
        val data = november.copy(links = november.links + (dec to listOf("water", "read", "walk")))
        val store = MemoryStore(data)
        val vm = opened(store = store, editing = MutableStateFlow(nov))
        assertEquals(setOf("water", "yoga"), vm.ready().usedIds)
        assertNull(vm.deleteHabit("water"))
        assertNull(vm.deleteHabit("yoga")) // not tracked in any month, but ticked
        val deleted = vm.deleteHabit("walk")!!
        runCurrent()
        assertFalse(store.data.links.values.any { "walk" in it })
        assertNull(store.data.habit("walk"))
        assertNull(vm.undoDelete(deleted)); runCurrent()
        assertEquals(data, store.data)
    }

    @Test fun `006 R11 - whether a habit can be deleted is decided when Delete is tapped`() = runTest {
        val store = MemoryStore(canvas)
        val repository = HabitRepository(store, backgroundScope)
        val vm = MonthHabitsViewModel(repository, clock = MutableClock(dec13), clockPollMillis = 1_000)
        runCurrent()
        repository.apply { Outcome.Ok(it.copy(completions = it.completions + Completion(dec.atDay(13), "stretch"))) }
        assertNull(vm.deleteHabit("stretch"))
    }

    /** What the Create sheet finds for [name], and whether the month tracks it already. */
    private fun MonthHabitsViewModel.match(name: String) =
        HabitRules.nameProblem(ready().names, name)?.existing?.let { it.id to ready().tracks(it.id) }

    @Test fun `006 AC11 - an existing name offers that habit, and Track adds it with its checkmarks`() = runTest {
        val store = MemoryStore(november)
        val vm = opened(store = store, editing = MutableStateFlow(nov))
        assertEquals("yoga" to false, vm.match("yoga ")) // archived or not makes no difference
        assertEquals("read" to false, vm.match("read "))
        assertEquals("water" to true, vm.match("DRINK water")) // only the error
        assertNull(vm.match("Run"))
        assertEquals(CreateResult.Created(Habit("yoga", "Yoga"), trackedIn = nov), vm.trackFromSheet("yoga"))
        vm.trackFromSheet("yoga") // a second tap
        runCurrent()
        assertEquals(listOf("water", "walk", "yoga"), vm.sections().first)
        assertEquals(HabitStatus.Tracking(1, 30), vm.status("yoga"))
        assertEquals(november.habits, store.data.habits)
        assertEquals("yoga" to true, vm.match("yoga"))
    }

    /** Older data with "Run" three times: tracked in September, in October, and never. */
    private val sameNames = TrackerData(
        habits = listOf(Habit("never", "Run"), Habit("sep", "run"), Habit("oct", "Run")),
        links = mapOf(YearMonth.of(2026, 9) to listOf("sep"), oct to listOf("oct"), nov to emptyList()),
    )

    @Test fun `006 R13 - of several habits with one name the most recently tracked is offered`() = runTest {
        assertEquals("oct" to false, opened(sameNames).match("run"))
        // But the one that this month tracks comes first: offering another would show the name twice.
        assertEquals("sep" to true, opened(sameNames, editing = MutableStateFlow(YearMonth.of(2026, 9))).match("run"))
    }

    @Test fun `adding a habit whose name the month already tracks asks for a new name first`() = runTest {
        val store = MemoryStore(sameNames)
        val vm = opened(store = store)
        assertNull(vm.link("oct")); runCurrent()
        val before = store.data
        for (name in listOf(null, "RUN")) assertEquals(HabitError.DuplicateName, vm.link("sep", name))
        assertEquals(HabitError.BlankName, vm.link("sep", " ")); runCurrent()
        assertEquals(before, store.data)
        assertNull(vm.link("sep", " Run far ")); runCurrent()
        assertEquals(listOf("Run", "Run far"), vm.ready().linked.map { it.habit.name })
    }

    @Test fun `changing while data is still loading is rejected`() = runTest {
        val vm = MonthHabitsViewModel(HabitRepository(MemoryStore(canvas), backgroundScope), clock = MutableClock(dec13))
        assertEquals(CreateResult.Rejected(HabitError.NotReady), vm.createHabit("Run"))
        assertEquals(HabitError.NotReady, vm.link("med"))
    }
}
