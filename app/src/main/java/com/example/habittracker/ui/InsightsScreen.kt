package com.example.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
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

/** This month's cards, best first, or the last 6 or 12 months' (010 R4 to R16, 011 R5 to R17, 014 R12). */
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
                    ViewSwitch(state.view, InsightsView.entries, onChoose)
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
                                item(key = "year-intro") { Intro(spanIntro(state.view)) }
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
                        BarTitle(state.habit.name)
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
                        // A habit this month doesn't track has "6 months | 12 months" only (014 R18).
                        ViewSwitch(state.view, state.views, onChoose)
                        val shown = monthLabel(card.progress.month, state.current)
                        val year = state.year
                        if (state.view.isSpan && year != null) {
                            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                                item(key = "year-intro") { Intro(spanIntro(state.view), Modifier.padding(bottom = 12.dp)) }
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

/** The intro of "6 months" or "12 months" (011 R9, 014 R27). */
@Composable
private fun spanIntro(view: InsightsView): String =
    stringResource(if (view == InsightsView.HalfYear) R.string.insights_half_year_intro else R.string.insights_year_intro)

/**
 * "This month | 6 months | 12 months" under the top bar (011 R5, 014 R25), or [views] of them: equal segments across
 * the width less 16 dp, at least 40 dp tall, the chosen one sage with an emerald check. When a label doesn't fit on one
 * line (200 % font on a 360 dp phone), every label may wrap to two centred lines and the switch grows to the tallest.
 * The check shows whenever every label fits on one line beside it, and is left out otherwise so the words fit. TalkBack reads "6 months, selected, 2 of 3" (R14).
 *
 * Drawn here rather than with Material's segmented buttons, which keep the check's room even without it: there,
 * "months" at 200 % was cut to "month" on a 360 dp phone. A word wider than its segment even then makes the labels'
 * text smaller, just enough to fit, rather than cutting it.
 */
@Composable
private fun ViewSwitch(view: InsightsView, views: List<InsightsView>, onChoose: (InsightsView) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val options = views.map { it to stringResource(it.label) }
    val measurer = rememberTextMeasurer()
    // Measured and drawn with one style, letter spacing included, so what is measured is what is drawn.
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
    val shape = RoundedCornerShape(20.dp)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
        val density = LocalDensity.current
        val segment = with(density) { (maxWidth / options.size).toPx() - 1.dp.toPx() }
        val padding = with(density) { SwitchPadding.toPx() * 2 }
        val check = with(density) { SwitchCheck.toPx() }
        val labels = options.map { measurer.measure(it.second, style).size.width.toFloat() }
        val wraps = !labelsFit(labels, segment - padding)
        val showCheck = labelsFit(labels, segment - padding - check)
        val words = options.flatMap { it.second.split(' ') }.map { measurer.measure(it, style).size.width.toFloat() }
        val scale = if (wraps) labelScale(words, segment - padding) else 1f
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .heightIn(min = 40.dp)
                .clip(shape)
                .border(1.dp, colors.outlineVariant, shape)
                .selectableGroup()
                .semantics { collectionInfo = CollectionInfo(rowCount = 1, columnCount = options.size) },
        ) {
            options.forEachIndexed { index, (option, label) ->
                if (index > 0) Box(Modifier.fillMaxHeight().width(1.dp).background(colors.outlineVariant))
                val selected = view == option
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (selected) colors.primaryContainer else Color.Transparent)
                        .selectable(selected, role = Role.RadioButton, onClick = { onChoose(option) })
                        .semantics { collectionItemInfo = CollectionItemInfo(0, 1, index, 1) }
                        .padding(horizontal = SwitchPadding, vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (selected && showCheck) {
                        Icon(Icons.Filled.Check, contentDescription = null, Modifier.size(18.dp), tint = colors.primary)
                        Spacer(Modifier.width(SwitchCheck - 18.dp))
                    }
                    Text(
                        label,
                        style = style.copy(fontSize = style.fontSize * scale, lineHeight = style.lineHeight * scale),
                        color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = if (wraps) 2 else 1,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** A segment's padding at each side, and the check with its gap (014 R25). */
private val SwitchPadding = 6.dp
private val SwitchCheck = 22.dp

/** Whether every label fits on one line in [room] pixels (014 R25): with the check's room taken off, or without. */
internal fun labelsFit(widths: List<Float>, room: Float): Boolean = widths.all { it <= room }

/** How much the labels' text shrinks so the widest word fits in [room] pixels: 1 when it fits as it is. */
internal fun labelScale(wordWidths: List<Float>, room: Float): Float {
    val widest = wordWidths.maxOrNull() ?: return 1f
    return if (widest <= room || widest <= 0f) 1f else room / widest * 0.97f
}

private val InsightsView.label: Int get() = when (this) {
    InsightsView.Month -> R.string.insights_view_month
    InsightsView.HalfYear -> R.string.insights_view_half_year
    InsightsView.Year -> R.string.insights_view_year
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
