package com.example.habittracker.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import com.example.habittracker.ui.theme.logoDrawable
import com.example.habittracker.domain.Habit
import com.example.habittracker.ui.theme.LocalGridColors
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/** From the screen's edge to today's band (009 R10). */
private val GridEdge = 4.dp
/** From today's band to the dates and the boxes. */
private val RowPadding = 8.dp
private val MinDateColumnWidth = 44.dp
/** A column never gets narrower than this, so five fit on a 360 dp phone; more scroll sideways (009 R5). */
internal val MinHabitColumnWidth = 58.dp
/** With fewer habits, the columns share the width up to this (009 R5). */
internal val MaxHabitColumnWidth = 96.dp
private val HeaderHeight = 60.dp
/** In a month where at least one goal shows on its header (012 R25). */
private val GoalHeaderHeight = 68.dp
/** A goal shows on its column only if it fits whole in the column less this (012 R24). */
private val GoalMargin = 4.dp
private val GoalSize = 11.sp

/** Whether a goal [goalWidth] wide shows whole on a column [columnWidth] wide; else it isn't shown (012 R24). */
internal fun goalFits(goalWidth: Float, columnWidth: Float, margin: Float): Boolean = goalWidth <= columnWidth - margin
private val DayHeight = 48.dp
private val FutureDayHeight = 44.dp
private val BoxSize = 22.dp
private val WeekdaySize = 11.sp
private val DayNumberSize = 16.sp
private val LogoWidth = 200.dp
private const val LogoRatio = 1120f / 1180f
private val monthTitleFormat = DateTimeFormatter.ofPattern("MMMM yyyy")
private val shortTitleFormat = DateTimeFormatter.ofPattern("MMM yyyy")
private val weekdayFormat = DateTimeFormatter.ofPattern("EEE")
private val dayNumberFormat = DateTimeFormatter.ofPattern("d")
private val dayFormat = DateTimeFormatter.ofPattern("EEE d")

/**
 * The width of each habit's column, given the width left for them (009 R5): an equal share, at least
 * [MinHabitColumnWidth] and at most [MaxHabitColumnWidth]. Narrower than the minimum, the columns scroll sideways.
 */
internal fun habitColumnWidth(available: Dp, habits: Int): Dp =
    if (habits <= 0) MaxHabitColumnWidth else (available / habits).coerceIn(MinHabitColumnWidth, MaxHabitColumnWidth)

/** The width left for the habits on a screen [screenWidth] wide, next to a date column [dateColumn] wide. */
internal fun widthForHabits(screenWidth: Dp, dateColumn: Dp = MinDateColumnWidth): Dp =
    screenWidth - (GridEdge + RowPadding) * 2 - dateColumn

@Composable
fun MonthScreen(viewModel: MonthViewModel, monthHabits: MonthHabitsViewModel, onOpenHabits: (focus: String?) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val monthHabitsState by monthHabits.uiState.collectAsStateWithLifecycle()
    // Kept here and not with its button, which goes as soon as the first habit is created (006 R10).
    var showCreate by rememberSaveable { mutableStateOf(false) }
    MonthScreenContent(
        state = state,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onOpenHabits = onOpenHabits,
        onCreateFirst = { showCreate = true },
        onToggle = viewModel::setCompleted,
        onUnlock = viewModel::unlock,
        onLock = viewModel::lock,
        onMove = { id, to -> viewModel.moveHabit(id, to) },
        onRetry = viewModel::retryLoad,
    )
    (monthHabitsState as? MonthHabitsUiState.Ready)?.takeIf { showCreate }?.let { ready ->
        CreateHabitSheet(ready, monthHabits::createHabit, monthHabits::trackFromSheet, onDismiss = { showCreate = false })
    }
}

