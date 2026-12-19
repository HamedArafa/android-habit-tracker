package com.example.habittracker.ui

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.material3.Surface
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
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import com.example.habittracker.domain.DeletedHabit
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import java.time.YearMonth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** A second tap this soon could hit a habit that just moved under the finger (003 R8). */
private const val MoveGuardMillis = 350L

/** How long a habit opened from its name in Month stays tinted, before it fades (008 R20). */
private const val HighlightMillis = 2_000L

/**
 * [focus] is a habit whose name was tapped in Month: it is scrolled into view and tinted for a moment, then
 * [onFocusShown] is called so it happens once (008 R20).
 */
@Composable
fun MonthHabitsScreen(viewModel: MonthHabitsViewModel, focus: String?, onFocusShown: () -> Unit, onBack: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MonthHabitsScreenContent(
        state = state,
        focus = focus,
        onFocusShown = onFocusShown,
        onBack = onBack,
        onCreate = viewModel::createHabit,
        onTrackFromSheet = viewModel::trackFromSheet,
        onLink = viewModel::link,
        onUnlink = viewModel::unlink,
        onUndoUnlink = { viewModel.undoUnlink(it) },
        onRename = viewModel::renameHabit,
        onDelete = viewModel::deleteHabit,
        onUndoDelete = { viewModel.undoDelete(it) },
        onRetry = viewModel::retryLoad,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthHabitsScreenContent(
    state: MonthHabitsUiState,
    focus: String?,
    onFocusShown: () -> Unit,
    onBack: () -> Unit,
    onCreate: (String) -> CreateResult,
    onTrackFromSheet: (String) -> CreateResult,
    onLink: (id: String, newName: String?) -> HabitError?,
    onUnlink: (String) -> Unlinked?,
    onUndoUnlink: (Unlinked) -> Unit,
    onRename: (String, String) -> HabitError?,
    onDelete: (String) -> DeletedHabit?,
    onUndoDelete: (DeletedHabit) -> Unit,
    onRetry: () -> Unit,
) {
    val ready = state as? MonthHabitsUiState.Ready
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalContext.current.resources

    // Undo is for the month it happened in, so its snackbar goes when the month does.
    LaunchedEffect(ready?.month) { snackbar.currentSnackbarData?.dismiss() }

    var showCreate by rememberSaveable { mutableStateOf(false) }
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    var trackingId by rememberSaveable { mutableStateOf<String?>(null) }

    fun showWithUndo(message: String, onUndo: () -> Unit) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message, actionLabel = resources.getString(R.string.undo), duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onUndo()
        }
    }

    // Undo is only for the last change, so every other change ends it. Otherwise it could still say that a
    // habit is out of the month after that habit was added back (003 R9), or its name could be taken by then.
    fun endUndo() {
        snackbar.currentSnackbarData?.dismiss()
    }

    fun link(id: String) {
        if (onLink(id, null) == HabitError.DuplicateName) trackingId = id
        endUndo()
    }

    fun unlink(id: String) {
        val unlinked = onUnlink(id) ?: return
        val monthName = monthLabel(unlinked.month, ready?.currentMonth ?: unlinked.month)
        val message = if (unlinked.checkmarksKept > 0) {
            resources.getQuantityString(R.plurals.removed_kept, unlinked.checkmarksKept, unlinked.name, monthName, unlinked.checkmarksKept)
        } else {
            resources.getString(R.string.removed, unlinked.name, monthName)
        }
        showWithUndo(message) { onUndoUnlink(unlinked) }
    }

    fun delete(habit: Habit) {
        val deleted = onDelete(habit.id) ?: return
        showWithUndo(resources.getString(R.string.deleted_message, habit.name)) { onUndoDelete(deleted) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    if (ready != null) {
                        Text(stringResource(R.string.month_habits_title, monthLabel(ready.month, ready.currentMonth)), fontWeight = FontWeight.SemiBold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back_to_month))
                    }
                },
                actions = { BrandMark(end = 12.dp) }, // the bar keeps 4 dp of its own
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        floatingActionButton = {
            if (ready != null) {
                ExtendedFloatingActionButton(
                    onClick = { endUndo(); showCreate = true },
                    // Labelled here: this button hides its text from screen readers.
                    icon = { Icon(Icons.Default.Add, stringResource(R.string.create_habit)) },
                    text = { Text(stringResource(R.string.create_habit), fontWeight = FontWeight.SemiBold) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
        },
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                ActionSnackbar(data.visuals.message, data.visuals.actionLabel, onAction = data::performAction)
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                MonthHabitsUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                MonthHabitsUiState.LoadFailed -> LoadFailedMessage(onRetry)
                is MonthHabitsUiState.Ready -> Sections(
                    state = state,
                    focus = focus,
                    onFocusShown = onFocusShown,
                    onLink = ::link,
                    onUnlink = ::unlink,
                    onRename = { endUndo(); renamingId = it.id },
                    onDelete = ::delete,
                )
            }
        }
    }

    if (ready == null) return
    if (showCreate) CreateHabitSheet(ready, onCreate, onTrackFromSheet, onDismiss = { showCreate = false })
    ready.names.firstOrNull { it.id == renamingId }?.let { habit ->
        RenameHabitSheet(habit, ready.names, onRename = { onRename(habit.id, it) }, onDismiss = { renamingId = null })
    }
    ready.names.firstOrNull { it.id == trackingId }?.let { habit ->
        TrackWithNameSheet(habit, ready.names, onTrack = { onLink(habit.id, it) }, onDismiss = { trackingId = null })
    }
}

