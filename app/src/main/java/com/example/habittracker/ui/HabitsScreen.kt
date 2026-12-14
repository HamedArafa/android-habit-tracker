package com.example.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import com.example.habittracker.domain.HabitError
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val monthYearFormat = DateTimeFormatter.ofPattern("MMMM yyyy")

@Composable
fun HabitsScreen(viewModel: HabitsViewModel, onBack: () -> Unit) {
    // Sections are decided once per visit, so rows never jump while toggling (002 R16).
    LaunchedEffect(Unit) { viewModel.screenOpened() }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HabitsScreenContent(
        state = state,
        onBack = onBack,
        onLink = { viewModel.link(it) },
        onUnlink = viewModel::unlink,
        onUndoUnlink = { viewModel.undoUnlink(it) },
        onCreate = viewModel::createHabit,
        onRename = viewModel::renameHabit,
        onDelete = { viewModel.deleteHabit(it) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsScreenContent(
    state: HabitsUiState,
    onBack: () -> Unit,
    onLink: (String) -> Unit,
    onUnlink: (String) -> Unlinked?,
    onUndoUnlink: (Unlinked) -> Unit,
    onCreate: (String, Boolean) -> HabitError?,
    onRename: (String, String) -> HabitError?,
    onDelete: (String) -> Unit,
) {
    val ready = state as? HabitsUiState.Ready
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalContext.current.resources
    var showNewHabit by rememberSaveable { mutableStateOf(false) }
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<String?>(null) }

    fun unlink(id: String) {
        val unlinked = onUnlink(id) ?: return
        val monthName = unlinked.month.format(monthNameFormat)
        val message = if (unlinked.checkmarksKept > 0) {
            resources.getQuantityString(R.plurals.unlinked_kept, unlinked.checkmarksKept, unlinked.name, monthName, unlinked.checkmarksKept)
        } else {
            resources.getString(R.string.unlinked, unlinked.name, monthName)
        }
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message, actionLabel = resources.getString(R.string.undo), duration = SnackbarDuration.Long)
            // The rules refuse an undo once the month has ended; the snackbar is simply gone then.
            if (result == SnackbarResult.ActionPerformed) onUndoUnlink(unlinked)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.habits_title), fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_to_month))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            if (ready != null) {
                ExtendedFloatingActionButton(
                    onClick = { showNewHabit = true },
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.new_habit), fontWeight = FontWeight.SemiBold) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                HabitsUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                HabitsUiState.LoadFailed -> CenteredMessage(stringResource(R.string.loading_failed)) {}
                is HabitsUiState.Ready -> HabitsList(
                    state = state,
                    onSetLinked = { id, on -> if (on) onLink(id) else unlink(id) },
                    onRename = { renamingId = it },
                    onDelete = { deletingId = it },
                )
            }
        }
    }

    if (ready != null && showNewHabit) {
        HabitNameSheet(
            month = ready.month,
            library = ready.libraryHabits,
            linkedNow = ready.linkedNow,
            onDismiss = { showNewHabit = false },
            onCreate = onCreate,
            onTrackExisting = { id -> onLink(id); null },
        )
    }
    val renaming = ready?.libraryHabits?.firstOrNull { it.id == renamingId }
    if (ready != null && renaming != null) {
        HabitNameSheet(
            month = ready.month,
            library = ready.libraryHabits,
            linkedNow = ready.linkedNow,
            onDismiss = { renamingId = null },
            onCreate = { _, _ -> null },
            onTrackExisting = { null },
            renaming = renaming,
            onRename = onRename,
        )
    }
    val deleting = ready?.let { (it.tracking + it.library).firstOrNull { row -> row.habit.id == deletingId } }
    if (ready != null && deleting != null) {
        DeleteHabitDialog(
            row = deleting,
            month = ready.month,
            onConfirm = { onDelete(deleting.habit.id); deletingId = null },
            onDismiss = { deletingId = null },
        )
    }
}

@Composable
private fun HabitsList(
    state: HabitsUiState.Ready,
    onSetLinked: (String, Boolean) -> Unit,
    onRename: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val monthName = state.month.format(monthNameFormat)
    Column(Modifier.fillMaxSize()) {
        if (state.saveFailed) SaveFailedBanner()
        LazyColumn(
            Modifier.fillMaxSize(),
            // Room under the last row so the New habit button never covers its switch.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
        ) {
            item(key = "header") {
                Column(Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        pluralStringResource(R.plurals.habits_count, state.linkedCount, state.linkedCount, monthName),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(R.string.habits_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (state.tracking.isEmpty() && state.library.isEmpty()) {
                item(key = "empty") {
                    Text(
                        stringResource(R.string.library_empty),
                        Modifier.padding(8.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            section("tracking", R.string.section_tracking, state.tracking, state.month, onSetLinked, onRename, onDelete)
            section("library", R.string.section_library, state.library, state.month, onSetLinked, onRename, onDelete)
        }
    }
}

private fun LazyListScope.section(
    key: String,
    title: Int,
    rows: List<HabitRow>,
    month: YearMonth,
    onSetLinked: (String, Boolean) -> Unit,
    onRename: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    if (rows.isEmpty()) return
    item(key = "$key-title") {
        SectionLabel(stringResource(title), Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp))
    }
    itemsIndexed(rows, key = { _, row -> row.habit.id }) { index, row ->
        val top = if (index == 0) 18.dp else 0.dp
        val bottom = if (index == rows.lastIndex) 18.dp else 0.dp
        Column(
            Modifier
                .padding(bottom = if (index == rows.lastIndex) 20.dp else 0.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceContainerLowest,
                    RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
                ),
        ) {
            HabitListRow(row, month, onSetLinked, onRename, onDelete)
            if (index != rows.lastIndex) HorizontalDivider(Modifier.padding(start = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun HabitListRow(
    row: HabitRow,
    month: YearMonth,
    onSetLinked: (String, Boolean) -> Unit,
    onRename: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    val monthName = month.format(monthNameFormat)
    var menuOpen by remember { mutableStateOf(false) }
    val switchLabel = stringResource(R.string.track_in, row.habit.name, monthName)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                row.habit.name,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (row.linked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                row.status.text(month),
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = row.linked,
            onCheckedChange = { onSetLinked(row.habit.id, it) },
            modifier = Modifier.semantics { contentDescription = switchLabel },
        )
        // Delete lives in the overflow menu, never as an inline icon (002 R17).
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    Icons.Default.MoreVert,
                    stringResource(R.string.more_options, row.habit.name),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.rename)) },
                    onClick = { menuOpen = false; onRename(row.habit.id) },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) },
                    onClick = { menuOpen = false; onDelete(row.habit.id) },
                )
            }
        }
    }
}

/** "Last tracked in October", or "October 2025" when it was another year. */
@Composable
private fun HabitStatus.text(current: YearMonth): String = when (this) {
    is HabitStatus.Tracking -> stringResource(R.string.status_tracking, done, daysSoFar)
    is HabitStatus.OffKept -> pluralStringResource(R.plurals.status_off_kept, checkmarks, checkmarks)
    is HabitStatus.LastTracked -> stringResource(
        R.string.status_last_tracked,
        month.format(if (month.year == current.year) monthNameFormat else monthYearFormat),
    )
    HabitStatus.NeverTracked -> stringResource(R.string.status_never)
}

@Composable
internal fun SectionLabel(text: String, modifier: Modifier) {
    Text(
        text.uppercase(),
        modifier,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