@Composable
fun MonthScreenContent(
    state: MonthUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenHabits: (focus: String?) -> Unit,
    onCreateFirst: () -> Unit,
    onToggle: (LocalDate, String, Boolean) -> Unit,
    onUnlock: () -> Unit,
    onLock: () -> Unit,
    onMove: (id: String, to: Int) -> Unit,
    onRetry: () -> Unit,
) {
    val ready = state as? MonthUiState.Ready
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalContext.current.resources

    // Once unlocked, "locked" is no longer true.
    LaunchedEffect(ready?.isUnlocked) { if (ready?.isUnlocked == true) snackbar.currentSnackbarData?.dismiss() }

    /**
     * A locked box, or the +, a name or a long press on it in a locked past month: says why nothing happened, and
     * how. A past month names itself; in the current month only older days are locked (008 R18, 009 R18).
     */
    fun explainLock() {
        val month = ready ?: return
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val message = if (month.isCurrentMonth) resources.getString(R.string.older_days_locked)
            else resources.getString(R.string.month_locked, month.month.format(monthNameFormat))
            val result = snackbar.showSnackbar(message, actionLabel = resources.getString(R.string.unlock), duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) onUnlock()
        }
    }

    val actions = GridActions(
        onToggle = onToggle,
        onLocked = ::explainLock,
        onToggleLock = { if (ready?.isUnlocked == true) onLock() else onUnlock() },
        onOpenHabits = { focus -> if (ready?.canManageHabits == true) onOpenHabits(focus) else explainLock() },
        onMove = onMove,
    )

    Scaffold(
        topBar = {
            MonthHeader(
                month = ready?.month,
                canGoForward = ready?.canGoToNextMonth == true,
                showPlus = ready?.showsPlus == true,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onPlus = { actions.onOpenHabits(null) },
            )
        },
        bottomBar = { if (ready?.isUnlocked == true) UnlockedBar(onLock) },
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                ActionSnackbar(data.visuals.message, data.visuals.actionLabel, onAction = data::performAction)
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                MonthUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                MonthUiState.LoadFailed -> LoadFailedMessage(onRetry)
                is MonthUiState.Ready -> Column(Modifier.fillMaxSize()) {
                    if (state.saveFailed) SaveFailedBanner()
                    when {
                        state.habits.isNotEmpty() -> HabitGrid(state, actions)
                        !state.isCurrentMonth -> EmptyPastMonth(state, actions)
                        state.hasNoHabits -> FirstHabit(onCreateFirst)
                        else -> EmptyMonth(state) { onOpenHabits(null) }
                    }
                }
            }
        }
    }
}

/** What the grid's controls do. */
private class GridActions(
    val onToggle: (LocalDate, String, Boolean) -> Unit,
    val onLocked: () -> Unit,
    val onToggleLock: () -> Unit,
    /** The + (null) or a habit's name (its id), in a month whose habits may be changed or not. */
    val onOpenHabits: (String?) -> Unit,
    val onMove: (id: String, to: Int) -> Unit,
)

/** There are habits, but the current month tracks none: one button to choose them (003 R13). */
@Composable
private fun EmptyMonth(state: MonthUiState.Ready, onChooseHabits: () -> Unit) {
    val monthName = state.month.format(monthNameFormat)
    CenteredMessage(stringResource(R.string.month_empty, monthName)) {
        Button(onChooseHabits, Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.track_habits_for, monthName), fontWeight = FontWeight.SemiBold)
        }
    }
}

