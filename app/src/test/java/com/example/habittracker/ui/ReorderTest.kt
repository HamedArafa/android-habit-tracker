package com.example.habittracker.ui

import androidx.compose.ui.unit.dp
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.Outcome
import com.example.habittracker.domain.TrackerData
import com.example.habittracker.widget.TodayWidgetContent
import com.example.habittracker.widget.TodayWidgetModel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Each month's own order of habits, and the grid that fits five (009 R5, R17, R20 to R25). */
@OptIn(ExperimentalCoroutinesApi::class)
class ReorderTest {
    private val water = Habit("water", "Drink water")
    private val read = Habit("read", "Read")
    private val walk = Habit("walk", "Walk")
    private val dec = YearMonth.of(2026, 12)
    private val nov = YearMonth.of(2026, 11)
    private val dec15 = dec.atDay(15)
    private val data = TrackerData(
        habits = listOf(water, read, walk),
        links = mapOf(nov to listOf("water", "read", "walk"), dec to listOf("water", "read", "walk")),
    )

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private class Screens(val month: MonthViewModel, val habits: MonthHabitsViewModel, val repository: HabitRepository)

    private fun TestScope.open(store: MemoryStore): Screens {
        val repository = HabitRepository(store, backgroundScope)
        val month = MonthViewModel(repository, MutableClock(dec15), clockPollMillis = 1_000)
        val habits = MonthHabitsViewModel(repository, month.shownMonth, month.unlocked, MutableClock(dec15), clockPollMillis = 1_000)
        month.uiState.launchIn(backgroundScope)
        habits.uiState.launchIn(backgroundScope)
        runCurrent()
        return Screens(month, habits, repository)
    }

    private fun Screens.columns() = (month.uiState.value as MonthUiState.Ready).habits.map { it.name }
    private fun Screens.list() = (habits.uiState.value as MonthHabitsUiState.Ready).linked.map { it.habit.name }
    private fun Screens.tiles() =
        (TodayWidgetModel.content(repository.state.value, dec15) as TodayWidgetContent.Tiles).tiles.map { it.name }

    @Test fun `009 AC12 - moving a column on Month changes the month's habits and the widget, not November, and is kept`() = runTest {
        val store = MemoryStore(data)
        val screens = open(store)
        assertNull(screens.month.moveHabit("walk", 1))
        runCurrent()

        val order = listOf("Drink water", "Walk", "Read")
        assertEquals(order, screens.columns())
        assertEquals(order, screens.list())
        assertEquals(order, screens.tiles())
        assertEquals(listOf("water", "read", "walk"), store.data.links[nov])

        val again = open(MemoryStore(store.data)) // the app started again, from what was saved
        assertEquals(order, again.columns())
    }

    @Test fun `009 AC13 - a handle shows with two tracked habits or more, and moving a row changes Month's columns`() = runTest {
        val screens = open(MemoryStore(data))
        val list = screens.habits.uiState.value as MonthHabitsUiState.Ready
        assertTrue(list.canReorder)
        assertNull(screens.habits.moveHabit("water", 2))
        runCurrent()
        assertEquals(listOf("Read", "Walk", "Drink water"), screens.columns())

        val one = open(MemoryStore(data.copy(links = mapOf(dec to listOf("read")))))
        assertFalse("one habit has nothing to move", (one.habits.uiState.value as MonthHabitsUiState.Ready).canReorder)
        assertFalse((one.month.uiState.value as MonthUiState.Ready).canReorder)
    }

    @Test fun `009 AC14 - Move up from the first and Move down from the last change nothing, one step moves one place`() {
        val first = HabitRules.moveHabit(data, dec15, dec, "water", -1) as Outcome.Ok
        assertSame("already first", data, first.data)
        val last = HabitRules.moveHabit(data, dec15, dec, "walk", 9) as Outcome.Ok
        assertSame("already last", data, last.data)
        val step = HabitRules.moveHabit(data, dec15, dec, "read", 0) as Outcome.Ok
        assertEquals(listOf("read", "water", "walk"), step.data.linkedIds(dec))
    }

    @Test fun `009 AC15 - a locked past month moves nothing, unlocked it moves the habit`() = runTest {
        val store = MemoryStore(data)
        val screens = open(store)
        screens.month.previousMonth(); runCurrent()
        val november = screens.month.uiState.value as MonthUiState.Ready
        assertFalse(november.canReorder)
        assertFalse((screens.habits.uiState.value as MonthHabitsUiState.Ready).canReorder)
        assertEquals(HabitError.NotEditable, screens.month.moveHabit("walk", 0))
        assertEquals(HabitError.NotEditable, screens.habits.moveHabit("walk", 0))
        runCurrent()
        assertEquals(listOf("Drink water", "Read", "Walk"), screens.columns())

        screens.month.unlock(); runCurrent()
        assertTrue((screens.month.uiState.value as MonthUiState.Ready).canReorder)
        assertTrue("and its habits page", (screens.habits.uiState.value as MonthHabitsUiState.Ready).canReorder)
        assertNull(screens.month.moveHabit("walk", 0))
        runCurrent()
        assertEquals(listOf("Walk", "Drink water", "Read"), screens.columns())
        assertEquals("December keeps its own order", listOf("water", "read", "walk"), store.data.links[dec])
    }

