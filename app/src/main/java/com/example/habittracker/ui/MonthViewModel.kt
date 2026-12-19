package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.TrackerData
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DayRow(
    val date: LocalDate,
    val isToday: Boolean,
    val isFuture: Boolean,
    /** One of the last three days, or any day up to today while older days are unlocked (004 R4, R7, 008 R22). */
    val isEditable: Boolean,
    /** Ids of habits ticked that day. */
    val completed: Set<String>,
) {
    /** A day up to today that can't be ticked until older days are unlocked (008 R18). */
    val isLocked: Boolean get() = !isFuture && !isEditable
}

sealed interface MonthUiState {
    data object Loading : MonthUiState
    data object LoadFailed : MonthUiState
    data class Ready(
        val month: YearMonth,
        val today: LocalDate,
        /** The month's columns: the habits it tracks, and only those (006 R9). */
        val habits: List<Habit>,
        /** Every day of the month, including days still to come. */
        val days: List<DayRow>,
        val isCurrentMonth: Boolean,
        /** Older days are unlocked, in every month: every day up to today can be ticked, and a past month's habits
         *  changed (008 R18, R22). */
        val isUnlocked: Boolean,
        val canGoToNextMonth: Boolean,
        /** There is no habit at all, in no month: an empty month offers to create the first one (006 R10). */
        val hasNoHabits: Boolean,
        val saveFailed: Boolean,
    ) : MonthUiState {
        /** The + and the habits' names open this month's habits: always in the current month, and in a past month
         *  while older days are unlocked (004 R6, 008 R20). */
        val canManageHabits: Boolean get() = isCurrentMonth || isUnlocked

        /** The mark at the end of the top bar, except before the first habit, where the whole logo shows (008 R24). */
        val showsMark: Boolean get() = !(isCurrentMonth && hasNoHabits)

        /**
         * Per habit, the days it was ticked as a percentage of the month's finished days, so without today
         * (005 R6). Counted from the 1st for every habit (005 R10). Null on the 1st: no day is finished.
         */
        val completion: Map<String, Int>? by lazy {
            val finished = days.filterNot { it.isToday || it.isFuture }
            if (finished.isEmpty()) return@lazy null
            habits.associate { habit ->
                habit.id to (100.0 * finished.count { habit.id in it.completed } / finished.size).roundToInt()
            }
        }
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

    /** The month on screen; null while it is the current month, which it then follows. */
    val shownMonth: StateFlow<YearMonth?> = selectedMonth.asStateFlow()

    private val _unlocked = MutableStateFlow(false)

    /**
     * Older days are unlocked, in every month (008 R22). Only kept here, in memory: it survives rotation, the
     * other screens, other months and midnight, and is off when the app starts again.
     */
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    val uiState: StateFlow<MonthUiState> = combine(
        repository.state,
        repository.saveFailed,
        selectedMonth,
        unlocked,
        todayFlow(clock, clockPollMillis),
    ) { repoState, saveFailed, selected, unlocked, today ->
        when (repoState) {
            RepositoryState.Loading -> MonthUiState.Loading
            RepositoryState.LoadFailed -> MonthUiState.LoadFailed
            is RepositoryState.Loaded -> buildReady(repoState.data, saveFailed, selected, unlocked, today)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MonthUiState.Loading)

    private fun today() = LocalDate.now(clock)

    private fun viewedMonth(current: YearMonth) = (selectedMonth.value ?: current).coerceAtMost(current)

    fun previousMonth() {
        val current = YearMonth.from(today())
        show(viewedMonth(current).minusMonths(1), current)
    }

    fun nextMonth() {
        val current = YearMonth.from(today())
        val viewed = viewedMonth(current)
        if (viewed < current) show(viewed.plusMonths(1), current)
    }

    /** Opening another month keeps older days unlocked (008 R22, which changes 004 R10). */
    private fun show(month: YearMonth, current: YearMonth) {
        selectedMonth.value = month.takeIf { it < current }
    }

    fun unlock() {
        _unlocked.value = true
    }

    fun lock() {
        _unlocked.value = false
    }

    /** Days that can't be changed are rejected by the rules, not just hidden by the UI. */
    fun setCompleted(date: LocalDate, habitId: String, completed: Boolean) {
        val today = today()
        repository.apply { HabitRules.setCompleted(it, today, date, habitId, completed, unlockedMonth(YearMonth.from(date))) }
    }

    /** The rules open a month while it is "being edited" (004); unlocked, that is every month (008 R22). */
    private fun unlockedMonth(month: YearMonth): YearMonth? = month.takeIf { unlocked.value }

    fun retryLoad() = repository.reload()

    private fun buildReady(
        data: TrackerData,
        saveFailed: Boolean,
        selected: YearMonth?,
        unlocked: Boolean,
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
                isEditable = HabitRules.isEditable(today, date, month.takeIf { unlocked }),
                completed = byDate[date].orEmpty().toSet(),
            )
        }
        return MonthUiState.Ready(
            month = month,
            today = today,
            habits = data.habitsFor(month),
            days = days,
            isCurrentMonth = month == currentMonth,
            isUnlocked = unlocked,
            canGoToNextMonth = month < currentMonth,
            hasNoHabits = data.habits.isEmpty(),
            saveFailed = saveFailed,
        )
    }
}
