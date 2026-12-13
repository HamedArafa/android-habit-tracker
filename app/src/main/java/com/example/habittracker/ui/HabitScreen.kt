package com.example.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import com.example.habittracker.domain.Habit
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DateColumnWidth = 72.dp
private val MinHabitColumnWidth = 96.dp
private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy")
private val dayFormat = DateTimeFormatter.ofPattern("EEE d")

@Composable
fun HabitScreen(viewModel: HabitViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HabitScreenContent(
        state = state,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onToggle = viewModel::setCompleted,
        onRetry = viewModel::retryLoad,
        onAddHabit = viewModel::addHabit,
        onRenameHabit = viewModel::renameHabit,
        onRemoveHabit = { viewModel.removeHabit(it) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitScreenContent(
    state: HabitUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onToggle: (LocalDate, String, Boolean) -> Unit,
    onRetry: () -> Unit,
    onAddHabit: (String) -> com.example.habittracker.domain.HabitError?,
    onRenameHabit: (String, String) -> com.example.habittracker.domain.HabitError?,
    onRemoveHabit: (String) -> Unit,
) {
    var showManage by rememberSaveable { mutableStateOf(false) }
    val ready = state as? HabitUiState.Ready

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(ready?.month?.format(monthFormat).orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = onPreviousMonth, enabled = ready != null) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month))
                    }
                },
                actions = {
                    IconButton(onClick = onNextMonth, enabled = ready?.canGoToNextMonth == true) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month))
                    }
                    if (ready?.canEditHabits == true) {
                        IconButton(onClick = { showManage = true }) {
                            Icon(Icons.Default.Edit, stringResource(R.string.edit_habits))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                HabitUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                HabitUiState.LoadFailed -> CenteredMessage(stringResource(R.string.loading_failed)) {
                    Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
                }
                is HabitUiState.Ready -> Column(Modifier.fillMaxSize()) {
                    if (state.saveFailed) {
                        Text(
                            stringResource(R.string.save_failed),
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(12.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (state.habits.isEmpty()) {
                        val message = if (state.canEditHabits) R.string.empty_current_month else R.string.empty_past_month
                        CenteredMessage(stringResource(message)) {
                            if (state.canEditHabits) {
                                Button(onClick = { showManage = true }) { Text(stringResource(R.string.add_habit)) }
                            }
                        }
                    } else {
                        HabitGrid(state, onToggle)
                    }
                }
            }
        }
    }

    // The dialog is only reachable for the current month, but guard against a month rollover while open.
    if (showManage && ready?.canEditHabits == true) {
        ManageHabitsDialog(
            habits = ready.habits,
            onAdd = onAddHabit,
            onRename = onRenameHabit,
            onRemove = onRemoveHabit,
            onClose = { showManage = false },
        )
    }
}

@Composable
private fun CenteredMessage(text: String, action: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        Box(Modifier.padding(top = 16.dp)) { action() }
    }
}

/**
 * Fixed date column on the left (start) + habit columns that share one horizontal scroll state, so
 * the header and every row scroll together when there are more habits than fit on screen.
 */
@Composable
private fun HabitGrid(state: HabitUiState.Ready, onToggle: (LocalDate, String, Boolean) -> Unit) {
    val horizontalScroll = rememberScrollState()
    val listState = rememberLazyListState()
    val todayIndex = state.days.indexOfFirst { it.isToday }

    // Open on today (current month) or the top (past months); a little context above today.
    LaunchedEffect(state.month) {
        listState.scrollToItem(if (todayIndex >= 0) (todayIndex - 2).coerceAtLeast(0) else 0)
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columnWidth: Dp = maxOf(MinHabitColumnWidth, (maxWidth - DateColumnWidth) / state.habits.size)

        Column {
            GridRow(
                scroll = horizontalScroll,
                dateCell = {
                    Text(
                        stringResource(R.string.date_header),
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
                habits = state.habits,
                columnWidth = columnWidth,
                modifier = Modifier.padding(vertical = 12.dp),
            ) { habit ->
                Text(
                    habit.name,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            HorizontalDivider()

            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(state.days, key = { it.date.toEpochDay() }) { day ->
                    val background =
                        if (day.isToday) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface
                    GridRow(
                        scroll = horizontalScroll,
                        dateCell = {
                            Text(
                                day.date.format(dayFormat),
                                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                                color = if (day.isFuture) MaterialTheme.colorScheme.outline
                                else MaterialTheme.colorScheme.onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        habits = state.habits,
                        columnWidth = columnWidth,
                        modifier = Modifier.background(background),
                    ) { habit ->
                        HabitCheckbox(day, habit, onToggle)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun GridRow(
    scroll: androidx.compose.foundation.ScrollState,
    dateCell: @Composable () -> Unit,
    habits: List<Habit>,
    columnWidth: Dp,
    modifier: Modifier = Modifier,
    cell: @Composable (Habit) -> Unit,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(DateColumnWidth).padding(start = 16.dp), contentAlignment = Alignment.CenterStart) {
            dateCell()
        }
        Row(Modifier.weight(1f).horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
            habits.forEach { habit ->
                Box(Modifier.width(columnWidth), contentAlignment = Alignment.Center) { cell(habit) }
            }
        }
    }
}

@Composable
private fun HabitCheckbox(day: DayRow, habit: Habit, onToggle: (LocalDate, String, Boolean) -> Unit) {
    val description = stringResource(R.string.cell_description, habit.name, day.date.format(dayFormat))
    Checkbox(
        checked = habit.id in day.completed,
        onCheckedChange = { onToggle(day.date, habit.id, it) },
        enabled = day.isEditable,
        // Keep history legible: Material's default disabled colours fade ticks almost to nothing.
        colors = CheckboxDefaults.colors(
            disabledCheckedColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            disabledUncheckedColor = MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.semantics { contentDescription = description },
    )
}
