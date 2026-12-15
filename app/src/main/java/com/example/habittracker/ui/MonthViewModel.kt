package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.TrackerData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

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

sealed interface MonthUiState {
    data object Loading : MonthUiState
    data object LoadFailed : MonthUiState
    data class Ready(
        val month: YearMonth,
        val today: LocalDate,
        /** The month's columns. One can be archived, then it is read-only (003 R19). */
        val habits: List<Habit>,
        /** Every day of the month, including days still to come. */
        val days: List<DayRow>,
        val isCurrentMonth: Boolean,
        val canGoToNextMonth: Boolean,
        /** Decides what an empty current month offers (003 R13). */
        val libraryIsEmpty: Boolean,
        val saveFailed: Boolean,
    ) : MonthUiState {
        /** The habits that can be ticked today. */
        val active: List<Habit> get() = habits.filterNot { it.archived }

        /** Ticks of today, only while showing the current month (the Today card, 002 R14). */
        val todayDone: Set<String>? get() = days.firstOrNull { it.isToday }?.completed
    }
}

/** The Month screen (the daily screen and home). */
class MonthViewModel(
    private val repository: HabitRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    clockPollMillis: Long = 30_000,
) : ViewModel() {

    /** null = "follow the current month" (so a month rollover moves the user along). */
    private val selectedMonth = MutableStateFlow<YearMonth?>(null)

    val uiState: StateFlow<MonthUiState> = combine(
        repository.state,
        repository.saveFailed,
        selectedMonth,
        todayFlow(clock, clockPollMillis),
    ) { repoState, saveFailed, selected, today ->
        when (repoState) {
            RepositoryState.Loading -> MonthUiState.Loading
            RepositoryState.LoadFailed -> MonthUiState.LoadFailed
            is RepositoryState.Loaded -> buildReady(repoState.data, saveFailed, selected, today)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthUiState.Loading)

    private fun today() = LocalDate.now(clock)

    fun previousMonth() {
        val current = YearMonth.from(today())
        selectedMonth.value = (selectedMonth.value ?: current).coerceAtMost(current).minusMonths(1)
    }

    fun nextMonth() {
        val current = YearMonth.from(today())
        val next = (selectedMonth.value ?: current).plusMonths(1)
        selectedMonth.value = if (next >= current) null else next
    }

    /** Called when choosing the current month's habits, so going back shows that month (003 R2). */
    fun showCurrentMonth() {
        selectedMonth.value = null
    }

    /** Toggling anything but today is rejected by the rules, not just hidden by the UI. */
    fun setCompleted(date: LocalDate, habitId: String, completed: Boolean) {
        val today = today()
        repository.apply { HabitRules.setCompleted(it, today, date, habitId, completed) }
    }

    fun retryLoad() = repository.reload()

    private fun buildReady(
        data: TrackerData,
        saveFailed: Boolean,
        selected: YearMonth?,
        today: LocalDate,
    ): MonthUiState.Ready {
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
        return MonthUiState.Ready(
            month = month,
            today = today,
            habits = data.columnsFor(month, currentMonth),
            days = days,
            isCurrentMonth = month == currentMonth,
            canGoToNextMonth = month < currentMonth,
            libraryIsEmpty = data.library.isEmpty(),
            saveFailed = saveFailed,
        )
    }
}
