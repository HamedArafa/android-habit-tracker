package com.example.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import com.example.habittracker.domain.DeletedHabit
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import kotlinx.coroutines.launch
import java.time.YearMonth

@Composable
fun HabitsScreen(viewModel: HabitsViewModel, onChooseHabits: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HabitsScreenContent(
        state = state,
        onChooseHabits = onChooseHabits,
        onCreate = viewModel::createHabit,
        onRestoreFromSheet = viewModel::restoreFromSheet,
        onNewHabitClosed = viewModel::newHabitSheetClosed,
        onAddToMonth = { viewModel.addToCurrentMonth(it) },
        onRename = viewModel::renameHabit,
        onArchive = viewModel::archiveHabit,
        onDelete = viewModel::deleteHabit,
        onUndoDelete = { viewModel.undoDelete(it) },
        onRestore = viewModel::restoreHabit,
        onRetry = viewModel::retryLoad,
    )
}

private enum class SnackAction { AddToMonth, Undo }

/** The action's text is worked out when drawn, so its month is right after a month rollover (003 R11). */
private class HabitSnack(override val message: String, val action: SnackAction?) : SnackbarVisuals {
    override val actionLabel: String? = null
    override val duration = SnackbarDuration.Long
    override val withDismissAction = false
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsScreenContent(
    state: HabitsUiState,
    onChooseHabits: () -> Unit,
    onCreate: (String) -> CreateResult,
    onRestoreFromSheet: (Habit) -> HabitError?,
    onNewHabitClosed: () -> Added?,
    onAddToMonth: (String) -> Unit,
    onRename: (String, String) -> HabitError?,
    onArchive: (String) -> HabitError?,
    onDelete: (String) -> DeletedHabit?,
    onUndoDelete: (DeletedHabit) -> Unit,
    onRestore: (String, String?) -> HabitError?,
    onRetry: () -> Unit,
) {
    val ready = state as? HabitsUiState.Ready
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalContext.current.resources
    var showNewHabit by rememberSaveable { mutableStateOf(false) }
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    var restoringId by rememberSaveable { mutableStateOf<String?>(null) }

    fun show(message: String, action: SnackAction?, onAction: () -> Unit = {}) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(HabitSnack(message, action)) == SnackbarResult.ActionPerformed) onAction()
        }
    }

    // While the month is empty the card offers the next step instead (003 R12).
    val monthHasHabits = ready?.rows?.any { it.inUse } == true

    // Also ends the Undo of a delete, whose name may be taken in the sheet (004, edge cases).
    fun openNewHabit() {
        snackbar.currentSnackbarData?.dismiss()
        showNewHabit = true
    }

    fun openRename(id: String) {
        snackbar.currentSnackbarData?.dismiss()
        renamingId = id
    }

    fun restored(habit: Habit, name: String = habit.name) = show(
        resources.getString(R.string.restored, name),
        SnackAction.AddToMonth.takeIf { monthHasHabits },
    ) { onAddToMonth(habit.id) }

    fun restore(habit: Habit) {
        when (onRestore(habit.id, null)) {
            null -> restored(habit)
            HabitError.DuplicateName -> restoringId = habit.id
            else -> Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_habits), fontSize = 24.sp, fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            if (ready != null && ready.rows.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = ::openNewHabit,
                    // Labelled here: this button hides its text from screen readers.
                    icon = { Icon(Icons.Default.Add, stringResource(R.string.new_habit)) },
                    text = { Text(stringResource(R.string.new_habit), fontWeight = FontWeight.SemiBold) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                val label = when ((data.visuals as HabitSnack).action) {
                    SnackAction.AddToMonth -> ready?.let { stringResource(R.string.add_to_month, it.month.format(monthNameFormat)) }
                    SnackAction.Undo -> stringResource(R.string.undo)
                    null -> null
                }
                ActionSnackbar(data.visuals.message, label, onAction = data::performAction)
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                HabitsUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                HabitsUiState.LoadFailed -> LoadFailedMessage(onRetry)
                is HabitsUiState.Ready -> Library(
                    state = state,
                    onNewHabit = ::openNewHabit,
                    onChooseHabits = onChooseHabits,
                    onRename = ::openRename,
                    onArchive = { habit ->
                        if (onArchive(habit.id) == null) {
                            show(resources.getString(R.string.archived_message, habit.name), SnackAction.Undo) { onRestore(habit.id, null) }
                        }
                    },
                    onDelete = { habit ->
                        onDelete(habit.id)?.let { deleted ->
                            show(resources.getString(R.string.deleted_message, habit.name), SnackAction.Undo) { onUndoDelete(deleted) }
                        }
                    },
                    onRestore = ::restore,
                )
            }
        }
    }

    if (ready == null) return
    if (showNewHabit) {
        NewHabitSheet(
            names = ready.names,
            onCreate = { name -> (onCreate(name) as? CreateResult.Rejected)?.error },
            onRestore = onRestoreFromSheet,
            onDismiss = {
                showNewHabit = false
                // Only now: while it is open the sheet hides the snackbar (004 R8).
                onNewHabitClosed()?.let { (habit, restored) ->
                    show(
                        resources.getString(if (restored) R.string.restored else R.string.created, habit.name),
                        SnackAction.AddToMonth,
                    ) { onAddToMonth(habit.id) }
                }
            },
        )
    }
    ready.rows.firstOrNull { it.habit.id == renamingId }?.let { row ->
        RenameHabitSheet(
            habit = row.habit,
            names = ready.names,
            onRename = { onRename(row.habit.id, it) },
            onDismiss = { renamingId = null },
        )
    }
    // Also looked up in the library: while the sheet closes the habit is no longer archived.
    (ready.archived + ready.rows).firstOrNull { it.habit.id == restoringId }?.let { row ->
        RestoreWithNameSheet(
            habit = row.habit,
            names = ready.names,
            onRestore = { name -> onRestore(row.habit.id, name).also { if (it == null) restored(row.habit, name.trim()) } },
            onDismiss = { restoringId = null },
        )
    }
}

