package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.DeletedHabit
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.Outcome
import com.example.habittracker.domain.TrackerData
import com.example.habittracker.domain.then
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
        /** The current month, for subtitles and for "Track in <month>". The library itself has no month. */
        val month: YearMonth,
        /** Every library habit, in creation order, so rows never move (003 R5). */
        val rows: List<HabitRow>,
        val archived: List<HabitRow>,
        /** Every habit, for checking names; see [HabitRules.nameProblem]. */
        val names: List<Habit>,
        /** Habits with a checkmark in any month: these are archived, the others deleted (005 R12). */
        val usedIds: Set<String>,
        val saveFailed: Boolean,
    ) : HabitsUiState {
        /** There are habits, but none is tracked in the current month (005 R3). */
        val monthIsEmpty: Boolean get() = rows.isNotEmpty() && rows.none { it.inUse }
    }
}

sealed interface CreateResult {
    /** Created, or restored. [trackedIn] is the month that tracks it now, or null if that wasn't asked for. */
    data class Created(val habit: Habit, val trackedIn: YearMonth?) : CreateResult
    data class Rejected(val error: HabitError) : CreateResult
}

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

    /**
     * Creates a habit and, if [track] is set, also tracks it in the month that is current right now
     * (005 R2). It is one change, so the habit is never saved without its tracking.
     */
    fun createHabit(name: String, track: Boolean): CreateResult {
        val id = idGenerator()
        return add(id, track) { HabitRules.createHabit(it, id, name) }
    }

    /** Restore in the Create habit sheet, where the checkbox counts too (003 R17, 005 R7). */
    fun restoreFromSheet(id: String, track: Boolean): CreateResult = add(id, track) { HabitRules.restoreHabit(it, id) }

    private fun add(id: String, track: Boolean, rule: (TrackerData) -> Outcome): CreateResult {
        val today = today()
        val month = YearMonth.from(today)
        var habit: Habit? = null
        val error = repository.apply { data ->
            rule(data)
                .then { if (track) HabitRules.link(it, today, month, id) else Outcome.Ok(it) }
                .also { if (it is Outcome.Ok) habit = it.data.habit(id) }
        }
        return if (error != null) CreateResult.Rejected(error)
        else CreateResult.Created(checkNotNull(habit), month.takeIf { track })
    }

    /**
     * Whether the app goes to Month now that the Create habit sheet has closed: a new user, who had no
     * habits when it opened, and who now has something to tick there (005 R11).
     */
    fun opensMonthAfterCreating(hadNoHabits: Boolean): Boolean {
        val data = (repository.state.value as? RepositoryState.Loaded)?.data ?: return false
        return hadNoHabits && data.habitsFor(YearMonth.from(today())).any { !it.archived }
    }

    fun renameHabit(id: String, name: String): HabitError? =
        repository.apply { HabitRules.renameHabit(it, id, name) }

    /** Refused with [HabitError.InUse] if the habit is in the month that is current right now (003 R14). */
    fun archiveHabit(id: String): HabitError? {
        val today = today()
        return repository.apply { HabitRules.archiveHabit(it, today, id) }
    }

    /** Returns what Undo needs, or null if the rules refused it because it was ticked (005 R12). */
    fun deleteHabit(id: String): DeletedHabit? {
        var deleted: DeletedHabit? = null
        val error = repository.apply { data ->
            deleted = HabitRules.locate(data, id)
            HabitRules.deleteHabit(data, id)
        }
        return deleted.takeIf { error == null }
    }

    fun undoDelete(deleted: DeletedHabit): HabitError? = repository.apply { HabitRules.undoDelete(it, deleted) }

    /** Also the Undo of an archive. Fails with DuplicateName if a library habit has its name (003 R17). */
    fun restoreHabit(id: String, newName: String? = null): HabitError? =
        repository.apply { HabitRules.restoreHabit(it, id, newName) }

    /** Tracks it in the month that is current when tapped, not when the snackbar was shown (003 R11). */
    fun addToCurrentMonth(id: String): HabitError? {
        val today = today()
        return repository.apply { HabitRules.link(it, today, YearMonth.from(today), id) }
    }

    fun retryLoad() = repository.reload()

    private fun buildReady(data: TrackerData, saveFailed: Boolean, today: LocalDate): HabitsUiState.Ready {
        val month = YearMonth.from(today)
        fun row(habit: Habit) = HabitRow(habit, data.statusOf(habit.id, today))
        // Older data can hold several archived habits with one name: the most recently tracked is
        // offered first in the Create habit sheet.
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
