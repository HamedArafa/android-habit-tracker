package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitRules
import com.example.habittracker.domain.TrackerData
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth

data class DayRow(
    val date: LocalDate,
    val isToday: Boolean,
    val isFuture: Boolean,
    /** One of the last three days, or a day up to today of a month being edited (004 R4, R7). */
    val isEditable: Boolean,
    /** Ids of habits ticked that day. */
    val completed: Set<String>,
)

sealed interface MonthUiState {
    data object Loading : MonthUiState
    data object LoadFailed : MonthUiState
    data class Ready(
        val month: YearMonth,
        val today: LocalDate,
        /** The month's columns. They can include archived habits (003 R19). */
        val habits: List<Habit>,
        /** Every day of the month, including days still to come. */
        val days: List<DayRow>,
        val isCurrentMonth: Boolean,
        /** Every day up to today can be changed, and a past month's habits too (004 R5 to R7). */
        val isEditing: Boolean,
        val canGoToNextMonth: Boolean,
        /** Decides what an empty current month offers (003 R13). */
        val libraryIsEmpty: Boolean,
        val saveFailed: Boolean,
    ) : MonthUiState {
        fun canTick(day: DayRow, habit: Habit): Boolean = day.isEditable &&
            HabitRules.canTick(habit, month, YearMonth.from(today), editing = month.takeIf { isEditing })

        /** The habits that can be ticked today. */
        val active: List<Habit> get() = habits.filterNot { it.archived }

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

    private val _editing = MutableStateFlow<YearMonth?>(null)

    /**
     * The month being edited, if any (004 R5). Only kept here, in memory: it survives rotation and the
     * other screens, and is off when the app starts again (004 R10).
     */
    val editing: StateFlow<YearMonth?> = _editing.asStateFlow()

    val uiState: StateFlow<MonthUiState> = combine(
        repository.state,
        repository.saveFailed,
        selectedMonth,
        editing,
        todayFlow(clock, clockPollMillis),
    ) { repoState, saveFailed, selected, editing, today ->
        when (repoState) {
            RepositoryState.Loading -> MonthUiState.Loading
            RepositoryState.LoadFailed -> MonthUiState.LoadFailed
            is RepositoryState.Loaded -> buildReady(repoState.data, saveFailed, selected, editing, today)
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

    /** Called when choosing the current month's habits, so going back shows that month (003 R2). */
    fun showCurrentMonth() {
        val current = YearMonth.from(today())
        if (viewedMonth(current) != current) show(current, current)
    }

    /** Opening another month ends editing (004 R10). */
    private fun show(month: YearMonth, current: YearMonth) {
        _editing.value = null
        selectedMonth.value = month.takeIf { it < current }
    }

    /** Edits the month on screen. It stays on screen even if the next month starts meanwhile. */
    fun startEditing() {
        val month = viewedMonth(YearMonth.from(today()))
        selectedMonth.value = month
        _editing.value = month
    }

    fun stopEditing() {
        val current = YearMonth.from(today())
        _editing.value = null
        selectedMonth.value = viewedMonth(current).takeIf { it < current }
    }

    /** Days that can't be changed are rejected by the rules, not just hidden by the UI. */
    fun setCompleted(date: LocalDate, habitId: String, completed: Boolean) {
        val today = today()
        repository.apply { HabitRules.setCompleted(it, today, date, habitId, completed, editing.value) }
    }

    fun retryLoad() = repository.reload()

    private fun buildReady(
        data: TrackerData,
        saveFailed: Boolean,
        selected: YearMonth?,
        editing: YearMonth?,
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
                isEditable = HabitRules.isEditable(today, date, editing),
                completed = byDate[date].orEmpty().toSet(),
            )
        }
        return MonthUiState.Ready(
            month = month,
            today = today,
            habits = data.columnsFor(month, currentMonth),
            days = days,
            isCurrentMonth = month == currentMonth,
            isEditing = month == editing,
            canGoToNextMonth = month < currentMonth,
            libraryIsEmpty = data.library.isEmpty(),
            saveFailed = saveFailed,
        )
    }
}
