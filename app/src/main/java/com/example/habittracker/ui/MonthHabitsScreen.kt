package com.example.habittracker.ui

import android.os.SystemClock
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.composed
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.zIndex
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import com.example.habittracker.domain.DeletedHabit
import com.example.habittracker.domain.GoalChoice
import com.example.habittracker.domain.GoalTarget
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.Merged
import com.example.habittracker.domain.RemovedGoal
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
fun MonthHabitsScreen(
    viewModel: MonthHabitsViewModel,
    focus: String?,
    onFocusShown: () -> Unit,
    onBack: () -> Unit,
    onOpenMerge: (incomingId: String, keptId: String?) -> Unit = { _, _ -> },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val notice by viewModel.mergeNotice.collectAsStateWithLifecycle()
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
        onMove = viewModel::moveHabit,
        onRetry = viewModel::retryLoad,
        goals = GoalActions(
            onCreate = viewModel::createHabit,
            onSet = viewModel::setGoal,
            onSetNew = viewModel::setNewGoal,
            onEdit = viewModel::editGoal,
            onRemove = viewModel::removeGoal,
            onUndoRemove = { viewModel.undoRemoveGoal(it) },
            onOpenMerge = onOpenMerge,
            notice = notice,
            onNoticeShown = viewModel::noticeShown,
            onUndoMerge = { viewModel.undoMerge(it) },
        ),
    )
}

