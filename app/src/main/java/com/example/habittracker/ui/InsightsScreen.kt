package com.example.habittracker.ui

import androidx.compose.foundation.layout.Arrangement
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
    InsightsScreenContent(state, onAddHabits, onRetry = viewModel::retryLoad)
}

/** A card per habit tracked this month, in Month's order (010 R4 to R16). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InsightsScreenContent(state: InsightsUiState, onAddHabits: () -> Unit, onRetry: () -> Unit) {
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
                is InsightsUiState.Ready -> {
                    val monthName = state.month.format(monthNameFormat)
                    if (state.cards.isEmpty()) {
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
                            item(key = "intro") { Intro(stringResource(R.string.insights_intro, monthName)) }
                            items(state.cards, key = { it.habit.id }) { card ->
                                HabitCardView(card.habit.name, card.progress, InsightsPlotHeight)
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
    HabitChartScreenContent(state, onBack, onOpenMonthHabits, onRetry = viewModel::retryLoad)
}

/** A habit's own chart, opened from Habits (010 R18 to R22). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitChartScreenContent(state: HabitChartUiState, onBack: () -> Unit, onOpenMonthHabits: () -> Unit, onRetry: () -> Unit) {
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
                    } else {
                        val shown = monthLabel(card.progress.month, state.current)
                        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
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
                                )
                            }
                        }
                    }
                }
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
