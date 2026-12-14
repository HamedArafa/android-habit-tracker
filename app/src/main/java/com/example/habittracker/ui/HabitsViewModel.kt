package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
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

/** A row's subtitle on the Habits screen (002 R15). The UI turns it into text. */
sealed interface HabitStatus {
    /** Linked this month: ticked on [done] of the [daysSoFar] days up to today. */
    data class Tracking(val done: Int, val daysSoFar: Int) : HabitStatus
    /** Unlinked this month, with checkmarks kept for when it's switched on again. */
    data class OffKept(val checkmarks: Int) : HabitStatus
    data class LastTracked(val month: YearMonth) : HabitStatus
    data object NeverTracked : HabitStatus
}

data class HabitRow(
    val habit: Habit,
    val linked: Boolean,
    /** Its checkmarks this month up to today, linked or not. */
    val checkmarksThisMonth: Int,
    val status: HabitStatus,
)

/** What an unlink did, so the snackbar can describe it and Undo can reverse it (002 R17). */
data class Unlinked(
    val id: String,
    val name: String,
    val month: YearMonth,
    val checkmarksKept: Int,
    /** Its column before unlinking, so Undo puts it back where it was. */
    val position: Int,
)

sealed interface HabitsUiState {
    data object Loading : HabitsUiState
    data object LoadFailed : HabitsUiState
    data class Ready(
        /** Always the current month: linking only applies to it (002 R11). */
        val month: YearMonth,
        /**
         * Every library habit, in creation order (002 R15, R16). Nothing is sorted, so a row never
         * moves: toggling only changes its switch, and a new habit is added at the end.
         */
        val rows: List<HabitRow>,
        val linkedCount: Int,
        val libraryHabits: List<Habit>,
        val linkedNow: Set<String>,
        val saveFailed: Boolean,
    ) : HabitsUiState
}

/** The Habits screen: the library, and which habits are linked to the current month. */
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

    fun link(id: String): HabitError? {
        val today = today()
        return repository.apply { HabitRules.link(it, today, YearMonth.from(today), id) }
    }

    /** Unlinks from the current month. Returns what the snackbar needs, or null if nothing changed. */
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

    /** Undo of an unlink: only while [Unlinked.month] is still the current month (002 edge case). */
    fun undoUnlink(unlinked: Unlinked): HabitError? {
        val today = today()
        return repository.apply { HabitRules.link(it, today, unlinked.month, unlinked.id, unlinked.position) }
    }

    fun createHabit(name: String, link: Boolean): HabitError? {
        val today = today()
        return repository.apply { HabitRules.createHabit(it, today, idGenerator(), name, link) }
    }

    fun renameHabit(id: String, name: String): HabitError? =
        repository.apply { HabitRules.renameHabit(it, id, name) }

    fun deleteHabit(id: String): HabitError? {
        val today = today()
        return repository.apply { HabitRules.deleteHabit(it, today, id) }
    }

    private fun buildReady(
        data: TrackerData,
        saveFailed: Boolean,
        today: LocalDate,
    ): HabitsUiState.Ready {
        val month = YearMonth.from(today)
        val linked = data.linkedIds(month).toSet()
        val rows = data.library.map { habit ->
            val isLinked = habit.id in linked
            val checkmarks = data.checkmarks(habit.id, month, until = today)
            HabitRow(
                habit = habit,
                linked = isLinked,
                checkmarksThisMonth = checkmarks,
                status = when {
                    isLinked -> HabitStatus.Tracking(checkmarks, today.dayOfMonth)
                    checkmarks > 0 -> HabitStatus.OffKept(checkmarks)
                    else -> data.lastTrackedBefore(month, habit.id)?.let { HabitStatus.LastTracked(it) }
                        ?: HabitStatus.NeverTracked
                },
            )
        }
        return HabitsUiState.Ready(
            month = month,
            rows = rows,
            linkedCount = linked.size,
            libraryHabits = data.library,
            linkedNow = linked,
            saveFailed = saveFailed,
        )
    }
}
