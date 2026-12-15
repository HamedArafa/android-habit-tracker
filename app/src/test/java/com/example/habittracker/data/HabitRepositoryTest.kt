package com.example.habittracker.data

import com.example.habittracker.domain.Completion
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.Outcome
import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth

class HabitRepositoryTest {
    private val today = LocalDate.of(2026, 12, 7)
    private val seed = TrackerData(habits = listOf(Habit("a", "Quran")), links = mapOf(YearMonth.of(2026, 12) to listOf("a")))

    private class FakeStore(
        var stored: TrackerData = TrackerData(),
        var loadError: IOException? = null,
        var gate: CompletableDeferred<Unit>? = null,
    ) : HabitStore {
        val saves = mutableListOf<TrackerData>()
        var saveError: IOException? = null
        override suspend fun load(): TrackerData {
            gate?.await()
            loadError?.let { throw it }
            return stored
        }
        override suspend fun save(data: TrackerData) {
            saveError?.let { throw it }
            saves += data
            stored = data
        }
    }

    private fun TestScope.repo(store: FakeStore) = HabitRepository(store, backgroundScope)

    private fun HabitRepository.tick(habit: String = "a", on: Boolean = true) =
        apply { HabitRules.setCompleted(it, today, today, habit, on) }

    private fun HabitRepository.data() = (state.value as RepositoryState.Loaded).data

    private fun HabitRepository.create(id: String, name: String) {
        apply { HabitRules.createHabit(it, id, name) }
        apply { HabitRules.link(it, today, YearMonth.from(today), id) }
    }

    @Test fun `loads stored data`() = runTest {
        val repo = repo(FakeStore(seed))
        runCurrent()
        assertEquals(RepositoryState.Loaded(seed), repo.state.value)
    }

    @Test fun `loading does not trigger a save`() = runTest {
        val store = FakeStore(seed)
        repo(store)
        runCurrent()
        assertTrue(store.saves.isEmpty())
    }

    @Test fun `mutations before load completes are rejected and cannot clobber stored data`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val store = FakeStore(seed, gate = gate)
        val repo = repo(store)
        runCurrent()
        assertEquals(RepositoryState.Loading, repo.state.value)
        assertEquals(HabitError.NotReady, repo.tick())
        gate.complete(Unit)
        runCurrent()
        assertTrue(store.saves.isEmpty())
        assertEquals(RepositoryState.Loaded(seed), repo.state.value)
    }

    @Test fun `successful mutation is persisted`() = runTest {
        val store = FakeStore(seed)
        val repo = repo(store)
        runCurrent()
        assertEquals(null, repo.tick())
        runCurrent()
        assertEquals(seed.copy(completions = setOf(Completion(today, "a"))), store.stored)
    }

    @Test fun `a mutation made the instant loading finishes is still persisted`() = runTest {
        val store = FakeStore(seed)
        val repo = repo(store)
        // Resumed as soon as the state becomes Loaded, i.e. before the saver has subscribed upstream.
        backgroundScope.launch {
            repo.state.first { it is RepositoryState.Loaded }
            repo.tick()
        }
        runCurrent()
        assertEquals(seed.copy(completions = setOf(Completion(today, "a"))), store.stored)
    }

    @Test fun `rejected mutation changes and saves nothing`() = runTest {
        val store = FakeStore(seed)
        val repo = repo(store)
        runCurrent()
        assertEquals(HabitError.UnknownHabit, repo.tick("zzz"))
        runCurrent()
        assertTrue(store.saves.isEmpty())
        assertEquals(RepositoryState.Loaded(seed), repo.state.value)
    }

    @Test fun `a mutation that results in equal data is not saved again`() = runTest {
        val store = FakeStore(seed)
        val repo = repo(store)
        runCurrent()
        repo.tick(); runCurrent()
        repo.tick(); runCurrent()
        assertEquals(1, store.saves.size)
    }

    @Test fun `rapid changes end with the latest state persisted`() = runTest {
        val store = FakeStore(seed)
        val repo = repo(store)
        runCurrent()
        repo.create("b", "DDIA")
        repo.tick("a")
        repo.tick("b")
        runCurrent()
        assertEquals(repo.data(), store.stored)
    }

    @Test fun `load failure disables writes entirely and surfaces the failure`() = runTest {
        val store = FakeStore(seed, loadError = IOException("disk"))
        val repo = repo(store)
        runCurrent()
        assertEquals(RepositoryState.LoadFailed, repo.state.value)
        assertEquals(HabitError.NotReady, repo.tick())
        runCurrent()
        assertTrue(store.saves.isEmpty())
    }

    @Test fun `reload recovers after a load failure`() = runTest {
        val store = FakeStore(seed, loadError = IOException("disk"))
        val repo = repo(store)
        runCurrent()
        store.loadError = null
        repo.reload()
        runCurrent()
        assertEquals(RepositoryState.Loaded(seed), repo.state.value)
        assertEquals(null, repo.tick())
        runCurrent()
        assertEquals(1, store.saves.size)
    }

    @Test fun `save failure is flagged then cleared by the next successful save`() = runTest {
        val store = FakeStore(seed)
        val repo = repo(store)
        runCurrent()
        store.saveError = IOException("full")
        repo.tick(); runCurrent()
        assertTrue(repo.saveFailed.value)
        // in-memory state is still correct
        assertEquals(setOf(Completion(today, "a")), repo.data().completions)

        store.saveError = null
        repo.tick(on = false); runCurrent()
        assertFalse(repo.saveFailed.value)
        assertEquals(repo.data(), store.stored)
    }

    @Test fun `each operation sees the result of the previous one`() = runTest {
        val repo = repo(FakeStore(seed))
        runCurrent()
        repo.create("b", "DDIA")
        repo.create("c", "Run")
        val habits = repo.data().habitsFor(YearMonth.of(2026, 12))
        assertEquals(listOf("a", "b", "c"), habits.map { it.id })
        assertEquals(HabitError.BlankName, repo.apply { Outcome.Failed(HabitError.BlankName) })
    }
}