/** A past month that tracked nothing: the lock, and what to do (008 R18, 009 R7, R8). */
@Composable
private fun EmptyPastMonth(state: MonthUiState.Ready, actions: GridActions) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = GridEdge)) {
        Row(Modifier.fillMaxWidth().height(HeaderHeight).padding(horizontal = RowPadding), verticalAlignment = Alignment.CenterVertically) {
            LockButton(state.isUnlocked, actions.onToggleLock)
        }
        HorizontalDivider(color = colors.outlineVariant)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 36.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(56.dp).background(colors.surfaceContainerHigh, CircleShape), contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_lock), contentDescription = null, Modifier.size(26.dp), tint = colors.onSurfaceVariant)
            }
            Text(
                stringResource(R.string.past_month_no_habits, state.month.format(monthNameFormat)),
                Modifier.padding(top = 16.dp),
                fontSize = 17.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(if (state.isUnlocked) R.string.past_month_no_habits_unlocked else R.string.past_month_no_habits_locked),
                Modifier.padding(top = 8.dp),
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Before the first habit: the whole logo, and the first step (006 R10, 009 R14). */
@Composable
private fun FirstHabit(onCreate: () -> Unit) {
    Column(
        // Fills the screen and centres, or scrolls if a large font doesn't fit.
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(logoDrawable),
            contentDescription = stringResource(R.string.app_name), // what its lettering says
            Modifier.width(LogoWidth).aspectRatio(LogoRatio),
        )
        Text(
            stringResource(R.string.first_habit_title),
            Modifier.padding(top = 32.dp).semantics { heading() },
            fontSize = 22.sp,
            lineHeight = 29.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.first_habit_body),
            Modifier.padding(top = 10.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onCreate, Modifier.padding(top = 28.dp).fillMaxWidth().heightIn(min = 52.dp)) {
            Icon(Icons.Default.Add, contentDescription = null, Modifier.size(22.dp))
            Text(stringResource(R.string.create_first_habit), Modifier.padding(start = 8.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/**
 * The month and its arrows, and the + at the end (009 R7), where 008 had the mark (009 R15). When the month's
 * name doesn't fit beside them, it shortens to "Dec 2026".
 */
@Composable
private fun MonthHeader(
    month: YearMonth?,
    canGoForward: Boolean,
    showPlus: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onPlus: () -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding() // edge-to-edge: keep the header out from under the status bar
                .padding(horizontal = 4.dp)
                .heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPreviousMonth, enabled = month != null) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month))
            }
            BoxWithConstraints(Modifier.weight(1f)) {
                val roomForTitle = maxWidth - 48.dp // the next month's arrow
                val full = month?.format(monthTitleFormat).orEmpty()
                val fits = with(LocalDensity.current) { measurer.measure(full, style, maxLines = 1).size.width.toDp() } <= roomForTitle
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (fits) full else month?.format(shortTitleFormat).orEmpty(),
                        Modifier.weight(1f, fill = false),
                        style = style,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    IconButton(onClick = onNextMonth, enabled = canGoForward) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month))
                    }
                }
            }
            if (showPlus && month != null) PlusButton(month, onPlus)
        }
    }
}

/** A 40 dp round sage + in a 48 dp tap area: opens the month's habits (009 R7). */
@Composable
private fun PlusButton(month: YearMonth, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.add_or_remove_habits, month.format(monthNameFormat))
    Box(
        Modifier
            .padding(end = 4.dp)
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(40.dp).background(colors.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Add, contentDescription = null, Modifier.size(22.dp), tint = colors.primary)
        }
    }
}

