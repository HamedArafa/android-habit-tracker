package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.DeletedHabit
import com.example.habittracker.domain.Habit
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
import java.util.UUID

sealed interface HabitsUiState {
    data object Loading : HabitsUiState
    data object LoadFailed : HabitsUiState
    data class Ready(
        /** The current month, for subtitles and for "Add to <month>". The library itself has no month. */
        val month: YearMonth,
        /** Every library habit, in creation order, so rows never move (003 R5). */
        val rows: List<HabitRow>,
        val archived: List<HabitRow>,
        /** Every habit, for checking names; see [HabitRules.nameProblem]. */
        val names: List<Habit>,
        /** Habits with a checkmark in any month: these are archived, the others deleted (004 R9). */
        val usedIds: Set<String>,
        val saveFailed: Boolean,
    ) : HabitsUiState {
        /** The library has habits but the current month has none (003 R12). */
        val monthIsEmpty: Boolean get() = rows.isNotEmpty() && rows.none { it.inUse }
    }
}

sealed interface CreateResult {
    data class Created(val habit: Habit) : CreateResult
    data class Rejected(val error: HabitError) : CreateResult
}

/** The habit last added with the New habit sheet, for the snackbar after it closes (004 R8). */
data class Added(val habit: Habit, val restored: Boolean)

/** The Habits screen: the library. Creating, renaming, archiving, deleting and restoring happen only here (003 R6). */
class HabitsViewModel(
    private val repository: HabitRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    clockPollMillis: Long = 30_000,
) : ViewModel() {

    val uiState: StateFlow<HabitsUiState> = combine(
        repository.state,
        repository.saveFailed,
        todayFlow(clock, clockPollMillis),
    ) { repoState, saveFailed, today ->
        when (repoState) {
            RepositoryState.Loading -> HabitsUiState.Loading
            RepositoryState.LoadFailed -> HabitsUiState.LoadFailed
            is RepositoryState.Loaded -> buildReady(repoState.data, saveFailed, today)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsUiState.Loading)

    private fun today() = LocalDate.now(clock)

    private var lastAdded: Added? = null

    /** Adds a habit to the library only; see [addToCurrentMonth] for the snackbar's shortcut (003 R4, R11). */
    fun createHabit(name: String): CreateResult {
        val id = idGenerator()
        val error = repository.apply { HabitRules.createHabit(it, id, name) }
        if (error != null) return CreateResult.Rejected(error)
        val habit = Habit(id, name.trim())
        lastAdded = Added(habit, restored = false)
        return CreateResult.Created(habit)
    }

    /** Restore in the New habit sheet (003 R17). */
    fun restoreFromSheet(habit: Habit): HabitError? = restoreHabit(habit.id).also { error ->
        if (error == null) lastAdded = Added(habit.copy(archived = false), restored = true)
    }

    /**
     * Call when the New habit sheet has closed. Returns the habit its snackbar is about: the last one
     * added. Null if none was, or if the current month is empty, because then the card shows (004 R8).
     */
    fun newHabitSheetClosed(): Added? {
        val added = lastAdded
        lastAdded = null
        val data = (repository.state.value as? RepositoryState.Loaded)?.data ?: return null
        return added?.takeIf { data.habitsFor(YearMonth.from(today())).any { !it.archived } }
    }

    fun renameHabit(id: String, name: String): HabitError? =
        repository.apply { HabitRules.renameHabit(it, id, name) }

    /** Refused with [HabitError.InUse] if the habit is in the month that is current right now (003 R14). */
    fun archiveHabit(id: String): HabitError? {
        val today = today()
        return repository.apply { HabitRules.archiveHabit(it, today, id) }
    }

    /** Returns what Undo needs, or null if the rules refused it: it was ticked or is in use (004 R9). */
    fun deleteHabit(id: String): DeletedHabit? {
        val today = today()
        var deleted: DeletedHabit? = null
        val error = repository.apply { data ->
            deleted = HabitRules.locate(data, id)
            HabitRules.deleteHabit(data, today, id)
        }
        return deleted.takeIf { error == null }
    }

    fun undoDelete(deleted: DeletedHabit): HabitError? = repository.apply { HabitRules.undoDelete(it, deleted) }

    /** Also the Undo of an archive. Fails with DuplicateName if a library habit has its name (003 R17). */
    fun restoreHabit(id: String, newName: String? = null): HabitError? =
        repository.apply { HabitRules.restoreHabit(it, id, newName) }

    /** Links to the month that is current when tapped, not when the snackbar was shown (003 R11). */
    fun addToCurrentMonth(id: String): HabitError? {
        val today = today()
        return repository.apply { HabitRules.link(it, today, YearMonth.from(today), id) }
    }

    fun retryLoad() = repository.reload()

    private fun buildReady(data: TrackerData, saveFailed: Boolean, today: LocalDate): HabitsUiState.Ready {
        val month = YearMonth.from(today)
        fun row(habit: Habit) = HabitRow(habit, data.statusOf(habit.id, today))
        // Older data can hold several archived habits with one name: the most recently tracked is
        // offered first in the New habit sheet.
        val archivedByRecency = data.archived.sortedByDescending {
            data.lastTrackedBefore(month.plusMonths(1), it.id) ?: YearMonth.of(0, 1)
        }
        return HabitsUiState.Ready(
            month = month,
            rows = data.library.map(::row),
            archived = data.archived.map(::row),
            names = data.library + archivedByRecency,
            usedIds = data.completions.mapTo(HashSet()) { it.habitId },
            saveFailed = saveFailed,
        )
    }
}
