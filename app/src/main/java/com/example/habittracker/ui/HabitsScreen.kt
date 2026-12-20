package com.example.habittracker.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import java.time.YearMonth

@Composable
fun HabitsScreen(viewModel: HabitsViewModel, onOpen: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HabitsScreenContent(state, onRetry = viewModel::retryLoad, onOpen = onOpen)
}

/** An overview: every habit, with no buttons (006 R5); each row opens the habit's chart (010 R18). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsScreenContent(state: HabitsUiState, onRetry: () -> Unit, onOpen: (String) -> Unit = {}) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_habits), fontSize = 24.sp, fontWeight = FontWeight.Bold) },
                actions = { BrandMark(end = 12.dp) }, // the bar keeps 4 dp of its own
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                HabitsUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                HabitsUiState.LoadFailed -> LoadFailedMessage(onRetry)
                is HabitsUiState.Ready -> Overview(state, onOpen)
            }
        }
    }
}

@Composable
private fun Overview(state: HabitsUiState.Ready, onOpen: (String) -> Unit) {
    // Not kept when leaving the screen, so Archived is collapsed each time it opens (003 R15).
    var showArchived by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        if (state.saveFailed) SaveFailedBanner()
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            item(key = "hint") {
                Text(
                    // Also when every habit is archived: those are listed below (006, edge cases).
                    stringResource(if (state.rows.isEmpty()) R.string.habits_empty else R.string.habits_hint),
                    Modifier.padding(start = 8.dp, end = 8.dp, bottom = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            itemsIndexed(state.rows, key = { _, row -> row.habit.id }) { index, row ->
                CardItem(index, state.rows.size, outlined = true) { OverviewRow(row, state.month, onOpen) }
            }
            if (state.archived.isNotEmpty()) {
                item(key = "archived") {
                    ArchivedHeader(state.archived.size, showArchived) { showArchived = !showArchived }
                }
                if (showArchived) {
                    itemsIndexed(state.archived, key = { _, row -> row.habit.id }) { index, row ->
                        CardItem(index, state.archived.size, outlined = true) { OverviewRow(row, state.month, onOpen) }
                    }
                }
            }
        }
    }
}

/** The whole row opens the habit's chart, archived ones too, and its chevron says so (010 R18). */
@Composable
private fun OverviewRow(row: HabitRow, current: YearMonth, onOpen: (String) -> Unit) {
    Box(
        Modifier.clickable(
            role = Role.Button,
            onClickLabel = stringResource(R.string.habit_chart_open),
            onClick = { onOpen(row.habit.id) },
        ),
    ) {
        HabitRowLayout(row.habit.name, row.status.overviewText(current)) {
            Icon(
                painterResource(R.drawable.ic_chevron),
                contentDescription = null,
                Modifier.padding(end = 10.dp).size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ArchivedHeader(count: Int, expanded: Boolean, onToggle: () -> Unit) {
    val stateText = stringResource(if (expanded) R.string.expanded else R.string.collapsed)
    Row(
        Modifier
            .padding(top = 12.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = stateText }
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        Text(stringResource(R.string.archived_count, count), Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = color)
        Icon(if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, contentDescription = null, tint = color)
    }
}

@Composable
private fun HabitStatus.overviewText(current: YearMonth): String {
    val monthName = current.format(monthNameFormat)
    return when (this) {
        is HabitStatus.Tracking -> stringResource(R.string.status_tracked_in, monthName)
        is HabitStatus.OffKept -> pluralStringResource(R.plurals.status_kept_in, checkmarks, checkmarks, monthName)
        is HabitStatus.LastTracked -> lastTrackedText(month, current)
        HabitStatus.NeverTracked -> stringResource(R.string.status_never)
    }
}
