package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.MonthProgress
import com.example.habittracker.domain.Progress
import com.example.habittracker.domain.TrackerData
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn

/** One habit's card: its name and how it grew over a month (010 R6, R7). */
data class HabitCard(val habit: Habit, val progress: MonthProgress)

sealed interface InsightsUiState {
    data object Loading : InsightsUiState
    data object LoadFailed : InsightsUiState
    data class Ready(
        /** Always the current month (010 R1.4, Q1). */
        val month: YearMonth,
        /** One per habit the month tracks, in the month's order (010 R6, 009 R20). Empty: R16. */
        val cards: List<HabitCard>,
    ) : InsightsUiState
}

/** What a habit's own page shows (010 R19 to R21). */
sealed interface HabitChartUiState {
    data object Loading : HabitChartUiState
    data object LoadFailed : HabitChartUiState
    /** The habit was deleted while its page was open: the page closes. */
    data object Gone : HabitChartUiState
    data class Ready(
        val habit: Habit,
        val current: YearMonth,
        /** The current month if it tracks the habit; otherwise the last month that did, whole (R20). Null if
         *  no month ever did (R21). */
        val card: HabitCard?,
    ) : HabitChartUiState {
        /** The card is of a month that is over, because the current one doesn't track the habit (R20). */
        val isPast: Boolean get() = card != null && card.progress.month != current
    }
}

/** Insights (010): each tracked habit's growth this month, and a habit's own chart opened from Habits. */
class InsightsViewModel(
    private val repository: HabitRepository,
    clock: Clock = Clock.systemDefaultZone(),
    clockPollMillis: Long = 30_000,
) : ViewModel() {

    private val today = todayFlow(clock, clockPollMillis).shareIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    val uiState: StateFlow<InsightsUiState> = combine(repository.state, today) { repoState, today ->
        when (repoState) {
            RepositoryState.Loading -> InsightsUiState.Loading
            RepositoryState.LoadFailed -> InsightsUiState.LoadFailed
            is RepositoryState.Loaded -> insights(repoState.data, today)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState.Loading)

    private val openHabit = MutableStateFlow<String?>(null)

    /** The habit whose page is open, set by [open]. */
    val habitState: StateFlow<HabitChartUiState> = combine(repository.state, today, openHabit) { repoState, today, id ->
        when (repoState) {
            RepositoryState.Loading -> HabitChartUiState.Loading
            RepositoryState.LoadFailed -> HabitChartUiState.LoadFailed
            is RepositoryState.Loaded -> if (id == null) HabitChartUiState.Loading else habitChart(repoState.data, id, today)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitChartUiState.Loading)

    /** Opens [id]'s page (010 R18). */
    fun open(id: String) {
        openHabit.value = id
    }

    fun retryLoad() = repository.reload()

    companion object {
        internal fun insights(data: TrackerData, today: LocalDate): InsightsUiState.Ready {
            val month = YearMonth.from(today)
            return InsightsUiState.Ready(month, data.habitsFor(month).map { HabitCard(it, Progress.of(data, it.id, month, today)) })
        }

        internal fun habitChart(data: TrackerData, id: String, today: LocalDate): HabitChartUiState {
            val habit = data.habit(id) ?: return HabitChartUiState.Gone
            val current = YearMonth.from(today)
            // The month just ended takes over at midnight on the 1st if the new one doesn't track it (edge cases).
            val month = if (data.isLinked(current, id)) current else data.lastTrackedBefore(current, id)
            return HabitChartUiState.Ready(habit, current, month?.let { HabitCard(habit, Progress.of(data, id, it, today)) })
        }
    }
}