@Composable
private fun Sections(
    state: MonthHabitsUiState.Ready,
    focus: String?,
    onFocusShown: () -> Unit,
    onLink: (String) -> Unit,
    onUnlink: (String) -> Unit,
    onRename: (Habit) -> Unit,
    onDelete: (Habit) -> Unit,
) {
    val monthName = monthLabel(state.month, state.currentMonth)
    val listState = rememberLazyListState()

    // Adding removes a row from Not tracked and adds one above it. By default the list follows the first
    // visible row's key, which would shift the rows below the tapped one when the first section is
    // scrolled away. Keeping the scroll position instead leaves them where they are (003 R8).
    val order = state.linked.map { it.habit.id } to state.notTracked.map { it.habit.id }
    val shown = remember { arrayOf(order) }
    if (shown[0] != order) {
        shown[0] = order
        Snapshot.withoutReadObservation {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }

    // The habit whose name was tapped in Month: in view, tinted sage with an emerald bar, then fading (008 R20).
    var highlighted by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(focus) {
        val id = focus ?: return@LaunchedEffect
        onFocusShown()
        val index = state.linked.indexOfFirst { it.habit.id == id }
        if (index < 0) return@LaunchedEffect
        val row = index + 2 // after the hint and the section's title
        val visible = listState.layoutInfo.visibleItemsInfo
        if (visible.none { it.index == row && it.offset >= 0 && it.offset + it.size <= listState.layoutInfo.viewportEndOffset }) {
            listState.scrollToItem(row, scrollOffset = -listState.layoutInfo.viewportSize.height / 3)
        }
        highlighted = id
        delay(HighlightMillis)
        highlighted = null
    }

    val lastMove = remember { longArrayOf(0L) }
    fun guarded(move: () -> Unit) {
        val now = SystemClock.uptimeMillis()
        if (now - lastMove[0] < MoveGuardMillis) return
        lastMove[0] = now
        move()
    }

    Column(Modifier.fillMaxSize()) {
        if (state.saveFailed) SaveFailedBanner()
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            // Room under the last row so the Create habit button never covers it.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
        ) {
            item(key = "hint") {
                Text(
                    if (state.isPast) stringResource(R.string.past_month_habits_hint, monthName)
                    else stringResource(R.string.month_habits_hint),
                    Modifier.padding(horizontal = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item(key = "in month") { SectionTitle(stringResource(R.string.section_tracked, monthName)) }
            if (state.linked.isEmpty()) {
                item(key = "month empty") { EmptySection(stringResource(if (state.notTracked.isEmpty()) R.string.section_create_first else R.string.section_month_empty)) }
            }
            itemsIndexed(state.linked, key = { _, row -> row.habit.id }) { index, row ->
                CardItem(index, state.linked.size, Modifier.animateItem()) {
                    Highlight(row.habit.id == highlighted) {
                        HabitRowLayout(row.habit.name, row.status.monthText(state.currentMonth)) {
                            RowMenu(
                                row.habit,
                                canDelete = row.habit.id !in state.usedIds,
                                onRename = { onRename(row.habit) },
                                onDelete = { onDelete(row.habit) },
                            )
                            MoveButton(
                                painterResource(R.drawable.ic_remove),
                                stringResource(R.string.stop_tracking_habit_in, row.habit.name, monthName),
                                filled = false,
                            ) { guarded { onUnlink(row.habit.id) } }
                        }
                    }
                }
            }
            item(key = "not tracked") { SectionTitle(stringResource(R.string.section_not_tracked)) }
            if (state.notTracked.isEmpty()) {
                item(key = "not tracked empty") {
                    EmptySection(
                        if (state.linked.isEmpty()) stringResource(R.string.section_no_habits)
                        else stringResource(R.string.section_all_tracked, monthName),
                    )
                }
            }
            itemsIndexed(state.notTracked, key = { _, row -> row.habit.id }) { index, row ->
                CardItem(index, state.notTracked.size, Modifier.animateItem()) {
                    HabitRowLayout(row.habit.name, row.status.monthText(state.currentMonth)) {
                        RowMenu(
                            row.habit,
                            canDelete = row.habit.id !in state.usedIds,
                            onRename = { onRename(row.habit) },
                            onDelete = { onDelete(row.habit) },
                        )
                        MoveButton(
                            rememberVectorPainter(Icons.Default.Add),
                            stringResource(R.string.track_habit_in, row.habit.name, monthName),
                            filled = true,
                        ) { guarded { onLink(row.habit.id) } }
                    }
                }
            }
        }
    }
}

/** Sage with an emerald bar at its start while [on], fading in and out. */
@Composable
private fun Highlight(on: Boolean, content: @Composable () -> Unit) {
    val strength by animateFloatAsState(if (on) 1f else 0f, tween(if (on) 200 else 600), label = "highlight")
    val tint = MaterialTheme.colorScheme.primaryContainer
    val bar = MaterialTheme.colorScheme.primary
    Box(
        Modifier.drawBehind {
            if (strength > 0f) {
                drawRect(tint.copy(alpha = strength))
                val width = 4.dp.toPx()
                drawRect(bar.copy(alpha = strength), topLeft = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f, 0f), size = Size(width, size.height))
            }
        },
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(start = 8.dp, end = 8.dp, top = 20.dp, bottom = 8.dp).semantics { heading() },
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun EmptySection(text: String) {
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
    Box(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val line = 1.5.dp.toPx()
                drawRoundRect(
                    outline,
                    topLeft = Offset(line / 2, line / 2),
                    size = Size(size.width - line, size.height - line),
                    cornerRadius = CornerRadius(18.dp.toPx()),
                    style = Stroke(line, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx()))),
                )
            }
            .heightIn(min = 64.dp)
            .padding(16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Rename, and Delete for a habit that was never ticked (006 R2, R11). */
@Composable
private fun RowMenu(habit: Habit, canDelete: Boolean, onRename: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                Icons.Default.MoreVert,
                stringResource(R.string.more_options, habit.name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { open = false; onRename() })
            if (canDelete) {
                DropdownMenuItem(text = { Text(stringResource(R.string.delete)) }, onClick = { open = false; onDelete() })
            }
        }
    }
}

/** "+" or "−": a 36dp circle inside a 48dp touch target. */
@Composable
private fun MoveButton(icon: Painter, label: String, filled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    IconButton(onClick) {
        Surface(
            shape = CircleShape,
            color = if (filled) colors.primaryContainer else colors.surfaceContainerLowest,
            contentColor = if (filled) colors.onPrimaryContainer else colors.onSurface,
            modifier = Modifier.size(36.dp).then(if (filled) Modifier else Modifier.border(1.5.dp, colors.outline, CircleShape)),
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(20.dp)) }
        }
    }
}

@Composable
private fun HabitStatus.monthText(current: YearMonth): String = when (this) {
    is HabitStatus.Tracking -> stringResource(R.string.status_tracking, done, days)
    is HabitStatus.OffKept -> pluralStringResource(R.plurals.status_kept, checkmarks, checkmarks)
    is HabitStatus.LastTracked -> lastTrackedText(month, current)
    HabitStatus.NeverTracked -> stringResource(R.string.status_never)
}
