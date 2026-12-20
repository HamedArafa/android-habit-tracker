package com.example.habittracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R

@Composable
fun InsightsScreen(viewModel: InsightsViewModel, onAddHabits: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    InsightsScreenContent(state, onAddHabits, onRetry = viewModel::retryLoad, onChoose = viewModel::choose)
}

/** This month's cards, best first, or the last 12 months' (010 R4 to R16, 011 R5 to R17). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreenContent(state: InsightsUiState, onAddHabits: () -> Unit, onRetry: () -> Unit, onChoose: (InsightsView) -> Unit = {}) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_insights), fontSize = 22.sp, fontWeight = FontWeight.SemiBold) },
                actions = { BrandMark(end = 12.dp) }, // the bar keeps 4 dp of its own
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                InsightsUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                InsightsUiState.LoadFailed -> LoadFailedMessage(onRetry)
                is InsightsUiState.Ready -> Column(Modifier.fillMaxSize()) {
                    // Above the empty state too, so the other view is always one tap away (011 edge cases).
                    ViewSwitch(state.view, onChoose)
                    val monthName = state.month.format(monthNameFormat)
                    if (state.isEmpty) {
                        NothingToDraw(
                            stringResource(R.string.insights_empty, monthName),
                            stringResource(R.string.insights_empty_hint),
                            stringResource(R.string.insights_add),
                            onAddHabits,
                        )
                    } else {
                        LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (state.view == InsightsView.Month) {
                                // The same every day; it doesn't explain the order, the cards show it (011 R9, U5).
                                item(key = "intro") { Intro(stringResource(R.string.insights_intro_month, monthName)) }
                                items(state.cards, key = { it.habit.id }) { card ->
                                    HabitCardView(card.habit.name, card.progress, InsightsPlotHeight, goal = card.goal?.written)
                                }
                            } else {
                                item(key = "year-intro") { Intro(stringResource(R.string.insights_year_intro)) }
                                items(state.year, key = { "year-" + it.habit.id }) { card ->
                                    YearCardView(card.habit.name, card.year, YearPlotHeight)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HabitChartScreen(viewModel: InsightsViewModel, onBack: () -> Unit, onOpenMonthHabits: () -> Unit) {
    val state by viewModel.habitState.collectAsStateWithLifecycle()
    HabitChartScreenContent(state, onBack, onOpenMonthHabits, onRetry = viewModel::retryLoad, onChoose = viewModel::choose)
}

/** A habit's own chart, opened from Habits (010 R18 to R22). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitChartScreenContent(
    state: HabitChartUiState,
    onBack: () -> Unit,
    onOpenMonthHabits: () -> Unit,
    onRetry: () -> Unit,
    onChoose: (InsightsView) -> Unit = {},
) {
    // Deleted from another screen while open: back to Habits, where it is gone too.
    if (state == HabitChartUiState.Gone) LaunchedEffect(Unit) { onBack() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (state is HabitChartUiState.Ready) {
                        Text(state.habit.name, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_to_habits))
                    }
                },
                actions = { BrandMark(end = 12.dp) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                HabitChartUiState.Loading, HabitChartUiState.Gone -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                HabitChartUiState.LoadFailed -> LoadFailedMessage(onRetry)
                is HabitChartUiState.Ready -> {
                    val current = state.current.format(monthNameFormat)
                    val card = state.card
                    if (card == null) {
                        NothingToDraw(
                            stringResource(R.string.habit_never_tracked, state.habit.name),
                            stringResource(R.string.habit_never_tracked_hint),
                            stringResource(R.string.month_habits_title, current),
                            onOpenMonthHabits,
                        )
                    } else Column(Modifier.fillMaxSize()) {
                        // The same switch as Insights, and the same choice (011 R23, R7).
                        ViewSwitch(state.view, onChoose)
                        val shown = monthLabel(card.progress.month, state.current)
                        val year = state.year
                        if (state.view == InsightsView.Year && year != null) {
                            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                                item(key = "year-intro") { Intro(stringResource(R.string.insights_year_intro), Modifier.padding(bottom = 12.dp)) }
                                item(key = "year-card") { YearCardView(year.habit.name, year.year, HabitPageYearPlotHeight) }
                            }
                        } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                            item(key = "intro") {
                                Intro(
                                    if (state.isPast) stringResource(R.string.habit_chart_past_intro, shown, current)
                                    else stringResource(R.string.habit_chart_intro, shown),
                                    Modifier.padding(bottom = 12.dp),
                                )
                            }
                            item(key = "card") {
                                HabitCardView(
                                    shown,
                                    card.progress,
                                    HabitPagePlotHeight,
                                    note = if (state.isPast) stringResource(R.string.habit_not_tracked_now, current) else null,
                                    // The month's goal under "December"; the top bar keeps the name alone (012 R44).
                                    goal = card.goal?.written,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * "This month" and "12 months" under the top bar (011 R5): full width less 16 dp, 40 dp tall, the chosen half sage
 * with an emerald check. TalkBack reads "This month, selected, 1 of 2" (R7).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ViewSwitch(view: InsightsView, onChoose: (InsightsView) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val buttonColors = SegmentedButtonDefaults.colors(
        activeContainerColor = colors.primaryContainer,
        activeContentColor = colors.onSurface,
        activeBorderColor = colors.outlineVariant,
        inactiveContainerColor = Color.Transparent,
        inactiveContentColor = colors.onSurfaceVariant,
        inactiveBorderColor = colors.outlineVariant,
    )
    val options = listOf(InsightsView.Month to R.string.insights_view_month, InsightsView.Year to R.string.insights_view_year)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
        options.forEachIndexed { index, (option, label) ->
            SegmentedButton(
                selected = view == option,
                onClick = { onChoose(option) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size, RoundedCornerShape(20.dp)),
                modifier = Modifier.heightIn(min = 40.dp),
                colors = buttonColors,
                border = BorderStroke(1.dp, colors.outlineVariant),
                icon = {
                    SegmentedButtonDefaults.Icon(view == option) {
                        Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(18.dp), tint = colors.primary)
                    }
                },
            ) {
                Text(stringResource(label), fontSize = 14.sp, fontWeight = if (view == option) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/** The line in moss under the top bar: the month, and how to read the chart (010 R5, R19). */
@Composable
private fun Intro(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.padding(horizontal = 4.dp),
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
