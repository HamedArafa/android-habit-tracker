package com.example.habittracker.widget

import com.example.habittracker.data.FileHabitStore
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.HabitStore
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.TrackerData
import com.example.habittracker.ui.MemoryStore
import com.example.habittracker.ui.MonthUiState
import com.example.habittracker.ui.MonthViewModel
import com.example.habittracker.ui.MutableClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.time.LocalDate
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class TodayWidgetTest {
    @get:Rule val folder = TemporaryFolder()

    private val dec19 = LocalDate.of(2026, 12, 19)
    private val dec = YearMonth.of(2026, 12)
    private val water = Habit("water", "Water")
    private val read = Habit("read", "Read")
    private val walk = Habit("walk", "Walk")

    /** December tracks Water, Read and Walk; only Read is ticked today. */
    private val december = TrackerData(
        habits = listOf(walk, water, read),
        links = mapOf(dec to listOf("water", "read", "walk")),
        completions = setOf(Completion(dec19, "read"), Completion(dec19.minusDays(1), "water")),
    )

    @Before fun setUp() = Dispatchers.setMain(StandardTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.loaded(data: TrackerData, store: HabitStore = MemoryStore(data)): HabitRepository {
        val repository = HabitRepository(store, backgroundScope)
        runCurrent()
        return repository
    }

    private fun HabitRepository.content(today: LocalDate = dec19) = TodayWidgetModel.content(state.value, today)

    private fun HabitRepository.tiles(today: LocalDate = dec19) =
        (content(today) as TodayWidgetContent.Tiles).tiles.map { it.name to it.done }

    @Test fun `007 AC1 - the tiles follow December's columns and show what is ticked today`() = runTest {
        assertEquals(listOf("Water" to false, "Read" to true, "Walk" to false), loaded(december).tiles())
    }

    @Test fun `007 AC2 - a tap ticks today, Month shows it, and a second tap unticks it`() = runTest {
        val repository = loaded(december)
        val month = MonthViewModel(repository, MutableClock(dec19), clockPollMillis = 1_000)
        month.uiState.launchIn(backgroundScope)
        runCurrent()

        assertNull(TodayWidgetModel.tick(repository, dec19, dec19, "water", done = true))
        runCurrent()
        assertEquals(listOf("Water" to true, "Read" to true, "Walk" to false), repository.tiles())
        val ready = month.uiState.value as MonthUiState.Ready
        assertEquals(setOf("water", "read"), ready.days.single { it.isToday }.completed) // today's row
        assertTrue(ready.days.single { it.date == dec19 }.completed.contains("water")) // the grid

        assertNull(TodayWidgetModel.tick(repository, dec19, dec19, "water", done = false))
        assertEquals(listOf("Water" to false, "Read" to true, "Walk" to false), repository.tiles())
    }

    @Test fun `007 AC3 - a tap can't tick a habit that December stopped tracking, or another day`() = runTest {
        val repository = loaded(december)
        repository.apply { HabitRules.unlink(it, dec19, dec, "water") }
        val before = repository.state.value
        assertEquals(HabitError.UnknownHabit, TodayWidgetModel.tick(repository, dec19, dec19, "water", done = true))
        // A day that the grid can't change any more without editing (004 R4) can't be changed from the widget either.
        assertEquals(HabitError.NotEditable, TodayWidgetModel.tick(repository, dec19, dec19.minusDays(3), "read", done = true))
        assertEquals(HabitError.NotEditable, TodayWidgetModel.tick(repository, dec19, dec19.plusDays(1), "read", done = true))
        assertEquals(before, repository.state.value)
    }

    @Test fun `a tap just before midnight counts for the day that was shown`() = runTest {
        val repository = loaded(december)
        assertNull(TodayWidgetModel.tick(repository, today = dec19.plusDays(1), day = dec19, id = "walk", done = true))
        assertTrue("walk" in (repository.state.value as RepositoryState.Loaded).data.completedOn(dec19))
        assertEquals(listOf("Water" to false, "Read" to false, "Walk" to false), repository.tiles(dec19.plusDays(1)))
    }

    @Test fun `007 AC4 - ticking, renaming and removing in the app show in the widget`() = runTest {
        val repository = loaded(december)
        repository.apply { HabitRules.setCompleted(it, dec19, dec19, "walk", true) }
        repository.apply { HabitRules.renameHabit(it, "read", "Read a book") }
        repository.apply { HabitRules.unlink(it, dec19, dec, "water") }
        assertEquals(listOf("Read a book" to true, "Walk" to true), repository.tiles())
        // A new habit is the last tile.
        repository.apply { HabitRules.createHabit(it, dec19, dec, "run", "Run") }
        assertEquals("Run" to false, repository.tiles().last())
    }

    @Test fun `007 AC5 - on 1 January the widget shows January's habits, carried over, with none ticked`() = runTest {
        val repository = loaded(december.copy(completions = setOf(Completion(LocalDate.of(2026, 12, 31), "water"))))
        val newYear = LocalDate.of(2027, 1, 1)
        val content = repository.content(newYear) as TodayWidgetContent.Tiles
        assertEquals(newYear, content.day) // "Today · Fri 1"
        assertEquals(listOf("Water" to false, "Read" to false, "Walk" to false), repository.tiles(newYear))
        assertEquals(listOf("Water" to true, "Read" to false, "Walk" to false), repository.tiles(LocalDate.of(2026, 12, 31)))
    }

    @Test fun `007 R3 - the widget's alarm is the first moment of the next day, also when a clock change skips midnight`() {
        val cairo = ZoneId.of("Africa/Cairo")
        assertEquals(
            LocalDate.of(2027, 1, 1).atStartOfDay(cairo).toInstant().toEpochMilli(),
            TodayWidgetModel.nextDayStarts(LocalDate.of(2026, 12, 31), cairo),
        )
        // In Santiago the clocks went from 00:00 to 01:00 on 7 September 2025: that day started at 01:00.
        val santiago = ZoneId.of("America/Santiago")
        val alarm = Instant.ofEpochMilli(TodayWidgetModel.nextDayStarts(LocalDate.of(2025, 9, 6), santiago))
        assertEquals(LocalDate.of(2025, 9, 7), alarm.atZone(santiago).toLocalDate())
        assertEquals(LocalDate.of(2025, 9, 6), alarm.minusMillis(1).atZone(santiago).toLocalDate())
    }

    @Test fun `007 AC6 - with nothing to tick the widget says why`() = runTest {
        assertEquals(TodayWidgetContent.Empty(EmptyReason.NoHabits, dec), loaded(TrackerData()).content())
        val archived = december.copy(links = mapOf(dec to emptyList()))
        assertEquals(TodayWidgetContent.Empty(EmptyReason.NoneTracked, dec), loaded(archived).content())
        // Only habits that November tracks: December carries them over, so there is something to tick.
        val november = december.copy(links = mapOf(dec.minusMonths(1) to listOf("read")))
        assertEquals(listOf("Read" to true), loaded(november).tiles())
    }

    @Test fun `007 R8 - while loading only the title shows, and data that can't be read opens the app`() = runTest {
        val unreadable = object : HabitStore {
            override suspend fun load(): TrackerData = throw IOException("broken")
            override suspend fun save(data: TrackerData) = Unit
        }
        assertEquals(TodayWidgetContent.Loading(dec19), TodayWidgetModel.content(RepositoryState.Loading, dec19))
        assertEquals(TodayWidgetContent.Empty(EmptyReason.LoadFailed, dec), loaded(TrackerData(), unreadable).content())
        assertEquals(HabitError.NotReady, TodayWidgetModel.tick(loaded(TrackerData(), unreadable), dec19, dec19, "read", true))
    }

    @Test fun `007 AC7 - a tick from the widget is on disk when it is done, and there after a restart`() = runTest {
        val file = folder.root.resolve("habits.json")
        FileHabitStore(file).save(december)
        val repository = HabitRepository(FileHabitStore(file), backgroundScope)
        repository.state.first { it is RepositoryState.Loaded }
        TodayWidgetModel.tick(repository, dec19, dec19, "walk", done = true)
        repository.awaitSaved()
        val restarted = HabitRepository(FileHabitStore(file), backgroundScope)
        restarted.state.first { it is RepositoryState.Loaded }
        assertEquals(listOf("Water" to false, "Read" to true, "Walk" to true), restarted.tiles())
    }

    @Test fun `007 R7 - waiting for the save also ends when the save fails`() = runTest {
        val release = CompletableDeferred<Unit>()
        val failing = object : HabitStore {
            override suspend fun load() = december
            override suspend fun save(data: TrackerData) {
                release.await()
                throw IOException("disk full")
            }
        }
        val repository = loaded(december, failing)
        TodayWidgetModel.tick(repository, dec19, dec19, "walk", done = true)
        val waiting = async { repository.awaitSaved() }
        runCurrent()
        assertFalse(waiting.isCompleted) // still writing
        release.complete(Unit)
        runCurrent()
        assertTrue(waiting.isCompleted)
        assertTrue(repository.saveFailed.value) // the app's banner
    }

    @Test fun `007 AC8 - two tiles in a row at 2 and 3 cells, three at 4, four at 5`() {
        // Widths of 2 to 5 cells on the canvas's 390dp phone, and on the smallest common grid.
        for ((width, tiles) in listOf(171 to 2, 260 to 2, 350 to 3, 440 to 4, 110 to 2, 180 to 2, 250 to 2, 320 to 3)) {
            assertEquals("$width dp", tiles, TodayWidgetModel.tilesPerRow(width))
        }
        assertEquals(TodayWidgetModel.MAX_TILES_PER_ROW, TodayWidgetModel.tilesPerRow(2_000))
    }

    @Test fun `007 R8 R10 - the title shortens and the emblem goes only when the widget is small`() {
        assertTrue(TodayWidgetModel.hasShortTitle(171))
        assertFalse(TodayWidgetModel.hasShortTitle(260))
        assertTrue(TodayWidgetModel.showsEmblem(176)) // 2 × 2 on the canvas: the line still fits
        assertFalse(TodayWidgetModel.showsEmblem(110))
    }
}