    @Test fun `009 AC16 - a new month starts with the order of the month before`() {
        val novemberOnly = data.copy(links = mapOf(nov to listOf("water", "read", "walk")))
        val moved = HabitRules.moveHabit(novemberOnly, nov.atDay(20), nov, "walk", 0) as Outcome.Ok
        assertEquals(listOf("walk", "water", "read"), moved.data.linkedIds(dec))
    }

    @Test fun `009 R20 - reordering a past month first gives the next month its own copy, so it doesn't change`() {
        val novemberOnly = data.copy(links = mapOf(nov to listOf("water", "read", "walk")))
        val moved = HabitRules.moveHabit(novemberOnly, dec15, nov, "walk", 0, editing = nov) as Outcome.Ok
        assertEquals(listOf("walk", "water", "read"), moved.data.linkedIds(nov))
        assertEquals(listOf("water", "read", "walk"), moved.data.linkedIds(dec))
    }

    @Test fun `009 R20 - a habit added to a month goes to the end of its order, and only tracked habits move`() {
        val moved = (HabitRules.moveHabit(data, dec15, dec, "walk", 0) as Outcome.Ok).data
        val withMore = (HabitRules.createHabit(moved, dec15, dec, "yoga", "Yoga") as Outcome.Ok).data
        assertEquals(listOf("walk", "water", "read", "yoga"), withMore.linkedIds(dec))
        val untracked = data.copy(habits = data.habits + Habit("off", "Off"))
        assertEquals(Outcome.Failed(HabitError.UnknownHabit), HabitRules.moveHabit(untracked, dec15, dec, "off", 0))
    }

    @Test fun `009 AC1 - five habits fit on a 360 dp phone, six scroll sideways, fewer share the width up to 96 dp`() {
        val room = widthForHabits(360.dp)
        val five = habitColumnWidth(room, 5)
        assertTrue("$five", five >= MinHabitColumnWidth && five * 5 <= room)
        assertTrue("six need more than the room", habitColumnWidth(room, 6) * 6 > room)
        assertEquals(MinHabitColumnWidth, habitColumnWidth(room, 6))
        assertEquals(MaxHabitColumnWidth, habitColumnWidth(room, 2))
        assertTrue("390 dp gives each of five about 64 dp", habitColumnWidth(widthForHabits(390.dp), 5) in 63.dp..65.dp)
    }

    @Test fun `009 AC8 - ticking today doesn't change a percentage, which counts finished days only`() = runTest {
        val ticked = data.copy(completions = (1..14).map { Completion(dec.atDay(it), "read") }.toSet())
        val screens = open(MemoryStore(ticked))
        fun percent() = (screens.month.uiState.value as MonthUiState.Ready).completion?.get("read")
        assertEquals(100, percent())
        screens.month.setCompleted(dec15, "water", true)
        screens.month.setCompleted(dec15, "read", true)
        runCurrent()
        assertEquals(100, percent())
        assertEquals(0, (screens.month.uiState.value as MonthUiState.Ready).completion?.get("water"))
    }

    @Test fun `009 AC9 - the + of a locked past month, or a long press on a name, can't manage its habits`() = runTest {
        val screens = open(MemoryStore(data))
        screens.month.previousMonth(); runCurrent()
        val november = screens.month.uiState.value as MonthUiState.Ready
        assertFalse(november.canManageHabits)
        assertFalse(november.isCurrentMonth) // so the snackbar names the month (009 R18)
        assertTrue("the + is there to explain itself", november.showsPlus)
    }

    @Test fun `009 R24 - the current month can always be reordered`() = runTest {
        val screens = open(MemoryStore(data))
        assertTrue((screens.month.uiState.value as MonthUiState.Ready).canReorder)
        assertTrue((screens.habits.uiState.value as MonthHabitsUiState.Ready).canReorder)
        assertFalse((screens.month.uiState.value as MonthUiState.Ready).isUnlocked)
    }

    @Test fun `009 R22 - the month's habits page reorders the month on Month's screen, past or current`() = runTest {
        val shown = MutableStateFlow<YearMonth?>(nov)
        val unlocked = MutableStateFlow(true)
        val store = MemoryStore(data)
        val repository = HabitRepository(store, backgroundScope)
        val habits = MonthHabitsViewModel(repository, shown, unlocked, MutableClock(dec15), clockPollMillis = 1_000)
        habits.uiState.launchIn(backgroundScope)
        runCurrent()
        assertNull(habits.moveHabit("read", 0))
        runCurrent()
        assertEquals(listOf("read", "water", "walk"), store.data.links[nov])
        assertEquals(listOf("water", "read", "walk"), store.data.links[dec])
    }
}