/** What <Month> habits does with goals and joins (012). */
class GoalActions(
    val onCreate: (name: String, goal: GoalTarget?) -> CreateResult = { _, _ -> CreateResult.Rejected(HabitError.NotReady) },
    val onSet: (id: String, GoalChoice) -> HabitError? = { _, _ -> null },
    val onSetNew: (id: String, GoalTarget) -> HabitError? = { _, _ -> null },
    val onEdit: (id: String, goalId: String, GoalTarget) -> HabitError? = { _, _, _ -> null },
    val onRemove: (id: String, goalId: String) -> RemovedGoal? = { _, _ -> null },
    val onUndoRemove: (RemovedGoal) -> Unit = {},
    val onOpenMerge: (incomingId: String, keptId: String?) -> Unit = { _, _ -> },
    val notice: MergeNotice? = null,
    val onNoticeShown: () -> Unit = {},
    val onUndoMerge: (Merged) -> Unit = {},
)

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
    onMove: (id: String, to: Int) -> HabitError? = { _, _ -> null },
    onRetry: () -> Unit,
    goals: GoalActions = GoalActions(),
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
    var goalSheetId by rememberSaveable { mutableStateOf<String?>(null) }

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

    fun locked() {
        val month = ready?.month ?: return
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(resources.getString(R.string.month_locked, month.format(monthNameFormat)))
        }
    }

    // After a join, back from its page: "Project 1 hour is now Project, 1 h. All 70 checkmarks are kept." (R37)
    LaunchedEffect(goals.notice) {
        val notice = goals.notice ?: return@LaunchedEffect
        goals.onNoticeShown()
        val incoming = notice.merged.incoming.name
        val kept = notice.merged.kept.name
        val message = if (notice.goal != null) {
            resources.getQuantityString(R.plurals.merged_message, notice.checkmarks, incoming, kept, notice.goal, notice.checkmarks)
        } else {
            resources.getQuantityString(R.plurals.merged_message_no_goal, notice.checkmarks, incoming, kept, notice.checkmarks)
        }
        showWithUndo(message) { goals.onUndoMerge(notice.merged) }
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
                    onGoal = { habit -> if (state.canChangeGoals) { endUndo(); goalSheetId = habit.id } else locked() },
                    onMerge = { habit -> if (state.canChangeGoals) { endUndo(); goals.onOpenMerge(habit.id, null) } else locked() },
                    // Moving loses nothing, so there is no Undo and no snackbar (009 R25); a snackbar that shows stays.
                    onMove = { id, to -> onMove(id, to) },
                    onLocked = {
                        // Not reached from Month, which opens a locked past month's habits for no one (008 R20).
                        scope.launch {
                            snackbar.currentSnackbarData?.dismiss()
                            snackbar.showSnackbar(resources.getString(R.string.month_locked, state.month.format(monthNameFormat)))
                        }
                    },
                )
            }
        }
    }

    if (ready == null) return
    if (showCreate) CreateHabitSheet(ready, goals.onCreate, onTrackFromSheet, onDismiss = { showCreate = false })
    ready.names.firstOrNull { it.id == renamingId }?.let { habit ->
        RenameHabitSheet(
            habit, ready.names, onRename = { onRename(habit.id, it) }, onDismiss = { renamingId = null },
            // Renaming to another habit's name offers to join them (R46); the page does it.
            onJoin = { other ->
                renamingId = null
                goals.onOpenMerge(habit.id, other.id)
            },
        )
    }
    ready.linked.firstOrNull { it.habit.id == goalSheetId }?.let { row ->
        val id = row.habit.id
        GoalSheet(
            habit = row.habit,
            month = ready.month,
            current = ready.currentMonth,
            today = ready.today,
            monthGoal = ready.goals[id],
            options = ready.goalOptions[id].orEmpty(),
            ticks = ready.ticks(id),
            onSet = { goals.onSet(id, it) },
            onSetNew = { goals.onSetNew(id, it) },
            onEdit = { goalId, target -> goals.onEdit(id, goalId, target) },
            onRemove = { goalId ->
                goals.onRemove(id, goalId)?.also { removed ->
                    showWithUndo(resources.getString(R.string.goal_removed, removed.goal.written)) { goals.onUndoRemove(removed) }
                }
            },
            onDismiss = { goalSheetId = null },
        )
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
    onMove: (id: String, to: Int) -> HabitError?,
    onLocked: () -> Unit,
    onGoal: (Habit) -> Unit = {},
    onMerge: (Habit) -> Unit = {},
) {
    val monthName = monthLabel(state.month, state.currentMonth)
    val listState = rememberLazyListState()

    // Adding removes a row from Not tracked and adds one above it. By default the list follows the first
    // visible row's key, which would shift the rows below the tapped one when the first section is
    // scrolled away. Keeping the scroll position instead leaves them where they are (003 R8).
    val ids = state.linked.map { it.habit.id } to state.notTracked.map { it.habit.id }
    val shown = remember { arrayOf(ids) }
    if (shown[0] != ids) {
        shown[0] = ids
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

    // The order on screen: the month's, or while a row is moved, where it would land (009 R22).
    var order by remember(state.linked) { mutableStateOf(state.linked) }
    var drag by remember(state.linked) { mutableStateOf<RowDrag?>(null) }
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val resources = LocalContext.current.resources
    val density = LocalDensity.current

    /** Move up and Move down, from the menu or TalkBack (009 R23): moves at once, and says where it is now. */
    fun step(row: HabitRow, by: Int) {
        if (!state.canReorder) return onLocked()
        val to = (order.indexOf(row) + by).coerceIn(0, order.lastIndex)
        if (to == order.indexOf(row)) return
        order = (order - row).toMutableList().apply { add(to, row) }
        // If the rules refuse it, the month's order comes back (review E7).
        if (onMove(row.habit.id, to) != null) {
            order = state.linked
            return
        }
        @Suppress("DEPRECATION")
        view.announceForAccessibility(resources.getString(R.string.moved_to, row.habit.name, to + 1, order.size))
    }

    /** The rows around the moved one slide aside as soon as it is half way over one. */
    fun settle(current: RowDrag) {
        val sizes = listState.layoutInfo.visibleItemsInfo.associate { it.key to it.size }
        var at = order.indexOfFirst { it.habit.id == current.id }
        while (at < order.lastIndex) {
            val next = sizes[order[at + 1].habit.id] ?: break
            if (current.offset <= next / 2f) break
            order = order.toMutableList().apply { add(at + 1, removeAt(at)) }
            current.offset -= next
            at++
        }
        while (at > 0) {
            val previous = sizes[order[at - 1].habit.id] ?: break
            if (current.offset >= -previous / 2f) break
            order = order.toMutableList().apply { add(at - 1, removeAt(at)) }
            current.offset += previous
            at--
        }
    }

    // Near the top or the bottom the list scrolls, on every frame while the row is held there, and the row stays
    // under the finger, so a habit can go anywhere in a long list (review E1).
    LaunchedEffect(drag) {
        val current = drag ?: return@LaunchedEffect
        val edge = with(density) { 56.dp.toPx() }
        val speed = with(density) { 6.dp.toPx() }
        while (true) {
            withFrameNanos { }
            val layout = listState.layoutInfo
            val item = layout.visibleItemsInfo.firstOrNull { it.key == current.id } ?: continue
            val top = item.offset + current.offset
            val bottom = top + item.size
            val wanted = when {
                top < layout.viewportStartOffset + edge -> -speed
                bottom > layout.viewportEndOffset - edge -> speed
                else -> 0f
            }
            if (wanted != 0f) {
                current.offset += listState.dispatchRawDelta(wanted)
                settle(current)
            }
        }
    }

    val reorder = RowReorder(
        enabled = state.canReorder,
        onLocked = onLocked,
        busy = { drag != null },
        onStart = { habit ->
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            drag = RowDrag(habit.id)
        },
        onDrag = { delta ->
            val current = drag ?: return@RowReorder
            current.offset += delta
            settle(current)
        },
        onEnd = {
            val current = drag
            drag = null
            if (current != null) {
                val to = order.indexOfFirst { it.habit.id == current.id }
                if (to >= 0 && to != state.linked.indexOfFirst { it.habit.id == current.id }) {
                    // If the rules refuse it, the month's order comes back (review E7).
                    if (onMove(current.id, to) != null) order = state.linked
                }
            }
        },
        onCancel = {
            drag = null
            order = state.linked
        },
    )

    Column(Modifier.fillMaxSize()) {
        if (state.saveFailed) SaveFailedBanner()
        LazyColumn(
            Modifier.fillMaxSize(),
            state = listState,
            // Room under the last row so the Create habit button never covers it.
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 104.dp),
        ) {
            item(key = "hint") {
                Column(Modifier.padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (state.canReorder) {
                        Text(
                            stringResource(R.string.month_habits_order, state.month.format(monthNameFormat)),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        if (state.isPast) stringResource(R.string.past_month_habits_hint, monthName)
                        else stringResource(R.string.month_habits_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "in month") { SectionTitle(stringResource(R.string.section_tracked, monthName)) }
            if (state.linked.isEmpty()) {
                item(key = "month empty") { EmptySection(stringResource(if (state.notTracked.isEmpty()) R.string.section_create_first else R.string.section_month_empty)) }
            }
            itemsIndexed(order, key = { _, row -> row.habit.id }) { index, row ->
                val lifted = drag?.id == row.habit.id
                val handles = order.size >= 2 // nothing to order with one (009 R22)
                val moves = if (!handles) emptyList() else listOf(
                    Move(R.string.move_up, enabled = index > 0) { step(row, -1) },
                    Move(R.string.move_down, enabled = index < order.lastIndex) { step(row, 1) },
                )
                Box(
                    if (lifted) {
                        Modifier.zIndex(1f).graphicsLayer {
                            translationY = drag?.offset ?: 0f
                            scaleX = 1.03f
                            scaleY = 1.03f
                        }
                    } else {
                        Modifier.animateItem()
                    },
                ) {
                    LiftedCard(lifted, index, order.size) {
                        Highlight(row.habit.id == highlighted) {
                            TrackedRowLayout(
                                name = row.habit.name,
                                subtitle = row.status.monthText(state.currentMonth),
                                goal = state.goals[row.habit.id]?.written,
                                handle = if (!handles) null else {
                                    { Handle(row.habit, lifted, moves, reorder) }
                                },
                                // A long press anywhere on the row lifts it too (009 R22).
                                modifier = if (handles) Modifier.liftAndDrag(row.habit.id, reorder.asLongPress(row.habit)) else Modifier,
                            ) {
                                RowMenu(
                                    row.habit,
                                    canDelete = row.habit.id !in state.usedIds,
                                    onRename = { onRename(row.habit) },
                                    onDelete = { onDelete(row.habit) },
                                    moves = moves,
                                    goal = GoalItem(state.goals[row.habit.id]?.written, monthName) { onGoal(row.habit) },
                                    onMerge = if (state.canMerge) ({ onMerge(row.habit) }) else null,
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
                            onMerge = if (state.canMerge) ({ onMerge(row.habit) }) else null,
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

/** A row being moved: which habit, and how far it has been dragged from its place, in pixels down. */
private class RowDrag(val id: String) {
    var offset by mutableFloatStateOf(0f)
}

/** Move up or Move down (009 R23). */
private class Move(val label: Int, val enabled: Boolean, val action: () -> Unit)

/** How the handle, or a long press on a row, lifts a tracked habit and moves it (009 R22, R24). */
private class RowReorder(
    val enabled: Boolean,
    val onLocked: () -> Unit,
    /** True while a row is already lifted, by its handle or a long press. */
    val busy: () -> Boolean,
    val onStart: (Habit) -> Unit,
    val onDrag: (Float) -> Unit,
    val onEnd: () -> Unit,
    val onCancel: () -> Unit,
)

/** A long press anywhere on the row lifts it, as the handle does at once (009 R22). */
private fun RowReorder.asLongPress(habit: Habit) =
    LiftAndDrag(
        enabled, onLocked, onStart = { onStart(habit) }, onDrag = { onDrag(it.y) }, onEnd = onEnd, onCancel = onCancel,
        // A finger held still on the handle is already moving the row: the row's long press leaves it alone (fix of
        // drag and drop: before, it lifted the row a second time and the handle's drag was cancelled).
        busy = busy,
    )

/**
 * Lifts [habit] as soon as its handle is touched, without a long press or waiting for the finger to move, and moves
 * it with the finger until it is let go (009 R22). The handle takes every event, so the list doesn't scroll and the
 * row isn't tapped.
 */
private fun Modifier.handleGesture(habit: Habit, reorder: RowReorder): Modifier = composed {
    // The gesture outlives recompositions, so it calls the latest callbacks: the order changes while it lasts.
    val latest by rememberUpdatedState(reorder)
    pointerInput(habit.id, reorder.enabled) {
        if (!reorder.enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            down.consume()
            latest.onStart(habit)
            var lifted = true
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val moved = change.position.y - change.previousPosition.y
                    event.changes.forEach { it.consume() }
                    if (change.changedToUpIgnoreConsumed()) {
                        lifted = false
                        latest.onEnd()
                        return@awaitEachGesture
                    }
                    if (moved != 0f) latest.onDrag(moved)
                }
            } finally {
                if (lifted) latest.onCancel()
            }
        }
    }
}

/** Six dots at the start of a tracked habit's row, in a 48 dp tap area (009 R22). TalkBack offers [moves]. */
@Composable
private fun Handle(habit: Habit, lifted: Boolean, moves: List<Move>, reorder: RowReorder) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.reorder_handle, habit.name)
    val actions = moves.filter { it.enabled }.map { move -> CustomAccessibilityAction(stringResource(move.label)) { move.action(); true } }
    Box(
        Modifier
            .size(48.dp)
            .handleGesture(habit, reorder)
            .then(if (reorder.enabled) Modifier else Modifier.clickable(onClick = reorder.onLocked))
            .clearAndSetSemantics {
                contentDescription = label
                customActions = actions
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(R.drawable.ic_drag_handle),
            contentDescription = null,
            Modifier.size(20.dp),
            tint = if (lifted) colors.primary else colors.onSurfaceVariant,
        )
    }
}

/** A row of the card, or while it is moved, a paper card of its own that rises with a soft shadow (009 R22). */
@Composable
private fun LiftedCard(lifted: Boolean, index: Int, count: Int, content: @Composable () -> Unit) {
    if (!lifted) return CardItem(index, count) { content() }
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier
            .shadow(10.dp, shape)
            .border(1.dp, MaterialTheme.colorScheme.primaryContainer, shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest, shape),
    ) { content() }
}

/** A tracked habit's row: the handle, its name and subtitle, and its actions at the end. */
@Composable
private fun TrackedRowLayout(
    name: String,
    subtitle: String,
    handle: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    /** The month's goal, before the subtitle: "2 rubʿ · 12 of 14 days" (012 R26). */
    goal: String? = null,
    trailing: @Composable RowScope.() -> Unit,
) {
    if (handle == null) {
        return Row(
            modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                GoalSubtitle(goal, subtitle)
            }
            trailing()
        }
    }
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        handle()
        Column(Modifier.weight(1f).padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            GoalSubtitle(goal, subtitle)
        }
        trailing()
    }
}

/** The goal in 13 sp semibold emerald, " · ", then the rest in moss (012 R26). Without a goal, the rest alone. */
@Composable
private fun GoalSubtitle(goal: String?, subtitle: String) {
    val colors = MaterialTheme.colorScheme
    val text = buildAnnotatedString {
        if (goal != null) {
            withStyle(SpanStyle(color = colors.primary, fontWeight = FontWeight.SemiBold)) {
                // Isolated, so an Arabic goal and an English line keep their own directions (R21).
                append(android.text.BidiFormatter.getInstance().unicodeWrap(goal))
            }
            append(" · ")
        }
        append(subtitle)
    }
    Text(text, fontSize = 13.sp, color = colors.onSurfaceVariant)
}

/** "Set goal", or "Change goal" with "2 rubʿ in December" under it (012 R27). */
private class GoalItem(val goal: String?, val monthName: String, val onClick: () -> Unit)

/** Rename, Delete for a habit that was never ticked (006 R2, R11), and Move up and Move down (009 R23). */
@Composable
private fun RowMenu(
    habit: Habit,
    canDelete: Boolean,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    moves: List<Move> = emptyList(),
    goal: GoalItem? = null,
    onMerge: (() -> Unit)? = null,
) {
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
            // Set goal, Rename, Make it a goal of…, then the moves and Delete (012 R27).
            goal?.let { item ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(stringResource(if (item.goal == null) R.string.set_goal else R.string.change_goal), fontSize = 15.sp)
                            item.goal?.let {
                                Text(
                                    stringResource(R.string.goal_in_month, it, item.monthName),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_target), contentDescription = null, Modifier.size(20.dp)) },
                    onClick = { open = false; item.onClick() },
                )
            }
            DropdownMenuItem(text = { Text(stringResource(R.string.rename)) }, onClick = { open = false; onRename() })
            onMerge?.let { merge ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.make_it_goal_of), fontSize = 15.sp) },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_merge), contentDescription = null, Modifier.size(20.dp)) },
                    onClick = { open = false; merge() },
                )
            }
            moves.forEach { move ->
                DropdownMenuItem(
                    text = { Text(stringResource(move.label)) },
                    onClick = { open = false; move.action() },
                    enabled = move.enabled,
                )
            }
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
