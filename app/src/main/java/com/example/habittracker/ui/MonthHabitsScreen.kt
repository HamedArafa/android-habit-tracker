package com.example.habittracker.ui

import android.os.SystemClock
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import kotlinx.coroutines.launch
import java.time.YearMonth

/** A second tap this soon could hit a habit that just moved under the finger (003 R8). */
private const val MoveGuardMillis = 350L

@Composable
fun MonthHabitsScreen(viewModel: MonthHabitsViewModel, onBack: () -> Unit, onOpenHabits: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MonthHabitsScreenContent(
        state = state,
        onBack = onBack,
        onOpenHabits = onOpenHabits,
        onLink = { viewModel.link(it) },
        onUnlink = viewModel::unlink,
        onUndoUnlink = { viewModel.undoUnlink(it) },
        onRetry = viewModel::retryLoad,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthHabitsScreenContent(
    state: MonthHabitsUiState,
    onBack: () -> Unit,
    onOpenHabits: () -> Unit,
    onLink: (String) -> Unit,
    onUnlink: (String) -> Unlinked?,
    onUndoUnlink: (Unlinked) -> Unit,
    onRetry: () -> Unit,
) {
    val ready = state as? MonthHabitsUiState.Ready
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalContext.current.resources

    // Undo is for the month it happened in, so its snackbar goes when the month does.
    LaunchedEffect(ready?.month) { snackbar.currentSnackbarData?.dismiss() }

    // Undo is only for the last change, so adding a habit ends it. Otherwise it could still say that a
    // habit is out of the month after that habit was added back (003 R9).
    fun link(id: String) {
        onLink(id)
        snackbar.currentSnackbarData?.dismiss()
    }

    fun unlink(id: String) {
        val unlinked = onUnlink(id) ?: return
        val monthName = monthLabel(unlinked.month, ready?.currentMonth ?: unlinked.month)
        val message = if (unlinked.checkmarksKept > 0) {
            resources.getQuantityString(R.plurals.removed_kept, unlinked.checkmarksKept, unlinked.name, monthName, unlinked.checkmarksKept)
        } else {
            resources.getString(R.string.removed, unlinked.name, monthName)
        }
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(message, actionLabel = resources.getString(R.string.undo), duration = SnackbarDuration.Long)
            if (result == SnackbarResult.ActionPerformed) onUndoUnlink(unlinked)
        }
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
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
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
                is MonthHabitsUiState.Ready -> Sections(state, ::link, ::unlink, onOpenHabits)
            }
        }
    }
}

@Composable
private fun Sections(
    state: MonthHabitsUiState.Ready,
    onLink: (String) -> Unit,
    onUnlink: (String) -> Unit,
    onOpenHabits: () -> Unit,
) {
    val monthName = monthLabel(state.month, state.currentMonth)
    val listState = rememberLazyListState()

    // Adding removes a row from Library and adds one above it. By default the list follows the first
    // visible row's key, which would shift the rows below the tapped one when the first section is
    // scrolled away. Keeping the scroll position instead leaves them where they are (003 R8).
    val order = state.linked.map { it.habit.id } to state.library.map { it.habit.id }
    val shown = remember { arrayOf(order) }
    if (shown[0] != order) {
        shown[0] = order
        Snapshot.withoutReadObservation {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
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
            // Room under the last row so the Undo snackbar never covers it.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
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
                item(key = "month empty") { EmptySection(stringResource(R.string.section_month_empty)) }
            }
            itemsIndexed(state.linked, key = { _, row -> row.habit.id }) { index, row ->
                CardItem(index, state.linked.size, Modifier.animateItem()) {
                    HabitRowLayout(row.habit.name, row.status.monthText(state.currentMonth)) {
                        MoveButton(
                            painterResource(R.drawable.ic_remove),
                            stringResource(R.string.stop_tracking_habit_in, row.habit.name, monthName),
                            filled = false,
                            enabled = row.status !is HabitStatus.Ticked, // its subtitle says why (004 R12)
                        ) { guarded { onUnlink(row.habit.id) } }
                    }
                }
            }
            item(key = "library") { SectionTitle(stringResource(R.string.section_not_tracked)) }
            if (state.library.isEmpty()) {
                item(key = "library empty") {
                    EmptySection(
                        if (state.linked.isEmpty()) stringResource(R.string.section_no_habits)
                        else stringResource(R.string.section_all_tracked, monthName),
                    )
                }
            }
            itemsIndexed(state.library, key = { _, row -> row.habit.id }) { index, row ->
                CardItem(index, state.library.size, Modifier.animateItem()) {
                    HabitRowLayout(row.habit.name, row.status.monthText(state.currentMonth)) {
                        MoveButton(
                            rememberVectorPainter(Icons.Default.Add),
                            stringResource(R.string.track_habit_in, row.habit.name, monthName),
                            filled = true,
                        ) { guarded { onLink(row.habit.id) } }
                    }
                }
            }
            item(key = "create") {
                TextButton(onOpenHabits, Modifier.fillMaxWidth().padding(top = 12.dp).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.create_in_habits), fontWeight = FontWeight.SemiBold)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, Modifier.size(20.dp))
                }
            }
        }
    }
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

/** "+" or "−": a 36dp circle inside a 48dp touch target. */
@Composable
private fun MoveButton(icon: Painter, label: String, filled: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    IconButton(onClick, enabled = enabled) {
        Surface(
            shape = CircleShape,
            color = if (filled) colors.primaryContainer else colors.surfaceContainerLowest,
            contentColor = when {
                !enabled -> colors.outline.copy(alpha = 0.6f)
                filled -> colors.onPrimaryContainer
                else -> colors.onSurface
            },
            modifier = Modifier.size(36.dp).then(if (filled) Modifier else Modifier.border(1.5.dp, if (enabled) colors.outline else colors.outlineVariant, CircleShape)),
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, label, Modifier.size(20.dp)) }
        }
    }
}

@Composable
private fun HabitStatus.monthText(current: YearMonth): String = when (this) {
    is HabitStatus.Tracking -> stringResource(R.string.status_tracking, done, daysSoFar)
    is HabitStatus.OffKept -> pluralStringResource(R.plurals.status_kept, checkmarks, checkmarks)
    is HabitStatus.Ticked -> pluralStringResource(R.plurals.status_ticked, checkmarks, checkmarks)
    is HabitStatus.LastTracked -> lastTrackedText(month, current)
    HabitStatus.NeverTracked -> stringResource(R.string.status_never)
}
