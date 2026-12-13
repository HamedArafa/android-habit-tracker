package com.example.habittracker.ui

import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.HabitStore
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
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class HabitViewModelTest {
    private val quran = Habit("quran", "Quran")
    private val ddia = Habit("ddia", "DDIA")
    private val dec7 = LocalDate.of(2026, 12, 7)
    private val decData = TrackerData(plans = mapOf(YearMonth.of(2026, 12) to listOf(quran, ddia)))

    private class MutableClock(date: LocalDate, hour: Int = 12) : Clock() {
        private var now: Instant = date.atTime(hour, 0).toInstant(ZoneOffset.UTC)
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId?): Clock = this
        override fun instant(): Instant = now
        fun set(date: LocalDate, hour: Int = 12) {
            now = date.atTime(hour, 0).toInstant(ZoneOffset.UTC)
        }
    }

    private class MemoryStore(var data: TrackerData) : HabitStore {
        override suspend fun load() = data
        override suspend fun save(data: TrackerData) { this.data = data }
    }

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.vm(
        data: TrackerData,
        clock: MutableClock,
    ): HabitViewModel {
        val ids = generateSequence(1) { it + 1 }.map { "id$it" }.iterator()
        val repo = HabitRepository(MemoryStore(data), backgroundScope)
        val viewModel = HabitViewModel(repo, clock, idGenerator = { ids.next() }, clockPollMillis = 1_000)
        viewModel.uiState.launchIn(backgroundScope) // keep the WhileSubscribed upstream alive
        return viewModel
    }

    private fun HabitViewModel.ready() = uiState.value as HabitUiState.Ready

    @Test fun `starts loading then shows data`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        assertEquals(HabitUiState.Loading, vm.uiState.value)
        runCurrent()
        assertTrue(vm.uiState.value is HabitUiState.Ready)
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

    @Test fun `toggle today is applied and shows in state`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        runCurrent()
        vm.setCompleted(dec7, "quran", true)
        runCurrent()
        assertEquals(setOf("quran"), vm.ready().days.single { it.isToday }.completed)
        vm.setCompleted(dec7, "quran", false)
        runCurrent()
        assertEquals(emptySet<String>(), vm.ready().days.single { it.isToday }.completed)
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
        assertEquals(YearMonth.of(2026, 12), vm.ready().month)

        clock.set(LocalDate.of(2027, 1, 1), hour = 0)
        advanceTimeBy(1_500)
        val ready = vm.ready()
        assertEquals(YearMonth.of(2027, 1), ready.month)
        assertEquals(listOf(quran, ddia), ready.habits)
        assertTrue(ready.days.all { it.completed.isEmpty() })
        assertTrue(ready.canEditHabits)
    }

    @Test fun `navigation goes back freely but never into the future`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        runCurrent()
        assertFalse(vm.ready().canGoToNextMonth)

        vm.nextMonth(); runCurrent()
        assertEquals(YearMonth.of(2026, 12), vm.ready().month)

        vm.previousMonth(); runCurrent()
        assertEquals(YearMonth.of(2026, 11), vm.ready().month)
        assertTrue(vm.ready().canGoToNextMonth)
        assertFalse(vm.ready().canEditHabits)
        assertFalse(vm.ready().isCurrentMonth)
        assertTrue(vm.ready().days.none { it.isEditable })

        vm.previousMonth(); runCurrent()
        assertEquals(YearMonth.of(2026, 10), vm.ready().month)
        vm.nextMonth(); vm.nextMonth(); runCurrent()
        assertEquals(YearMonth.of(2026, 12), vm.ready().month)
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

    @Test fun `past months show their own history`() = runTest {
        val data = TrackerData(
            plans = mapOf(YearMonth.of(2026, 11) to listOf(quran), YearMonth.of(2026, 12) to listOf(ddia)),
            completions = setOf(Completion(LocalDate.of(2026, 11, 3), "quran")),
        )
        val vm = vm(data, MutableClock(dec7))
        runCurrent()
        assertEquals(listOf(ddia), vm.ready().habits)
        vm.previousMonth(); runCurrent()
        assertEquals(listOf(quran), vm.ready().habits)
        assertEquals(setOf("quran"), vm.ready().days[2].completed)
    }

    @Test fun `add rename remove flow through to state and report errors`() = runTest {
        val vm = vm(TrackerData(), MutableClock(dec7))
        runCurrent()
        assertTrue(vm.ready().habits.isEmpty())

        assertEquals(HabitError.BlankName, vm.addHabit("  "))
        assertEquals(null, vm.addHabit(" Run "))
        runCurrent()
        assertEquals(listOf("Run"), vm.ready().habits.map { it.name })
        val id = vm.ready().habits.single().id
        assertEquals(HabitError.DuplicateName, vm.addHabit("run"))

        assertEquals(null, vm.renameHabit(id, "Swim"))
        runCurrent()
        assertEquals("Swim", vm.ready().habits.single().name)

        vm.setCompleted(dec7, id, true)
        runCurrent()
        assertEquals(setOf(id), vm.ready().days.single { it.isToday }.completed)
        assertEquals(null, vm.removeHabit(id))
        runCurrent()
        assertTrue(vm.ready().habits.isEmpty())
        assertTrue(vm.ready().days.all { it.completed.isEmpty() })
        assertEquals(HabitError.UnknownHabit, vm.removeHabit(id))
    }

    @Test fun `editing while data is still loading is rejected`() = runTest {
        val vm = vm(decData, MutableClock(dec7))
        assertEquals(HabitError.NotReady, vm.addHabit("Run"))
    }
}
