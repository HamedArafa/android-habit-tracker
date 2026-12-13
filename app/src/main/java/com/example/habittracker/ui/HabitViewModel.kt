package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

data class DayRow(
    val date: LocalDate,
    val isToday: Boolean,
    val isFuture: Boolean,
    /** Ids of habits ticked that day. */
    val completed: Set<String>,
) {
    /** The one rule the UI needs: only today can be changed. */
    val isEditable: Boolean get() = isToday
}

sealed interface HabitUiState {
    data object Loading : HabitUiState
    data object LoadFailed : HabitUiState
    data class Ready(
        val month: YearMonth,
        val habits: List<Habit>,
        /** Every day of the month, including days still to come. */
        val days: List<DayRow>,
        val isCurrentMonth: Boolean,
        val canGoToNextMonth: Boolean,
        /** Habits can only be defined for the current month. */
        val canEditHabits: Boolean,
        val saveFailed: Boolean,
    ) : HabitUiState
}

class HabitViewModel(
    private val repository: HabitRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val clockPollMillis: Long = 30_000,
) : ViewModel() {

    /**
     * Re-reads the clock periodically so a screen left open past midnight (or across a timezone /
     * manual clock change) rolls over by itself. Only runs while the UI is visible.
     */
    private val todayFlow = flow {
        while (true) {
            emit(LocalDate.now(clock))
            delay(clockPollMillis)
        }
    }.distinctUntilChanged()

    /** null = "follow the current month" (so a month rollover moves the user along). */
    private val selectedMonth = MutableStateFlow<YearMonth?>(null)

    val uiState: StateFlow<HabitUiState> = combine(
        repository.state,
        repository.saveFailed,
        selectedMonth,
        todayFlow,
    ) { repoState, saveFailed, selected, today ->
        when (repoState) {
            RepositoryState.Loading -> HabitUiState.Loading
            RepositoryState.LoadFailed -> HabitUiState.LoadFailed
            is RepositoryState.Loaded -> buildReady(repoState.data, saveFailed, selected, today)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitUiState.Loading)

    fun previousMonth() {
        val current = YearMonth.from(LocalDate.now(clock))
        selectedMonth.value = (selectedMonth.value ?: current).coerceAtMost(current).minusMonths(1)
    }

    fun nextMonth() {
        val current = YearMonth.from(LocalDate.now(clock))
        val next = (selectedMonth.value ?: current).plusMonths(1)
        selectedMonth.value = if (next >= current) null else next
    }

    /** Toggling anything but today is rejected by the rules, not just hidden by the UI. */
    fun setCompleted(date: LocalDate, habitId: String, completed: Boolean) {
        val today = LocalDate.now(clock)
        repository.apply { HabitRules.setCompleted(it, today, date, habitId, completed) }
    }

    /** The following return null on success, or the reason for rejection (shown inline by the UI). */
    fun addHabit(name: String): HabitError? {
        val today = LocalDate.now(clock)
        return repository.apply { HabitRules.addHabit(it, today, idGenerator(), name) }
    }

    fun renameHabit(id: String, name: String): HabitError? {
        val today = LocalDate.now(clock)
        return repository.apply { HabitRules.renameHabit(it, today, id, name) }
    }

    fun removeHabit(id: String): HabitError? {
        val today = LocalDate.now(clock)
        return repository.apply { HabitRules.removeHabit(it, today, id) }
    }

    fun retryLoad() = repository.reload()

    private fun buildReady(
        data: TrackerData,
        saveFailed: Boolean,
        selected: YearMonth?,
        today: LocalDate,
    ): HabitUiState.Ready {
        val currentMonth = YearMonth.from(today)
        // Clamp: if the device clock moved backwards, never show a month that hasn't started.
        val month = (selected ?: currentMonth).coerceAtMost(currentMonth)
        val byDate = data.completions.groupBy({ it.date }, { it.habitId })
        val days = (1..month.lengthOfMonth()).map { day ->
            val date = month.atDay(day)
            DayRow(
                date = date,
                isToday = date == today,
                isFuture = date.isAfter(today),
                completed = byDate[date].orEmpty().toSet(),
            )
        }
        return HabitUiState.Ready(
            month = month,
            habits = data.habitsFor(month),
            days = days,
            isCurrentMonth = month == currentMonth,
            canGoToNextMonth = month < currentMonth,
            canEditHabits = month == currentMonth,
            saveFailed = saveFailed,
        )
    }
}
