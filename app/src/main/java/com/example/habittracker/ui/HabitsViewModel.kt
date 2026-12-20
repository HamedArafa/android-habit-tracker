package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

sealed interface HabitsUiState {
    data object Loading : HabitsUiState
    data object LoadFailed : HabitsUiState
    data class Ready(
        /** The current month, for subtitles. */
        val month: YearMonth,
        /** Every habit that some month tracks, in creation order, so rows never move (003 R5). */
        val rows: List<HabitRow>,
        /** The habits that no month tracks, in creation order (006 R7). */
        val archived: List<HabitRow>,
        val saveFailed: Boolean,
    ) : HabitsUiState {
        /** "Tracked in December": the habits this month tracks, in creation order (011 R20). */
        val now: List<HabitRow> get() = rows.filter { it.status is HabitStatus.Tracking }

        /** "Not in December": tracked in another month but not this one, each with its last month (R20). */
        val earlier: List<HabitRow> get() = rows.filter { it.status !is HabitStatus.Tracking }
    }
}

/** The Habits screen: an overview of every habit. Nothing is changed here (006 R5); see [MonthHabitsViewModel]. */
class HabitsViewModel(
    private val repository: HabitRepository,
    clock: Clock = Clock.systemDefaultZone(),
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

    fun retryLoad() = repository.reload()

    private fun buildReady(data: TrackerData, saveFailed: Boolean, today: LocalDate): HabitsUiState.Ready {
        val month = YearMonth.from(today)
        fun row(habit: Habit): HabitRow {
            val status = data.statusOf(habit.id, month, today)
            // The pill's "· Oct" in "Not in December" (011 R20).
            val last = if (status is HabitStatus.Tracking) null else data.lastTrackedBefore(month, habit.id)
            return HabitRow(habit, status, last)
        }
        val (archived, tracked) = data.habits.partition { data.isArchived(it.id) }
        return HabitsUiState.Ready(
            month = month,
            rows = tracked.map(::row),
            archived = archived.map(::row),
            saveFailed = saveFailed,
        )
    }
}
