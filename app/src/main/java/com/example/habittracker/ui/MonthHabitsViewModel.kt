package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.Outcome
import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.flow.MutableStateFlow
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
        /** The current month, or the past month being edited (004 R6). */
        val month: YearMonth,
        val currentMonth: YearMonth,
        /** In column order. */
        val linked: List<HabitRow>,
        /** Every other library habit, in creation order. */
        val library: List<HabitRow>,
        val saveFailed: Boolean,
    ) : MonthHabitsUiState {
        val isPast: Boolean get() = month < currentMonth
    }
}

/**
 * The "<Month> habits" screen: which library habits a month tracks (003 R8). That is the month in
 * [editing], which is [MonthViewModel.editing], or else the current month (004 R6).
 */
class MonthHabitsViewModel(
    private val repository: HabitRepository,
    private val editing: StateFlow<YearMonth?> = MutableStateFlow(null),
    private val clock: Clock = Clock.systemDefaultZone(),
    clockPollMillis: Long = 30_000,
) : ViewModel() {

    val uiState: StateFlow<MonthHabitsUiState> = combine(
        repository.state,
        repository.saveFailed,
        editing,
        todayFlow(clock, clockPollMillis),
    ) { repoState, saveFailed, editing, today ->
        when (repoState) {
            RepositoryState.Loading -> MonthHabitsUiState.Loading
            RepositoryState.LoadFailed -> MonthHabitsUiState.LoadFailed
            is RepositoryState.Loaded -> buildReady(repoState.data, saveFailed, monthFor(editing, today), today)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthHabitsUiState.Loading)

    private fun today() = LocalDate.now(clock)

    /** A clock that moved back can leave a month that hasn't started in [editing]; it isn't shown. */
    private fun monthFor(editing: YearMonth?, today: LocalDate): YearMonth {
        val current = YearMonth.from(today)
        return editing?.takeIf { it < current } ?: current
    }

    fun link(id: String): HabitError? {
        val today = today()
        return repository.apply { HabitRules.link(it, today, monthFor(editing.value, today), id, editing.value) }
    }

    /** Removes from the month on screen. Returns what the snackbar needs, or null if nothing changed. */
    fun unlink(id: String): Unlinked? {
        val today = today()
        val month = monthFor(editing.value, today)
        var result: Unlinked? = null
        repository.apply { data ->
            HabitRules.unlink(data, today, month, id, editing.value).also { outcome ->
                val columns = data.columnsFor(month, YearMonth.from(today))
                val position = columns.indexOfFirst { it.id == id }
                if (outcome is Outcome.Ok && position >= 0) {
                    result = Unlinked(id, columns[position].name, month, data.checkmarks(id, month), position)
                }
            }
        }
        return result
    }

    /** Undo of a removal: only while [Unlinked.month] can still be changed (002 edge case, 004 R12). */
    fun undoUnlink(unlinked: Unlinked): HabitError? {
        val today = today()
        return repository.apply {
            HabitRules.undoUnlink(it, today, unlinked.month, unlinked.id, unlinked.position, editing.value)
        }
    }

    fun retryLoad() = repository.reload()

    private fun buildReady(data: TrackerData, saveFailed: Boolean, month: YearMonth, today: LocalDate): MonthHabitsUiState.Ready {
        val current = YearMonth.from(today)
        val isPast = month < current
        val columns = data.columnsFor(month, current)
        val columnIds = columns.mapTo(HashSet()) { it.id }
        fun row(habit: Habit) = HabitRow(
            habit,
            if (isPast) data.statusInPast(month, habit.id, habit.id in columnIds, today) else data.statusOf(habit.id, today),
        )
        return MonthHabitsUiState.Ready(
            month = month,
            currentMonth = current,
            // A past month can have archived habits. In the current one they can't be changed here (003 F6).
            linked = columns.filter { isPast || !it.archived }.map(::row),
            library = data.library.filterNot { it.id in columnIds }.map(::row),
            saveFailed = saveFailed,
        )
    }
}
