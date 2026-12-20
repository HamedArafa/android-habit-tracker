package com.example.habittracker.ui

import com.example.habittracker.data.HabitJsonCodec
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class HabitsViewModelTest {
    private val dec13 = LocalDate.of(2026, 12, 13)
    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)
    private val oct = YearMonth.of(2026, 10)
    private val water = Habit("water", "Drink water")
    private val read = Habit("read", "Read")
    private val meditate = Habit("med", "Meditate")
    private val stretch = Habit("stretch", "Stretch")

    /** Two tracked in December, one last tracked in October, one in no month. */
    private val canvas = TrackerData(
        habits = listOf(water, stretch, read, meditate),
        links = mapOf(oct to listOf("med"), nov to emptyList(), dec to listOf("read", "water")),
        completions = (1..10).map { Completion(dec.atDay(it), "read") }.toSet() + Completion(oct.atDay(5), "med"),
    )

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.opened(repository: HabitRepository, clock: MutableClock = MutableClock(dec13)): HabitsViewModel {
        val vm = HabitsViewModel(repository, clock, clockPollMillis = 1_000)
        vm.uiState.launchIn(backgroundScope)
        runCurrent()
        return vm
    }

    private fun TestScope.opened(data: TrackerData, clock: MutableClock = MutableClock(dec13)) =
        opened(HabitRepository(MemoryStore(data), backgroundScope), clock)

    private fun HabitsViewModel.ready() = uiState.value as HabitsUiState.Ready
    private fun HabitsViewModel.sections() = ready().rows.map { it.habit.id } to ready().archived.map { it.habit.id }
    private fun HabitsViewModel.status(id: String) = (ready().rows + ready().archived).single { it.habit.id == id }.status

    @Test fun `003 AC2 006 R7 - habits are listed in creation order, those no month tracks under Archived`() = runTest {
        val vm = opened(canvas)
        assertEquals(listOf("water", "read", "med") to listOf("stretch"), vm.sections())
        assertEquals(HabitStatus.Tracking(10, 13), vm.status("read"))
        assertEquals(HabitStatus.LastTracked(oct), vm.status("med"))
        assertEquals(HabitStatus.NeverTracked, vm.status("stretch"))
    }

    @Test fun `003 AC26 - a habit removed this month shows its kept checkmarks, not never tracked`() = runTest {
        val vm = opened(canvas.copy(links = canvas.links + (dec to listOf("water"))))
        assertEquals(HabitStatus.OffKept(10), vm.status("read"))
    }

    @Test fun `006 AC9 - a ticked habit that no month tracks any more was last tracked where its checkmarks are`() = runTest {
        val data = TrackerData(listOf(read), mapOf(nov to emptyList()), (1..3).map { Completion(nov.atDay(it), "read") }.toSet())
        val vm = opened(data)
        assertEquals(emptyList<String>() to listOf("read"), vm.sections())
        assertEquals(HabitStatus.LastTracked(nov), vm.status("read"))
    }

    @Test fun `006 AC12 - a habit that 005 archived is in the list if a past month tracks it`() = runTest {
        val v2 = """{"version":2,"habits":[{"id":"water","name":"Water"},{"id":"yoga","name":"Yoga","archived":true}],
            "links":{"2026-09":["water"]},"completions":{"2026-09-03":["yoga"]}}"""
        val repository = HabitRepository(MemoryStore(HabitJsonCodec.decode(v2, dec)), backgroundScope)
        val vm = opened(repository)
        assertEquals(listOf("water", "yoga") to emptyList<String>(), vm.sections())
        assertEquals(HabitStatus.LastTracked(YearMonth.of(2026, 9)), vm.status("yoga"))

        val december = MonthHabitsViewModel(repository, clock = MutableClock(dec13), clockPollMillis = 1_000)
        december.uiState.launchIn(backgroundScope); runCurrent()
        val state = december.uiState.value as MonthHabitsUiState.Ready
        assertEquals(listOf("water") to listOf("yoga"), state.linked.map { it.habit.id } to state.notTracked.map { it.habit.id })
    }

    @Test fun `006 AC21 - a habit moves to Archived when its last month drops it, and back in place`() = runTest {
        val repository = HabitRepository(MemoryStore(canvas), backgroundScope)
        val vm = opened(repository)
        val december = MonthHabitsViewModel(repository, clock = MutableClock(dec13), clockPollMillis = 1_000)
        val before = vm.sections()
        // Read has checkmarks, Water has none.
        for (id in listOf("read", "water")) {
            val unlinked = december.unlink(id)!!
            runCurrent()
            assertEquals(before.first - id, vm.sections().first)
            assertEquals(setOf("stretch", id), vm.sections().second.toSet())
            december.undoUnlink(unlinked); runCurrent()
            assertEquals(before, vm.sections())
            december.unlink(id); december.link(id); runCurrent()
            assertEquals(before, vm.sections())
        }
    }

    @Test fun `a month rollover changes the subtitles`() = runTest {
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val vm = opened(canvas.copy(links = canvas.links + (dec to listOf("water"))), clock)
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(YearMonth.of(2027, 1), vm.ready().month)
        assertEquals(HabitStatus.Tracking(0, 1), vm.status("water"))
        assertEquals(HabitStatus.LastTracked(dec), vm.status("read"))
    }

    @Test fun `011 AC11 - three sections with their habits in creation order, the earlier ones with their last month`() = runTest {
        val vm = opened(canvas)
        val ready = vm.ready()
        assertEquals("Tracked in December", listOf("water", "read"), ready.now.map { it.habit.id })
        assertEquals("Not in December", listOf("med"), ready.earlier.map { it.habit.id })
        assertEquals(oct, ready.earlier.single().lastMonth)
        assertEquals(listOf("stretch"), ready.archived.map { it.habit.id })
        assertEquals("no month after a tracked habit", null, ready.now.first().lastMonth)
        val screen = java.io.File("src/main/java/com/example/habittracker/ui/HabitsScreen.kt").readText()
        assertTrue("Archived collapsed each time", screen.contains("var showArchived by rememberSaveable { mutableStateOf(false) }"))
        assertTrue("a section with no habits isn't shown", screen.contains("if (state.earlier.isNotEmpty())"))
    }

    @Test fun `011 edge - a habit removed from this month moves to Not in December, with its last month`() = runTest {
        val vm = opened(canvas.copy(links = mapOf(oct to listOf("med"), nov to listOf("read"), dec to listOf("water"))))
        assertEquals(listOf("water"), vm.ready().now.map { it.habit.id })
        assertEquals(listOf("read", "med"), vm.ready().earlier.map { it.habit.id })
        assertEquals(HabitStatus.OffKept(10), vm.ready().earlier.first().status)
        assertEquals(nov, vm.ready().earlier.first().lastMonth)
    }
}
