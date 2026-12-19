package com.example.habittracker.data

import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.Outcome
import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.IOException

sealed interface RepositoryState {
    data object Loading : RepositoryState
    data class Loaded(val data: TrackerData) : RepositoryState
    /** The stored data exists but could not be read. Nothing is ever written in this state. */
    data object LoadFailed : RepositoryState
}

/**
 * Owns the in-memory [TrackerData] and persists every change.
 *
 * Safety properties:
 *  - Mutations are rejected ([HabitError.NotReady]) until the stored data has loaded, so an early tap
 *    can never overwrite real data with a near-empty state.
 *  - If loading fails, writes stay disabled for good (until [reload]) for the same reason.
 *  - Mutations are atomic read-modify-write; saves are ordered and conflated (the latest state always
 *    wins, an in-flight save is never cancelled).
 *  - A failed save is surfaced via [saveFailed] and retried implicitly by the next change.
 *
 * [scope] must outlive the UI (an application scope) so a save started just before the user leaves
 * isn't cancelled with the ViewModel.
 */
class HabitRepository(
    private val store: HabitStore,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<RepositoryState>(RepositoryState.Loading)
    val state: StateFlow<RepositoryState> = _state.asStateFlow()

    private val _saveFailed = MutableStateFlow(false)
    val saveFailed: StateFlow<Boolean> = _saveFailed.asStateFlow()

    /** The data that was last written, or tried to be. A failed save counts too: it won't be retried by itself. */
    private val lastWrite = MutableStateFlow<TrackerData?>(null)

    private val lock = Any()

    init {
        scope.launch { loadAndPersist() }
    }

    fun reload() {
        if (_state.value != RepositoryState.LoadFailed) return
        _state.value = RepositoryState.Loading
        scope.launch { loadAndPersist() }
    }

    /** Applies [operation] atomically. Returns null on success, or why it was rejected. */
    fun apply(operation: (TrackerData) -> Outcome): HabitError? = synchronized(lock) {
        val current = (_state.value as? RepositoryState.Loaded)?.data ?: return HabitError.NotReady
        when (val outcome = operation(current)) {
            is Outcome.Failed -> outcome.error
            is Outcome.Ok -> {
                _state.value = RepositoryState.Loaded(outcome.data)
                null
            }
        }
    }

    /**
     * Waits until the latest change has been written, or failed to be (007 R7). For callers that can be stopped
     * soon after a change, such as the home screen widget. Returns at once while nothing has loaded.
     */
    suspend fun awaitSaved() {
        combine(_state, lastWrite) { state, written -> state !is RepositoryState.Loaded || state.data === written }
            .first { it }
    }

    private suspend fun loadAndPersist() {
        val loaded = try {
            store.load()
        } catch (e: IOException) {
            _state.value = RepositoryState.LoadFailed
            return
        }
        lastWrite.value = loaded
        _state.value = RepositoryState.Loaded(loaded)
        // Skip the just-loaded value (it's already on disk); save every later distinct change.
        // Skip by identity, not position: conflate() subscribes upstream asynchronously, so a change
        // made right after loading can already be the first value seen. drop(1) would lose that save.
        _state
            .filterIsInstance<RepositoryState.Loaded>()
            .map { it.data }
            .dropWhile { it === loaded }
            .conflate()
            .collect { data ->
                try {
                    store.save(data)
                    _saveFailed.value = false
                } catch (e: IOException) {
                    _saveFailed.value = true
                }
                lastWrite.value = data
            }
    }
}
