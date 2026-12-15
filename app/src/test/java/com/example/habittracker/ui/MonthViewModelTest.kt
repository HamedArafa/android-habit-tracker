package com.example.habittracker.ui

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
        val repo = HabitRepository(MemoryStore(data), backgroundScope)
        val viewModel = MonthViewModel(repo, clock, clockPollMillis = 1_000)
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
        assertEquals((5..7).map { dec.atDay(it) }, days.filter { it.isEditable }.map { it.date })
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

    @Test fun `toggling an older or future day is ignored`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        runCurrent()
        vm.setCompleted(dec7.minusDays(3), "quran", true)
        vm.setCompleted(dec7.plusDays(1), "quran", true)
        runCurrent()
        assertTrue(vm.ready().days.all { it.completed.isEmpty() })
    }

    @Test fun `midnight rollover moves the editable days without reopening the app`() = runTest {
        val clock = MutableClock(dec7, hour = 23)
        val vm = vm(decData, clock)
        runCurrent()
        assertEquals((5..7).map { dec.atDay(it) }, vm.ready().days.filter { it.isEditable }.map { it.date })

        clock.set(dec7.plusDays(1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals((6..8).map { dec.atDay(it) }, vm.ready().days.filter { it.isEditable }.map { it.date })
        assertEquals(dec7.plusDays(1), vm.ready().today)
        // a late tap on the day that just became the fourth is rejected by the rules
        vm.setCompleted(dec.atDay(5), "quran", true)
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

    @Test fun `003 AC8 - an empty current month says whether the library has habits`() = runTest {
        val empty = vm(TrackerData(), MutableClock(dec7))
        val unlinked = vm(TrackerData(habits = listOf(quran)), MutableClock(dec7))
        runCurrent()
        assertTrue(empty.ready().active.isEmpty() && empty.ready().libraryIsEmpty)
        assertTrue(unlinked.ready().active.isEmpty() && !unlinked.ready().libraryIsEmpty)
    }

    @Test fun `003 AC22 AC23 - a removed habit's checkmarks show again when the month has ended`() = runTest {
        val data = TrackerData(
            habits = listOf(quran, ddia),
            links = mapOf(dec to emptyList()),
            completions = setOf(Completion(dec7, "quran")),
        )
        val clock = MutableClock(LocalDate.of(2026, 12, 31))
        val vm = vm(data, clock)
        runCurrent()
        assertTrue(vm.ready().habits.isEmpty())
        clock.set(LocalDate.of(2027, 1, 1))
        advanceTimeBy(1_500)
        assertTrue(vm.ready().habits.isEmpty()) // January
        vm.previousMonth(); runCurrent()
        assertEquals(listOf(quran), vm.ready().habits)
        assertEquals(setOf("quran"), vm.ready().days[6].completed)
    }

    @Test fun `opening the month's habits goes back to the current month`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        runCurrent()
        vm.previousMonth(); runCurrent()
        vm.showCurrentMonth(); runCurrent()
        assertEquals(dec, vm.ready().month)
    }

    @Test fun `an archived habit left in the current month by a clock change is shown but can't be ticked`() = runTest {
        val vm = vm(decData.copy(habits = listOf(quran.copy(archived = true), ddia)), MutableClock(dec7))
        runCurrent()
        assertEquals(listOf("Quran", "DDIA"), vm.ready().habits.map { it.name })
        assertEquals(listOf(ddia), vm.ready().active)
        vm.setCompleted(dec7, "quran", true); runCurrent()
        assertEquals(emptySet<String>(), vm.ready().todayDone)
        assertFalse(vm.ready().canTick(vm.ready().days[6], quran.copy(archived = true)))
        vm.startEditing(); runCurrent() // 004 R13: every column can be ticked
        assertTrue(vm.ready().canTick(vm.ready().days[6], quran.copy(archived = true)))
        vm.setCompleted(dec7, "quran", true); runCurrent()
        assertEquals(setOf("quran"), vm.ready().todayDone)
    }

    @Test fun `004 AC10 - editing the current month opens its days up to today`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        runCurrent()
        assertFalse(vm.ready().isEditing)
        vm.startEditing(); runCurrent()
        assertTrue(vm.ready().isEditing)
        assertEquals((1..7).map { dec.atDay(it) }, vm.ready().days.filter { it.isEditable }.map { it.date })
        vm.setCompleted(dec.atDay(1), "quran", true)
        vm.setCompleted(dec.atDay(8), "quran", true)
        runCurrent()
        assertEquals(listOf(dec.atDay(1)), vm.ready().days.filter { it.completed.isNotEmpty() }.map { it.date })
        vm.stopEditing(); runCurrent()
        assertFalse(vm.ready().isEditing)
        vm.setCompleted(dec.atDay(1), "quran", false); runCurrent()
        assertEquals(setOf("quran"), vm.ready().days[0].completed)
    }

    @Test fun `004 AC14 - opening another month ends editing`() = runTest {
        val nov = YearMonth.of(2026, 11)
        val vm = vm(decData, MutableClock(dec7))
        runCurrent()
        vm.previousMonth(); vm.startEditing(); runCurrent()
        assertTrue(vm.ready().isEditing && vm.ready().month == nov)
        vm.nextMonth(); runCurrent()
        assertFalse(vm.ready().isEditing)
        vm.previousMonth(); runCurrent()
        assertEquals(nov, vm.ready().month)
        assertFalse(vm.ready().isEditing)

        // "Choose habits for December" on Habits also opens another month.
        vm.startEditing(); vm.showCurrentMonth(); runCurrent()
        assertEquals(dec, vm.ready().month)
        assertNull(vm.editing.value)
    }

    @Test fun `trying to go past the current month doesn't end editing`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        runCurrent()
        vm.startEditing(); vm.nextMonth(); vm.showCurrentMonth(); runCurrent()
        assertTrue(vm.ready().isEditing)
    }

    @Test fun `a month being edited stays on screen when the next one starts`() = runTest {
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val vm = vm(decData, clock)
        runCurrent()
        vm.startEditing(); runCurrent()
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(dec, vm.ready().month)
        assertTrue(vm.ready().isEditing && !vm.ready().isCurrentMonth)
        vm.stopEditing(); runCurrent()
        assertEquals(dec, vm.ready().month) // Done doesn't jump either
        vm.nextMonth(); runCurrent()
        assertTrue(vm.ready().isCurrentMonth)
    }

    @Test fun `after Done the current month is followed again`() = runTest {
        val clock = MutableClock(LocalDate.of(2026, 12, 31), hour = 23)
        val vm = vm(decData, clock)
        runCurrent()
        vm.startEditing(); vm.stopEditing()
        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(YearMonth.of(2027, 1), vm.ready().month)
    }

    @Test fun `004 AC9 - the last days of the month before are editable on the 1st`() = runTest {
        val vm = vm(decData, MutableClock(LocalDate.of(2027, 1, 1)))
        runCurrent()
        vm.previousMonth(); runCurrent()
        assertEquals(listOf(30, 31), vm.ready().days.filter { it.isEditable }.map { it.date.dayOfMonth })
        assertFalse(vm.ready().isEditing)
    }

    @Test fun `ticking while data is still loading is ignored`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        vm.setCompleted(dec7, "quran", true)
        runCurrent()
        assertEquals(emptySet<String>(), vm.ready().todayDone)
    }

    @Test fun `003 AC1 - the app opens on Habits until the library has a habit`() {
        assertEquals(Screen.Habits, startScreen(TrackerData()))
        assertEquals(Screen.Habits, startScreen(TrackerData(habits = listOf(quran.copy(archived = true)))))
        assertEquals(Screen.Month, startScreen(TrackerData(habits = listOf(quran))))
    }

    // ---- completion percentages (005 R6, R9, R10) --------------------------------------------

    private val nov = YearMonth.of(2026, 11)

    /** Quran ticked on [quranDays] and DDIA on [ddiaDays] of [month], which tracks both. */
    private fun ticked(month: YearMonth, quranDays: Iterable<Int>, ddiaDays: Iterable<Int> = emptyList()) = TrackerData(
        habits = listOf(quran, ddia),
        links = mapOf(month to listOf("quran", "ddia")),
        completions = (quranDays.map { Completion(month.atDay(it), "quran") } + ddiaDays.map { Completion(month.atDay(it), "ddia") }).toSet(),
    )

    private fun TestScope.completionOn(day: LocalDate, data: TrackerData): Map<String, Int>? {
        val vm = vm(data, MutableClock(day))
        runCurrent()
        return vm.ready().completion
    }

    @Test fun `005 AC11 - the percentage counts finished days and ticking today doesn't change it`() = runTest {
        val vm = vm(ticked(dec, listOf(3, 9), listOf(1, 2, 5, 8, 14)), MutableClock(dec.atDay(15)))
        runCurrent()
        assertEquals(mapOf("quran" to 14, "ddia" to 36), vm.ready().completion)
        vm.setCompleted(dec.atDay(15), "quran", true); runCurrent()
        assertEquals(setOf("quran"), vm.ready().todayDone)
        assertEquals(mapOf("quran" to 14, "ddia" to 36), vm.ready().completion)
    }

    @Test fun `005 AC11 - today counts once it is yesterday`() = runTest {
        val clock = MutableClock(dec.atDay(15), hour = 23)
        val vm = vm(ticked(dec, listOf(3, 9, 15)), clock)
        runCurrent()
        assertEquals(14, vm.ready().completion!!["quran"]) // 2 of 14
        clock.set(dec.atDay(16), hour = 0)
        advanceTimeBy(1_500)
        assertEquals(20, vm.ready().completion!!["quran"]) // 3 of 15
    }

    @Test fun `005 AC12 - a past month counts all its days`() = runTest {
        fun TestScope.november(data: TrackerData): Map<String, Int>? {
            val vm = vm(data, MutableClock(dec.atDay(1)))
            runCurrent(); vm.previousMonth(); runCurrent()
            assertEquals(nov, vm.ready().month)
            return vm.ready().completion
        }
        assertEquals(mapOf("quran" to 90, "ddia" to 0), november(ticked(nov, 1..27)))
        assertEquals(mapOf("quran" to 100, "ddia" to 3), november(ticked(nov, 1..30, listOf(30))))
    }

    @Test fun `005 AC13 - there is no percentage on the 1st, and one from the 2nd`() = runTest {
        assertNull(completionOn(dec.atDay(1), ticked(dec, emptyList())))
        assertNull(completionOn(dec.atDay(1), ticked(dec, listOf(1))))
        assertEquals(mapOf("quran" to 100, "ddia" to 0), completionOn(dec.atDay(2), ticked(dec, listOf(1))))
    }

    @Test fun `005 AC14 - editing a past month changes that habit's percentage at once`() = runTest {
        val vm = vm(ticked(nov, 1..27, 1..3), MutableClock(dec.atDay(15)))
        runCurrent(); vm.previousMonth(); vm.startEditing(); runCurrent()
        assertEquals(mapOf("quran" to 90, "ddia" to 10), vm.ready().completion)
        vm.setCompleted(nov.atDay(28), "quran", true); runCurrent()
        assertEquals(mapOf("quran" to 93, "ddia" to 10), vm.ready().completion)
        vm.setCompleted(nov.atDay(28), "quran", false); runCurrent()
        assertEquals(mapOf("quran" to 90, "ddia" to 10), vm.ready().completion)
    }

    @Test fun `005 AC15 - a habit created later is still counted from the 1st`() = runTest {
        assertEquals(7, completionOn(dec.atDay(15), ticked(dec, listOf(14)))!!["quran"])
    }

    @Test fun `005 R6 - days after a clock moved back don't count, and an archived column does`() = runTest {
        assertEquals(50, completionOn(dec.atDay(3), ticked(dec, listOf(1, 3, 4, 20)))!!["quran"]) // 1 of 2
        val archived = ticked(nov, 1..15).copy(habits = listOf(quran.copy(archived = true), ddia))
        val vm = vm(archived, MutableClock(dec.atDay(15)))
        runCurrent(); vm.previousMonth(); runCurrent()
        assertEquals(50, vm.ready().completion!!["quran"])
    }
}
