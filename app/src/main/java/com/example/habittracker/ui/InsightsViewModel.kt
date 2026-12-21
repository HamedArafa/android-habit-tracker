package com.example.habittracker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.habittracker.data.HabitRepository
import com.example.habittracker.data.RepositoryState
import com.example.habittracker.domain.Goal
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.MonthProgress
import com.example.habittracker.domain.Progress
import com.example.habittracker.domain.Rank
import com.example.habittracker.domain.Ranking
import com.example.habittracker.domain.TrackerData
import com.example.habittracker.domain.Year
import com.example.habittracker.domain.YearProgress
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn

/** One habit's card: its name, the month's goal (012 R16, R39) and how it grew over the month (010 R6, R7). */
data class HabitCard(val habit: Habit, val progress: MonthProgress, val goal: Goal? = null)

/** One habit's card in the year view: its last 12 months (011 R13), or 6 (014 R12). */
data class YearCard(val habit: Habit, val year: YearProgress)

/**
 * Insights' three views, one page each (011 R5, R6, 014 R12): "This month", "6 months" ([HalfYear]) and "12 months".
 * [months] is the span of the two that draw a line through the months.
 */
enum class InsightsView(val months: Int) {
    Month(1), HalfYear(6), Year(12);

    /** "6 months" and "12 months" show the same cards over their span (014 R12). */
    val isSpan: Boolean get() = this != Month
}

sealed interface InsightsUiState {
    data object Loading : InsightsUiState
    data object LoadFailed : InsightsUiState
    data class Ready(
        /** Always the current month (010 R1.4, Q1). */
        val month: YearMonth,
        /** The view chosen with the segmented button (011 R5, R7). Only its cards are worked out (R6). */
        val view: InsightsView,
        /** "This month": one per habit the month tracks, best first (011 R8). Empty: 010 R16. */
        val cards: List<HabitCard>,
        /**
         * "12 months" or "6 months": one per habit tracked in one of the view's months, in R8's order (011 R11,
         * 014 R12).
         */
        val year: List<YearCard> = emptyList(),
    ) : InsightsUiState {
        /** Nothing to show on the chosen view: 010 R16's empty state, under the segmented button (011 edge cases). */
        val isEmpty: Boolean get() = if (view == InsightsView.Month) cards.isEmpty() else year.isEmpty()
    }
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
        /**
         * The view shown: the one chosen on Insights, shared with it (011 R7, R23), except "This month" for a habit
         * this month doesn't track, which shows "6 months" (014 R18).
         */
        val view: InsightsView = InsightsView.Month,
        /** The habit's last 12 or 6 months, on those views (R23, 014 R17). Null when never tracked, or on "This month". */
        val year: YearCard? = null,
        /** The switch's choices: no "This month" for a habit this month doesn't track (014 R18). */
        val views: List<InsightsView> = InsightsView.entries,
    ) : HabitChartUiState {
        /** A habit never tracked has nothing to draw and no switch (011 R23, 010 R21). */
        val showsSwitch: Boolean get() = card != null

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

    /** Remembered while the app is open, here in the activity's ViewModel; "This month" when it starts (011 R7). */
    private val chosenView = MutableStateFlow(InsightsView.Month)
    val view: StateFlow<InsightsView> get() = chosenView

    val uiState: StateFlow<InsightsUiState> = combine(repository.state, today, chosenView) { repoState, today, view ->
        when (repoState) {
            RepositoryState.Loading -> InsightsUiState.Loading
            RepositoryState.LoadFailed -> InsightsUiState.LoadFailed
            is RepositoryState.Loaded -> insights(repoState.data, today, view)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState.Loading)

    private val openHabit = MutableStateFlow<String?>(null)

    /** The habit whose page is open, set by [open]. */
    val habitState: StateFlow<HabitChartUiState> = combine(repository.state, today, openHabit, chosenView) { repoState, today, id, view ->
        when (repoState) {
            RepositoryState.Loading -> HabitChartUiState.Loading
            RepositoryState.LoadFailed -> HabitChartUiState.LoadFailed
            is RepositoryState.Loaded -> if (id == null) HabitChartUiState.Loading else habitChart(repoState.data, id, today, view)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitChartUiState.Loading)

    /** Opens [id]'s page (010 R18). */
    fun open(id: String) {
        openHabit.value = id
    }

    /** The segmented button, on Insights and on a habit's page (011 R5, R23). */
    fun choose(view: InsightsView) {
        chosenView.value = view
    }

    fun retryLoad() = repository.reload()

    companion object {
        internal fun insights(
            data: TrackerData,
            today: LocalDate,
            view: InsightsView = InsightsView.Month,
            names: Comparator<String> = Ranking.names(),
        ): InsightsUiState.Ready {
            val month = YearMonth.from(today)
            if (view.isSpan) return InsightsUiState.Ready(month, view, emptyList(), yearCards(data, today, view.months, names))
            val cards = data.habitsFor(month).map { HabitCard(it, Progress.of(data, it.id, month, today), data.goalOf(month, it.id)) }
            // Every card is this month's, so rule 1 ties them all: best first, then by name (011 R8).
            val sorted = Ranking.sorted(cards, { it.habit.name }, { Rank(month, it.progress.percentage) }, names)
            return InsightsUiState.Ready(month, view, sorted)
        }

        /** The habits tracked in one of the last [count] months, in R8's order (011 R11, 014 R12). */
        private fun yearCards(data: TrackerData, today: LocalDate, count: Int, names: Comparator<String>): List<YearCard> {
            val first = Year.firstMonth(data)
            val cards = data.habits.map { YearCard(it, Year.of(data, it.id, today, first, count)) }.filter { it.year.trackedMonths > 0 }
            return Ranking.sorted(cards, { it.habit.name }, { card -> card.year.lastTracked.let { Rank(it?.month, it?.percentage) } }, names)
        }

        internal fun habitChart(data: TrackerData, id: String, today: LocalDate, view: InsightsView = InsightsView.Month): HabitChartUiState {
            val habit = data.habit(id) ?: return HabitChartUiState.Gone
            val current = YearMonth.from(today)
            // The month just ended takes over at midnight on the 1st if the new one doesn't track it (edge cases).
            val month = if (data.isLinked(current, id)) current else data.lastTrackedBefore(current, id)
            val card = month?.let { HabitCard(habit, Progress.of(data, id, it, today), data.goalOf(it, id)) }
            // Not tracked this month: no "This month", and the page opens on "6 months" without changing the choice
            // Insights remembers (014 R18).
            val views = if (month == current) InsightsView.entries else InsightsView.entries - InsightsView.Month
            val shown = if (view in views) view else InsightsView.HalfYear
            val year = if (card != null && shown.isSpan) YearCard(habit, Year.of(data, id, today, count = shown.months)) else null
            return HabitChartUiState.Ready(habit, current, card, shown, year, views)
        }
    }
}