/** Right above the tabs while older days are unlocked, in every month (008 R18, R22). */
@Composable
private fun UnlockedBar(onDone: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = stringResource(R.string.editing_older_days)
    val view = LocalView.current
    LaunchedEffect(Unit) {
        @Suppress("DEPRECATION") // still the way to say that something appeared, without moving the focus
        view.announceForAccessibility(text)
    }
    Column {
        HorizontalDivider(color = LocalGridColors.current.barLine)
        Row(
            Modifier.fillMaxWidth().background(colors.primaryContainer).heightIn(min = 56.dp).padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(painterResource(R.drawable.ic_lock_open), contentDescription = null, Modifier.size(20.dp), tint = colors.primary)
            Text(text, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
            TextButton(onDone, Modifier.heightIn(min = 48.dp), colors = ButtonDefaults.textButtonColors(contentColor = colors.primary)) {
                Text(stringResource(R.string.done), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ---- Month grid (001 R10–R15, 005 R6, 008 R18, 009 R5 to R11, R21) -------------------------------------------

/** A column being moved: which habit, and how far it has been dragged from its place, in pixels towards the end. */
private class Drag(val id: String) {
    var offset by mutableFloatStateOf(0f)
}

/**
 * No card and no borders (009 R9): the dates at the start, and habit columns that share one horizontal scroll
 * state, so the header and every row scroll together when there are more habits than fit. A line under the
 * header, one before every Monday, and today as a rounded sage band.
 */
@Composable
private fun HabitGrid(state: MonthUiState.Ready, actions: GridActions) {
    val horizontalScroll = rememberScrollState()
    val listState = rememberLazyListState()
    val todayIndex = state.days.indexOfFirst { it.isToday }

    // Open on today (current month) or the top (past months), with a little context above today. Today is
    // ticked here, so its row is always in view then, also if there is little room (006 R17).
    LaunchedEffect(state.month, state.today) {
        listState.scrollToItem(if (todayIndex >= 0) (todayIndex - 2).coerceAtLeast(0) else 0)
        if (todayIndex >= 0) {
            val layout = listState.layoutInfo
            val row = layout.visibleItemsInfo.firstOrNull { it.index == todayIndex }
            if (row == null || row.offset + row.size > layout.viewportEndOffset) listState.scrollToItem(todayIndex)
        }
    }

    // The order on screen: the month's, or while a column is moved, where it would land (009 R21).
    var order by remember(state.habits) { mutableStateOf(state.habits) }
    var drag by remember(state.habits) { mutableStateOf<Drag?>(null) }
    val dateColumnWidth = dateColumnWidth(state.days)
    val monthName = state.month.format(monthNameFormat)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val view = LocalView.current
    val haptics = LocalHapticFeedback.current
    val resources = LocalContext.current.resources

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = GridEdge)) {
        val columnWidth = habitColumnWidth(maxWidth - RowPadding * 2 - dateColumnWidth, order.size)
        val columnPx = with(density) { columnWidth.toPx() }
        // The goals that fit their column whole at this font size; the others aren't shown on Month (012 R23, R24).
        val goalStyle = LocalTextStyle.current.copy(fontSize = GoalSize, fontWeight = FontWeight.SemiBold)
        val goalMeasurer = rememberTextMeasurer()
        val shownGoals = remember(state.goals, columnPx, goalStyle, density) {
            val margin = with(density) { GoalMargin.toPx() }
            state.goals.filterValues { goal ->
                goalFits(goalMeasurer.measure(goal, goalStyle, maxLines = 1, softWrap = false).size.width.toFloat(), columnPx, margin)
            }
        }
        val headerHeight = if (shownGoals.isEmpty()) HeaderHeight else GoalHeaderHeight

        /** Moves [habit] by [by] places now, for TalkBack's actions (009 R23), and says where it is. */
        fun step(habit: Habit, by: Int) {
            val to = (order.indexOf(habit) + by).coerceIn(0, order.lastIndex)
            if (to == order.indexOf(habit)) return
            order = (order - habit).toMutableList().apply { add(to, habit) }
            actions.onMove(habit.id, to)
            @Suppress("DEPRECATION")
            view.announceForAccessibility(resources.getString(R.string.moved_to, habit.name, to + 1, order.size))
        }

        /** The others slide aside as soon as the moved column is half way over one. */
        fun settle(current: Drag) {
            var at = order.indexOfFirst { it.id == current.id }
            while (current.offset > columnPx / 2 && at < order.lastIndex) {
                order = order.toMutableList().apply { add(at + 1, removeAt(at)) }
                current.offset -= columnPx
                at++
            }
            while (current.offset < -columnPx / 2 && at > 0) {
                order = order.toMutableList().apply { add(at - 1, removeAt(at)) }
                current.offset += columnPx
                at--
            }
        }

        // Near the edge the columns scroll, on every frame while the finger stays there, and the moved column stays
        // under the finger (009 R21).
        LaunchedEffect(drag) {
            val current = drag ?: return@LaunchedEffect
            while (true) {
                withFrameNanos { }
                val index = order.indexOfFirst { it.id == current.id }
                val start = index * columnPx - horizontalScroll.value + current.offset
                val edge = columnPx / 3
                val speed = columnPx / 12
                val wanted = when {
                    start < edge -> -speed
                    start + columnPx > horizontalScroll.viewportSize - edge -> speed
                    else -> 0f
                }
                if (wanted != 0f) {
                    current.offset += horizontalScroll.dispatchRawDelta(wanted)
                    settle(current)
                }
            }
        }

        val reorder = LiftAndDrag(
            enabled = state.canReorder,
            onDisabledPress = { if (state.habits.size >= 2 && !state.canManageHabits) actions.onLocked() },
            onStart = { },
            onDrag = { moved ->
                val current = drag ?: return@LiftAndDrag
                current.offset += if (rtl) -moved.x else moved.x
                settle(current)
            },
            onEnd = {
                val current = drag
                drag = null
                if (current != null) {
                    val to = order.indexOfFirst { it.id == current.id }
                    if (to >= 0 && to != state.habits.indexOfFirst { it.id == current.id }) actions.onMove(current.id, to)
                }
            },
            onCancel = {
                drag = null
                order = state.habits
            },
        )
        /** Lifting a column: a short vibration, and it is the one that moves (009 R21). */
        fun lift(habit: Habit) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            drag = Drag(habit.id)
        }

        Column {
            GridRow(
                scroll = horizontalScroll,
                dateColumnWidth = dateColumnWidth,
                dateCell = { LockButton(state.isUnlocked, actions.onToggleLock) },
                habits = order,
                columnWidth = columnWidth,
                drag = drag,
                rtl = rtl,
                lifted = { Modifier },
                modifier = Modifier.heightIn(min = headerHeight),
            ) { habit ->
                val index = order.indexOf(habit)
                HabitHeader(
                    habit = habit,
                    goal = state.goals[habit.id],
                    showsGoal = habit.id in shownGoals,
                    height = headerHeight - 4.dp,
                    percentage = state.completion?.get(habit.id),
                    percentageFrom = state.percentageFrom,
                    monthName = monthName,
                    isLifted = drag?.id == habit.id,
                    reorder = LiftAndDrag(
                        reorder.enabled, reorder.onDisabledPress,
                        onStart = { lift(habit) },
                        reorder.onDrag, reorder.onEnd, reorder.onCancel,
                    ),
                    moves = if (!state.canReorder) emptyList() else listOfNotNull(
                        (if (rtl) R.string.move_earlier else R.string.move_left).takeIf { index > 0 }?.let { it to { step(habit, -1) } },
                        (if (rtl) R.string.move_later else R.string.move_right).takeIf { index < order.lastIndex }?.let { it to { step(habit, 1) } },
                    ),
                    onClick = { actions.onOpenHabits(habit.id) },
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            val colors = MaterialTheme.colorScheme
            val grid = LocalGridColors.current
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp)) {
                itemsIndexed(state.days, key = { _, day -> day.date.toEpochDay() }) { index, day ->
                    // A line before every Monday, but not above the month's first day (009 R9).
                    val weekLine = index > 0 && day.date.dayOfWeek == DayOfWeek.MONDAY
                    GridRow(
                        scroll = horizontalScroll,
                        dateColumnWidth = dateColumnWidth,
                        dateCell = { DateCell(day) },
                        habits = order,
                        columnWidth = columnWidth,
                        drag = drag,
                        rtl = rtl,
                        lifted = { Modifier.background(grid.lift) },
                        modifier = Modifier
                            .height(if (day.isFuture) FutureDayHeight else DayHeight)
                            .drawBehind {
                                if (weekLine) drawLine(grid.weekLine, Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
                            }
                            // Today: a soft sage band with rounded ends, the one shape on the screen (009 R10).
                            .then(if (day.isToday) Modifier.background(colors.primaryContainer, RoundedCornerShape(12.dp)) else Modifier),
                    ) { habit ->
                        GridCell(day, habit, actions)
                    }
                }
            }
        }
    }
}

/** The weekday over the day's number: the date column needs 44 dp, not 84 (009 R5). */
@Composable
private fun DateCell(day: DayRow) {
    val colors = MaterialTheme.colorScheme
    val grid = LocalGridColors.current
    Column(Modifier.clearAndSetSemantics { contentDescription = day.date.format(dayFormat) }) {
        Text(
            day.date.format(weekdayFormat),
            fontSize = WeekdaySize,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            color = if (day.isFuture) grid.futureText else colors.onSurfaceVariant,
        )
        Text(
            day.date.format(dayNumberFormat),
            fontSize = DayNumberSize,
            lineHeight = 20.sp,
            fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.SemiBold,
            maxLines = 1,
            color = when {
                day.isFuture -> grid.futureText
                day.isLocked -> colors.onSurfaceVariant
                else -> colors.onSurface
            },
        )
    }
}

/** The lock in the header's first cell, without a word: unlocks older days, or locks them again (009 R8). */
@Composable
private fun LockButton(unlocked: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(if (unlocked) R.string.lock_older_days else R.string.unlock_older_days)
    Box(
        Modifier
            .size(width = MinDateColumnWidth, height = 48.dp)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier.size(32.dp).background(if (unlocked) colors.primaryContainer else colors.background, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(if (unlocked) R.drawable.ic_lock_open else R.drawable.ic_lock),
                contentDescription = null,
                Modifier.size(18.dp),
                tint = if (unlocked) colors.primary else colors.onSurfaceVariant,
            )
        }
    }
}

/**
 * A column's habit and its completion: a number that informs, without judging it by colour (005 R9). A tap opens
 * the month's habits at this habit (008 R20); a long press lifts the column to move it (009 R21), and TalkBack
 * offers [moves] instead (009 R23).
 */
@Composable
private fun HabitHeader(
    habit: Habit,
    /** The month's goal, read by TalkBack whether or not it shows (012 R24, R25). */
    goal: String?,
    showsGoal: Boolean,
    height: Dp,
    percentage: Int?,
    percentageFrom: LocalDate,
    monthName: String,
    isLifted: Boolean,
    reorder: LiftAndDrag,
    moves: List<Pair<Int, () -> Unit>>,
    onClick: () -> Unit,
) {
    // Each language writes the percent sign and the digits its own way.
    val text = percentage?.let { NumberFormat.getPercentInstance().format(it / 100.0) }
    val named = goal?.let { stringResource(R.string.name_goal_a11y, habit.name, it) } ?: habit.name
    val description = stringResource(R.string.habit_header_description, named, monthName)
    val completion = if (text != null) stringResource(R.string.completion_description, habit.name, text)
    else stringResource(R.string.completion_from_description, habit.name, percentageFrom.format(fullDayFormat))
    val actions = moves.map { (label, move) -> CustomAccessibilityAction(stringResource(label)) { move(); true } }
    val shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .then(if (isLifted) Modifier.shadow(6.dp, shape).background(MaterialTheme.colorScheme.primaryContainer, shape) else Modifier)
            .clickable(onClick = onClick)
            // A finger held on the name lifts the column, or explains the lock; letting go then opens nothing.
            .liftAndDrag(habit.id, reorder)
            .clearAndSetSemantics {
                contentDescription = description
                stateDescription = completion
                role = Role.Button
                customActions = actions
            }
            .padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(if (showsGoal) 2.dp else 3.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            habit.name,
            textAlign = TextAlign.Center,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        // Between the name and the percentage, only when it fits whole: never cut (012 R23, R24).
        if (showsGoal && goal != null) {
            Text(
                goal,
                textAlign = TextAlign.Center,
                fontSize = GoalSize,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            text ?: stringResource(R.string.no_percentage),
            fontSize = 11.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 44 dp, or wider if a weekday or a number needs it, in any language and font size (009 R5). */
@Composable
private fun dateColumnWidth(days: List<DayRow>): Dp {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val weekday = LocalTextStyle.current.copy(fontSize = WeekdaySize, fontWeight = FontWeight.Medium)
    val number = LocalTextStyle.current.copy(fontSize = DayNumberSize, fontWeight = FontWeight.Bold)
    val month = days.firstOrNull()?.date
    return remember(month, measurer, density, weekday, number) {
        val widest = days.maxOfOrNull { day ->
            maxOf(
                measurer.measure(day.date.format(weekdayFormat), weekday, maxLines = 1).size.width,
                measurer.measure(day.date.format(dayNumberFormat), number, maxLines = 1).size.width,
            )
        } ?: 0
        with(density) { maxOf(MinDateColumnWidth, widest.toDp() + 6.dp) }
    }
}

@Composable
private fun GridRow(
    scroll: ScrollState,
    dateColumnWidth: Dp,
    dateCell: @Composable () -> Unit,
    habits: List<Habit>,
    columnWidth: Dp,
    drag: Drag?,
    rtl: Boolean,
    /** How the moved column's part of this row looks: its boxes get a sage tint (009 R21). */
    lifted: @Composable () -> Modifier,
    modifier: Modifier = Modifier,
    cell: @Composable (Habit) -> Unit,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = RowPadding), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(dateColumnWidth), contentAlignment = Alignment.CenterStart) { dateCell() }
        Row(Modifier.weight(1f).horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
            habits.forEach { habit ->
                // Keyed, so a column keeps its gesture while it moves among the others.
                key(habit.id) {
                    val moving = drag?.id == habit.id
                    Box(
                        Modifier
                            .width(columnWidth)
                            .then(
                                if (moving) {
                                    Modifier
                                        .fillMaxHeight()
                                        .zIndex(1f)
                                        .graphicsLayer { translationX = drag.offset * if (rtl) -1 else 1 }
                                        .then(lifted())
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) { cell(habit) }
                }
            }
        }
    }
}

/**
 * A rounded square. Gold with a dark check when done, whatever the day (008 R11). Open: an emerald outline on a
 * day that can be ticked, a grey one on a locked day, which explains itself when tapped, and a faint line on a
 * day still to come (008 R18).
 */
@Composable
private fun GridCell(day: DayRow, habit: Habit, actions: GridActions) {
    val colors = MaterialTheme.colorScheme
    val grid = LocalGridColors.current
    val done = habit.id in day.completed
    val description = stringResource(R.string.cell_description, habit.name, day.date.format(dayFormat))
    val stateText = stringResource(if (done) R.string.cell_done else R.string.cell_not_done)
    val shape = RoundedCornerShape(7.dp)
    val look = when {
        done -> Modifier.background(Brush.verticalGradient(listOf(grid.goldTop, grid.goldBottom))).border(1.dp, grid.goldEdge, shape)
        day.isEditable -> Modifier.border(2.dp, colors.primary, shape)
        day.isFuture -> Modifier.border(1.5.dp, colors.outlineVariant, shape)
        else -> Modifier.border(1.5.dp, grid.locked, shape)
    }
    val target = when {
        day.isEditable -> Modifier
            .toggleable(value = done, role = Role.Checkbox, onValueChange = { actions.onToggle(day.date, habit.id, it) })
            .semantics { contentDescription = description }
        day.isLocked -> Modifier
            .clickable(role = Role.Checkbox, onClick = actions.onLocked)
            .semantics {
                contentDescription = description
                stateDescription = stateText
            }
        else -> Modifier.clearAndSetSemantics {
            contentDescription = description
            stateDescription = stateText
            disabled()
        }
    }
    Box(Modifier.size(width = 48.dp, height = 44.dp).then(target), contentAlignment = Alignment.Center) {
        Box(Modifier.size(BoxSize).clip(shape).then(look), contentAlignment = Alignment.Center) {
            if (done) Icon(Icons.Default.Check, contentDescription = null, Modifier.size(16.dp), tint = colors.onTertiary)
        }
    }
}
