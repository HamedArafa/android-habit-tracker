package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

/** What a removal did, so the snackbar can describe it and Undo can reverse it (003 R9). */
data class Unlinked(
    val id: String,
    val name: String,
    val month: YearMonth,
    val checkmarksKept: Int,
    /** Its column before removing, so Undo puts it back where it was. */
    val position: Int,
)

sealed interface MonthHabitsUiState {
    data object Loading : MonthHabitsUiState
    data object LoadFailed : MonthHabitsUiState
    data class Ready(
        /** Always the current month: linking only applies to it (002 R11). */
        val month: YearMonth,
        /** In column order. */
        val linked: List<HabitRow>,
        /** Every other library habit, in creation order. */
        val library: List<HabitRow>,
        val saveFailed: Boolean,
    ) : MonthHabitsUiState
}

/** The "<Month> habits" screen: which library habits the current month tracks (003 R8). */
class MonthHabitsViewModel(
    private val repository: HabitRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    clockPollMillis: Long = 30_000,
) : ViewModel() {

    val uiState: StateFlow<MonthHabitsUiState> = combine(
        repository.state,
        repository.saveFailed,
        todayFlow(clock, clockPollMillis),
    ) { repoState, saveFailed, today ->
        when (repoState) {
            RepositoryState.Loading -> MonthHabitsUiState.Loading
            RepositoryState.LoadFailed -> MonthHabitsUiState.LoadFailed
            is RepositoryState.Loaded -> buildReady(repoState.data, saveFailed, today)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthHabitsUiState.Loading)

    private fun today() = LocalDate.now(clock)

    fun link(id: String): HabitError? {
        val today = today()
        return repository.apply { HabitRules.link(it, today, YearMonth.from(today), id) }
    }

    /** Removes from the current month. Returns what the snackbar needs, or null if nothing changed. */
    fun unlink(id: String): Unlinked? {
        val today = today()
        val month = YearMonth.from(today)
        var result: Unlinked? = null
        repository.apply { data ->
            HabitRules.unlink(data, today, month, id).also {
                val habit = data.libraryHabit(id)
                if (habit != null && data.isLinked(month, id)) {
                    result = Unlinked(id, habit.name, month, data.checkmarks(id, month), data.linkedIds(month).indexOf(id))
                }
            }
        }
        return result
    }

    /** Undo of a removal: only while [Unlinked.month] is still the current month (002 edge case). */
    fun undoUnlink(unlinked: Unlinked): HabitError? {
        val today = today()
        return repository.apply { HabitRules.link(it, today, unlinked.month, unlinked.id, unlinked.position) }
    }

    fun retryLoad() = repository.reload()

    private fun buildReady(data: TrackerData, saveFailed: Boolean, today: LocalDate): MonthHabitsUiState.Ready {
        val month = YearMonth.from(today)
        return MonthHabitsUiState.Ready(
            month = month,
            linked = data.habitsFor(month).filterNot { it.archived }.map { HabitRow(it, data.statusOf(it.id, today)) },
            library = data.library.filterNot { data.isLinked(month, it.id) }.map { HabitRow(it, data.statusOf(it.id, today)) },
            saveFailed = saveFailed,
        )
    }
}
