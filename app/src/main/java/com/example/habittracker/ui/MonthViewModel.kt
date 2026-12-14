package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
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

/** A chip on the setup view: a habit the user added there; [selected] = linked this month (002 R13). */
data class SetupChip(val id: String, val name: String, val selected: Boolean)

sealed interface MonthUiState {
    data object Loading : MonthUiState
    data object LoadFailed : MonthUiState
    data class Ready(
        val month: YearMonth,
        val today: LocalDate,
        /** The month's columns. */
        val habits: List<Habit>,
        /** Every day of the month, including days still to come. */
        val days: List<DayRow>,
        val isCurrentMonth: Boolean,
        val canGoToNextMonth: Boolean,
        /** The library, for the New habit sheet's checks. */
        val library: List<Habit>,
        /** Ids linked to the current month (the month new habits go into). */
        val linkedNow: Set<String>,
        /** The setup view's chips, in the order added (002 R13). Empty on a fresh install. */
        val setupChips: List<SetupChip>,
        val saveFailed: Boolean,
    ) : MonthUiState {
        /** Ticks of today, only while showing the current month (the Today card, 002 R14). */
        val todayDone: Set<String>? get() = days.firstOrNull { it.isToday }?.completed
    }
}

/** The Month screen (the daily screen and home). */
class MonthViewModel(
    private val repository: HabitRepository,
    private val clock: Clock = Clock.systemDefaultZone(),
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    clockPollMillis: Long = 30_000,
) : ViewModel() {

    /** null = "follow the current month" (so a month rollover moves the user along). */
    private val selectedMonth = MutableStateFlow<YearMonth?>(null)

    /**
     * Habits added from the Month screen's sheet ("Create your own", or "Track <name> instead"),
     * in the order added. They stay on the setup view as chips even when switched off (002 R13).
     */
    private val addedInSetup = MutableStateFlow<List<String>>(emptyList())

    val uiState: StateFlow<MonthUiState> = combine(
        repository.state,
        repository.saveFailed,
        selectedMonth,
        addedInSetup,
        todayFlow(clock, clockPollMillis),
    ) { repoState, saveFailed, selected, added, today ->
        when (repoState) {
            RepositoryState.Loading -> MonthUiState.Loading
            RepositoryState.LoadFailed -> MonthUiState.LoadFailed
            is RepositoryState.Loaded -> buildReady(repoState.data, saveFailed, selected, added, today)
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

    /** Toggling anything but today is rejected by the rules, not just hidden by the UI. */
    fun setCompleted(date: LocalDate, habitId: String, completed: Boolean) {
        val today = today()
        repository.apply { HabitRules.setCompleted(it, today, date, habitId, completed) }
    }

    /** A setup chip: links the habit when off, unlinks it when on (soft, 002 R5). */
    fun toggleSetupChip(id: String): HabitError? {
        val today = today()
        val month = YearMonth.from(today)
        return repository.apply { data ->
            if (data.isLinked(month, id)) HabitRules.unlink(data, today, month, id)
            else HabitRules.link(data, today, month, id)
        }
    }

    /** The New habit sheet ("Create your own"). Returns null on success, or why it was rejected. */
    fun createHabit(name: String, link: Boolean): HabitError? {
        val today = today()
        val id = idGenerator()
        return repository.apply { HabitRules.createHabit(it, today, id, name, link) }
            .also { if (it == null) addedInSetup.value = (addedInSetup.value - id) + id }
    }

    /** The sheet's "Track <name> in <month> instead" action (002 AC4). */
    fun trackExisting(id: String): HabitError? {
        val today = today()
        return repository.apply { HabitRules.link(it, today, YearMonth.from(today), id) }
            .also { if (it == null) addedInSetup.value = (addedInSetup.value - id) + id }
    }

    fun retryLoad() = repository.reload()

    private fun buildReady(
        data: TrackerData,
        saveFailed: Boolean,
        selected: YearMonth?,
        addedInSetup: List<String>,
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
        val linkedNow = data.linkedIds(currentMonth).toSet()
        // Habits added during setup (kept when switched off), then any other habit linked now,
        // e.g. from the Habits screen.
        val setupChips = (addedInSetup + data.linkedIds(currentMonth)).distinct()
            .mapNotNull { data.libraryHabit(it) }
            .map { SetupChip(it.id, it.name, it.id in linkedNow) }
        return MonthUiState.Ready(
            month = month,
            today = today,
            habits = data.habitsFor(month),
            days = days,
            isCurrentMonth = month == currentMonth,
            canGoToNextMonth = month < currentMonth,
            library = data.library,
            linkedNow = linkedNow,
            setupChips = setupChips,
            saveFailed = saveFailed,
        )
    }
}
