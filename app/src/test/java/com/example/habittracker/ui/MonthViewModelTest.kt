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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class MonthViewModelTest {
    private val quran = Habit("quran", "Quran")
    private val ddia = Habit("ddia", "DDIA")
    private val dec7 = LocalDate.of(2026, 12, 7)
    private val dec = YearMonth.of(2026, 12)
    private val decData = TrackerData(habits = listOf(quran, ddia), links = mapOf(dec to listOf("quran", "ddia")))

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.vm(data: TrackerData, clock: MutableClock): MonthViewModel {
        val ids = generateSequence(1) { it + 1 }.map { "id$it" }.iterator()
        val repo = HabitRepository(MemoryStore(data), backgroundScope)
        val viewModel = MonthViewModel(repo, clock, idGenerator = { ids.next() }, clockPollMillis = 1_000)
        viewModel.uiState.launchIn(backgroundScope) // keep the WhileSubscribed upstream alive
        return viewModel
    }

    private fun MonthViewModel.ready() = uiState.value as MonthUiState.Ready

    @Test fun `starts loading then shows data`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        assertEquals(MonthUiState.Loading, vm.uiState.value)
        runCurrent()
        assertTrue(vm.uiState.value is MonthUiState.Ready)
    }

    @Test fun `shows every day of the month including future days`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        runCurrent()
        val days = vm.ready().days
        assertEquals(31, days.size)
        assertEquals(dec7, days.single { it.isToday }.date)
        assertEquals(24, days.count { it.isFuture })
        assertEquals(6, days.count { !it.isToday && !it.isFuture })
        assertEquals(listOf(dec7), days.filter { it.isEditable }.map { it.date })
    }

    @Test fun `leap february has 29 days`() = runTest {
        val vm = vm(TrackerData(), MutableClock(LocalDate.of(2028, 2, 10)))
        runCurrent()
        assertEquals(29, vm.ready().days.size)
    }

    @Test fun `toggle today is applied and shows in state and the today card`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        runCurrent()
        vm.setCompleted(dec7, "quran", true)
        runCurrent()
        assertEquals(setOf("quran"), vm.ready().days.single { it.isToday }.completed)
        assertEquals(setOf("quran"), vm.ready().todayDone)
        vm.setCompleted(dec7, "quran", false)
        runCurrent()
        assertEquals(emptySet<String>(), vm.ready().todayDone)
    }

    @Test fun `toggling a past or future day is ignored`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        runCurrent()
        vm.setCompleted(dec7.minusDays(1), "quran", true)
        vm.setCompleted(dec7.plusDays(1), "quran", true)
        runCurrent()
        assertTrue(vm.ready().days.all { it.completed.isEmpty() })
    }

    @Test fun `midnight rollover moves the editable row without reopening the app`() = runTest {
        val clock = MutableClock(dec7, hour = 23)
        val vm = vm(decData, clock)
        runCurrent()
        assertEquals(dec7, vm.ready().days.single { it.isEditable }.date)

        clock.set(dec7.plusDays(1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(dec7.plusDays(1), vm.ready().days.single { it.isEditable }.date)
        assertEquals(dec7.plusDays(1), vm.ready().today)
        // a stale tap on yesterday's row is rejected by the rules
        vm.setCompleted(dec7, "quran", true)
        runCurrent()
        assertTrue(vm.ready().days.all { it.completed.isEmpty() })
    }

    @Test fun `month rollover follows the new month and inherits habits with fresh checkboxes`() = runTest {
        val dec31 = LocalDate.of(2026, 12, 31)
        val data = decData.copy(completions = setOf(Completion(dec31, "quran")))
        val clock = MutableClock(dec31, hour = 23)
        val vm = vm(data, clock)
        runCurrent()
        assertEquals(dec, vm.ready().month)

        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        advanceTimeBy(1_500)
        val ready = vm.ready()
        assertEquals(YearMonth.of(2027, 1), ready.month)
        assertEquals(listOf(quran, ddia), ready.habits)
        assertTrue(ready.days.all { it.completed.isEmpty() })
        assertTrue(ready.isCurrentMonth)
    }

    @Test fun `navigation goes back freely but never into the future`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        runCurrent()
        assertFalse(vm.ready().canGoToNextMonth)

        vm.nextMonth(); runCurrent()
        assertEquals(dec, vm.ready().month)

        vm.previousMonth(); runCurrent()
        assertEquals(YearMonth.of(2026, 11), vm.ready().month)
        assertTrue(vm.ready().canGoToNextMonth)
        assertFalse(vm.ready().isCurrentMonth)
        assertNull(vm.ready().todayDone) // no Today card on a past month
        assertTrue(vm.ready().days.none { it.isEditable })

        vm.previousMonth(); runCurrent()
        assertEquals(YearMonth.of(2026, 10), vm.ready().month)
        vm.nextMonth(); vm.nextMonth(); runCurrent()
        assertEquals(dec, vm.ready().month)
        assertFalse(vm.ready().canGoToNextMonth)
    }

    @Test fun `viewing a past month stays put when the current month rolls over`() = runTest {
        val dec31 = LocalDate.of(2026, 12, 31)
        val clock = MutableClock(dec31)
        val vm = vm(decData, clock)
        runCurrent()
        vm.previousMonth(); runCurrent()
        clock.set(LocalDate.of(2027, 1, 1))
        advanceTimeBy(1_500)
        assertEquals(YearMonth.of(2026, 11), vm.ready().month)
        assertTrue(vm.ready().canGoToNextMonth)
    }

    @Test fun `if the clock moves backwards the view never shows a month that has not started`() = runTest {
        val clock = MutableClock(LocalDate.of(2027, 1, 5))
        val vm = vm(decData, clock)
        runCurrent()
        vm.previousMonth(); runCurrent() // Dec 2026
        clock.set(LocalDate.of(2026, 10, 15))
        advanceTimeBy(1_500)
        assertEquals(YearMonth.of(2026, 10), vm.ready().month)
    }

    @Test fun `past months show their own columns with current names`() = runTest {
        val data = TrackerData(
            habits = listOf(quran, ddia),
            links = mapOf(YearMonth.of(2026, 11) to listOf("quran"), dec to listOf("ddia")),
            completions = setOf(Completion(LocalDate.of(2026, 11, 3), "quran")),
        )
        val vm = vm(data, MutableClock(dec7))
        runCurrent()
        assertEquals(listOf(ddia), vm.ready().habits)
        vm.previousMonth(); runCurrent()
        assertEquals(listOf(quran), vm.ready().habits)
        assertEquals(setOf("quran"), vm.ready().days[2].completed)
    }

    // ---- first launch (002 R13) --------------------------------------------------------------

    private fun MonthViewModel.chips() = ready().setupChips.map { it.name to it.selected }

    @Test fun `002 AC17 - a fresh install starts with no habits and no suggestions`() = runTest {
        val vm = vm(TrackerData(), MutableClock(dec7))
        runCurrent()
        assertTrue(vm.ready().habits.isEmpty())
        assertTrue(vm.ready().library.isEmpty())
        assertTrue(vm.ready().setupChips.isEmpty())
    }

    @Test fun `002 AC18 - habits added during setup appear in its list, and a tap toggles them`() = runTest {
        val vm = vm(TrackerData(), MutableClock(dec7))
        runCurrent()
        assertNull(vm.createHabit("Read", link = true))
        assertNull(vm.createHabit("Walk", link = false))
        runCurrent()
        assertEquals(listOf("Read" to true, "Walk" to false), vm.chips())
        assertEquals(listOf("Read"), vm.ready().habits.map { it.name })

        // Switching a chip off keeps it in the list; switching it on again reuses the same habit.
        val read = vm.ready().setupChips.first().id
        assertNull(vm.toggleSetupChip(read)); runCurrent()
        assertEquals(listOf("Read" to false, "Walk" to false), vm.chips())
        assertNull(vm.toggleSetupChip(read)); runCurrent()
        assertEquals(listOf("Read" to true, "Walk" to false), vm.chips())
        assertEquals(2, vm.ready().library.size)
    }

    @Test fun `002 AC18 - a habit tracked instead from the setup sheet appears in its list`() = runTest {
        val vm = vm(TrackerData(habits = listOf(Habit("med", "Meditate"), Habit("run", "Run"))), MutableClock(dec7))
        runCurrent()
        assertTrue(vm.ready().setupChips.isEmpty()) // library habits aren't listed until added
        assertNull(vm.trackExisting("med")); runCurrent()
        assertEquals(listOf("Meditate" to true), vm.chips())
    }

    @Test fun `002 AC1 AC2 - create your own respects the track switch`() = runTest {
        val vm = vm(TrackerData(), MutableClock(dec7))
        runCurrent()
        assertEquals(HabitError.BlankName, vm.createHabit("  ", link = true))
        assertNull(vm.createHabit("Read", link = true))
        assertNull(vm.createHabit("Walk", link = false))
        runCurrent()
        assertEquals(listOf("Read"), vm.ready().habits.map { it.name })
        assertEquals(listOf("Read", "Walk"), vm.ready().library.map { it.name })
        assertEquals(HabitError.DuplicateName, vm.createHabit("walk ", link = true))
    }

    @Test fun `002 AC4 - track existing instead links the library habit`() = runTest {
        val vm = vm(TrackerData(habits = listOf(Habit("med", "Meditate"))), MutableClock(dec7))
        runCurrent()
        assertNull(vm.trackExisting("med"))
        runCurrent()
        assertEquals(listOf("Meditate"), vm.ready().habits.map { it.name })
        assertEquals(1, vm.ready().library.size)
        assertEquals(setOf("med"), vm.ready().linkedNow)
    }

    @Test fun `editing while data is still loading is rejected`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        assertEquals(HabitError.NotReady, vm.createHabit("Run", link = true))
        assertEquals(HabitError.NotReady, vm.toggleSetupChip("read"))
    }
}