@Composable
private fun Library(
    state: HabitsUiState.Ready,
    onNewHabit: () -> Unit,
    onChooseHabits: () -> Unit,
    onRename: (String) -> Unit,
    onArchive: (Habit) -> Unit,
    onDelete: (Habit) -> Unit,
    onRestore: (Habit) -> Unit,
) {
    // Not kept when leaving the screen, so Archived is collapsed each time it opens (003 R15).
    var showArchived by rememberSaveable { mutableStateOf(false) }
    val monthName = state.month.format(monthNameFormat)

    Column(Modifier.fillMaxSize()) {
        if (state.saveFailed) SaveFailedBanner()
        LazyColumn(
            Modifier.fillMaxSize(),
            // Room under the last row so the New habit button never covers it.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
        ) {
            when {
                state.rows.isEmpty() -> item(key = "empty") { EmptyLibrary(onNewHabit) }
                state.monthIsEmpty -> item(key = "month empty") { MonthStillEmpty(monthName, onChooseHabits) }
                else -> item(key = "hint") {
                    Text(
                        stringResource(R.string.library_hint),
                        Modifier.padding(start = 8.dp, end = 8.dp, bottom = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            itemsIndexed(state.rows, key = { _, row -> row.habit.id }) { index, row ->
                CardItem(index, state.rows.size, outlined = true) {
                    HabitRowLayout(row.habit.name, row.status.libraryText(state.month)) {
                        val used = row.habit.id in state.usedIds
                        RowMenu(
                            row,
                            monthName,
                            used = used,
                            onRename = { onRename(row.habit.id) },
                            onRemove = { if (used) onArchive(row.habit) else onDelete(row.habit) },
                        )
                    }
                }
            }
            if (state.archived.isNotEmpty()) {
                item(key = "archived") {
                    ArchivedHeader(state.archived.size, showArchived) { showArchived = !showArchived }
                }
                if (showArchived) {
                    itemsIndexed(state.archived, key = { _, row -> row.habit.id }) { index, row ->
                        CardItem(index, state.archived.size, outlined = true) {
                            HabitRowLayout(row.habit.name, row.status.libraryText(state.month)) {
                                val label = stringResource(R.string.restore_habit, row.habit.name)
                                TextButton(
                                    onClick = { onRestore(row.habit) },
                                    Modifier.heightIn(min = 48.dp).semantics { contentDescription = label },
                                ) { Text(stringResource(R.string.restore), fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** First launch: what used to be the one-time starter screen (003 R1, R7). */
@Composable
private fun EmptyLibrary(onNewHabit: () -> Unit) {
    Column(
        Modifier.padding(start = 8.dp, end = 8.dp, top = 72.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DecorativeWeek()
        Text(
            stringResource(R.string.library_empty_title),
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            stringResource(R.string.library_empty_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(onNewHabit, Modifier.fillMaxWidth().padding(top = 20.dp).heightIn(min = 52.dp)) {
            Icon(Icons.Default.Add, contentDescription = null, Modifier.size(20.dp))
            Text(stringResource(R.string.create_first_habit), Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun DecorativeWeek() {
    val primary = MaterialTheme.colorScheme.primary
    val light = MaterialTheme.colorScheme.primaryContainer
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val shape = RoundedCornerShape(6.dp)
    Row(Modifier.padding(bottom = 12.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(primary, primary, light, primary, null, empty, empty).forEach { fill ->
            Box(Modifier.size(20.dp).then(if (fill != null) Modifier.background(fill, shape) else Modifier.border(2.dp, primary, shape)))
        }
    }
}

/** The library has habits, the month has none: the next step (003 R12). */
@Composable
private fun MonthStillEmpty(monthName: String, onChooseHabits: () -> Unit) {
    Column(
        Modifier
            .padding(bottom = 16.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(20.dp))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val color = MaterialTheme.colorScheme.onPrimaryContainer
        Text(
            stringResource(R.string.month_still_empty_title, monthName),
            Modifier.semantics { heading() },
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = color,
        )
        Text(stringResource(R.string.month_still_empty_body), style = MaterialTheme.typography.bodyMedium, color = color)
        Button(onChooseHabits, Modifier.fillMaxWidth().padding(top = 10.dp).heightIn(min = 48.dp)) {
            Text(stringResource(R.string.choose_habits_for, monthName), fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Rename, and Archive for a habit that is [used] or Delete for one that never was (004 R9). */
@Composable
private fun RowMenu(row: HabitRow, monthName: String, used: Boolean, onRename: () -> Unit, onRemove: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                Icons.Default.MoreVert,
                stringResource(R.string.more_options, row.habit.name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { open = false; onRename() })
            DropdownMenuItem(
                text = {
                    Column {
                        Text(stringResource(if (used) R.string.archive else R.string.delete))
                        if (row.inUse) {
                            // Readable although the item is disabled: it says what to do first (003 R14).
                            Text(
                                stringResource(R.string.remove_first, monthName),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                enabled = !row.inUse,
                onClick = { open = false; onRemove() },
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
private fun HabitStatus.libraryText(current: YearMonth): String {
    val monthName = current.format(monthNameFormat)
    return when (this) {
        is HabitStatus.Tracking -> stringResource(R.string.status_tracked_in, monthName)
        is HabitStatus.OffKept -> pluralStringResource(R.plurals.status_kept_in, checkmarks, checkmarks, monthName)
        is HabitStatus.Ticked -> pluralStringResource(R.plurals.status_ticked, checkmarks, checkmarks)
        is HabitStatus.LastTracked -> lastTrackedText(month, current)
        HabitStatus.NeverTracked -> stringResource(R.string.status_never)
    }
}
