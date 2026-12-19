package com.example.habittracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import com.example.habittracker.domain.Habit
import com.example.habittracker.ui.theme.LocalGridColors
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private val MinDateColumnWidth = 76.dp
private val DatePadding = 12.dp
private val LockPadding = 10.dp
private val LockIconSize = 18.dp
private val LockGap = 6.dp
private val MinHabitColumnWidth = 72.dp
private val PlusColumnWidth = 52.dp
private val DateFontSize = 14.sp
private val HeaderFontSize = 13.sp
private val HeaderLineHeight = 15.sp
private val DayHeight = 50.dp
private val FutureDayHeight = 44.dp
private val BoxSize = 22.dp
private val LogoWidth = 200.dp
private const val LogoRatio = 1120f / 1180f
private val monthTitleFormat = DateTimeFormatter.ofPattern("MMMM yyyy")
private val dayFormat = DateTimeFormatter.ofPattern("EEE d")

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
    onRetry: () -> Unit,
) {
    val ready = state as? MonthUiState.Ready
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalContext.current.resources

    // Once unlocked, "Older days are locked" is no longer true.
    LaunchedEffect(ready?.isUnlocked) { if (ready?.isUnlocked == true) snackbar.currentSnackbarData?.dismiss() }

    /** A locked box, or the + or a name of a locked past month: says why nothing happened, and how (008 R18). */
    fun explainLock() {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                resources.getString(R.string.older_days_locked),
                actionLabel = resources.getString(R.string.unlock),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) onUnlock()
        }
    }

    val actions = GridActions(
        onToggle = onToggle,
        onLocked = ::explainLock,
        onToggleLock = { if (ready?.isUnlocked == true) onLock() else onUnlock() },
        onOpenHabits = { focus -> if (ready?.canManageHabits == true) onOpenHabits(focus) else explainLock() },
    )

    Scaffold(
        topBar = {
            MonthHeader(
                month = ready?.month,
                canGoForward = ready?.canGoToNextMonth == true,
                showMark = ready?.showsMark == true,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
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
                        state.habits.isNotEmpty() -> MonthCard { HabitGrid(state, actions) }
                        !state.isCurrentMonth -> MonthCard { EmptyPastMonth(state, actions) }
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
)

/** The month on a paper card that holds every control for it (008 R23). */
@Composable
private fun MonthCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) { content() }
}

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

/** A past month that tracked nothing: the header to unlock and add, and what to do (008 R18, R20). */
@Composable
private fun EmptyPastMonth(state: MonthUiState.Ready, actions: GridActions) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) {
            LockButton(state.isUnlocked, actions.onToggleLock)
            Spacer(Modifier.weight(1f))
            PlusButton(state.month, actions.onOpenHabits)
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

/** Before the first habit: the whole logo, which shows only here, and the first step (006 R10, 008 R2). */
@Composable
private fun FirstHabit(onCreate: () -> Unit) {
    Column(
        // Fills the screen and centres, or scrolls if a large font doesn't fit.
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(R.drawable.logo),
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

/** The month and its arrows (008 R20), and the mark at the end (008 R24). */
@Composable
private fun MonthHeader(
    month: YearMonth?,
    canGoForward: Boolean,
    showMark: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding() // edge-to-edge: keep the header out from under the status bar
                .padding(horizontal = 8.dp)
                .heightIn(min = 64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The month gets the room the mark leaves, and wraps if it must, so a large font never pushes the arrow
            // off the screen.
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPreviousMonth, enabled = month != null) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month))
                }
                Text(
                    month?.format(monthTitleFormat).orEmpty(),
                    Modifier.weight(1f, fill = false),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = onNextMonth, enabled = canGoForward) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month))
                }
            }
            if (showMark) BrandMark(end = 8.dp) // the row keeps 8 dp of its own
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

// ---- Month grid (001 R10–R15, 005 R6, 008 R18, R20, R23) ------------------------------------------------------

/**
 * Fixed date column at the start, the + at the end, and habit columns between them that share one horizontal
 * scroll state, so the header and every row scroll together when there are more habits than fit.
 */
@Composable
private fun HabitGrid(state: MonthUiState.Ready, actions: GridActions) {
    val colors = MaterialTheme.colorScheme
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

    val dateColumnWidth = dateColumnWidth(state.days)
    val monthName = state.month.format(monthNameFormat)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val available = maxWidth - dateColumnWidth - PlusColumnWidth
        val columnWidth: Dp = maxOf(MinHabitColumnWidth, available / state.habits.size)

        Column {
            GridRow(
                scroll = horizontalScroll,
                dateColumnWidth = dateColumnWidth,
                dateCell = { LockButton(state.isUnlocked, actions.onToggleLock) },
                habits = state.habits,
                columnWidth = columnWidth,
                modifier = Modifier.heightIn(min = 60.dp),
                end = {
                    // Habits that don't fit scroll under the +, which stays, behind a line (008 R20).
                    if (horizontalScroll.maxValue > 0) VerticalDivider(Modifier.height(36.dp).align(Alignment.CenterStart), color = colors.outlineVariant)
                    PlusButton(state.month, actions.onOpenHabits)
                },
            ) { habit -> HabitHeader(habit, state.completion?.getValue(habit.id), monthName) { actions.onOpenHabits(habit.id) } }
            HorizontalDivider(color = colors.outlineVariant)

            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(state.days, key = { it.date.toEpochDay() }) { day ->
                    GridRow(
                        scroll = horizontalScroll,
                        dateColumnWidth = dateColumnWidth,
                        dateCell = {
                            Text(
                                day.date.format(dayFormat),
                                Modifier.padding(start = DatePadding),
                                fontSize = DateFontSize,
                                maxLines = 1,
                                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    day.isFuture -> LocalGridColors.current.futureText
                                    day.isLocked -> colors.onSurfaceVariant
                                    else -> colors.onSurface
                                },
                            )
                        },
                        habits = state.habits,
                        columnWidth = columnWidth,
                        modifier = Modifier
                            .heightIn(min = if (day.isFuture) FutureDayHeight else DayHeight)
                            // Sage from edge to edge of the card (008 R23).
                            .then(if (day.isToday) Modifier.background(colors.primaryContainer) else Modifier),
                    ) { habit ->
                        GridCell(day, habit, actions)
                    }
                    HorizontalDivider(color = LocalGridColors.current.dayLine)
                }
            }
        }
    }
}

/** The lock before "Day": tapping it unlocks older days, or locks them again (008 R18). */
@Composable
private fun LockButton(unlocked: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(if (unlocked) R.string.lock_older_days else R.string.unlock_older_days)
    Row(
        Modifier
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            }
            .padding(start = LockPadding, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(LockGap),
    ) {
        Icon(
            painterResource(if (unlocked) R.drawable.ic_lock_open else R.drawable.ic_lock),
            contentDescription = null,
            Modifier.size(LockIconSize),
            tint = if (unlocked) colors.primary else colors.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.date_header),
            fontSize = HeaderFontSize,
            lineHeight = HeaderLineHeight,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

/** A round sage + at the end of the header: opens the month's habits (008 R20). */
@Composable
private fun PlusButton(month: YearMonth, onOpenHabits: (String?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.add_or_remove_habits, month.format(monthNameFormat))
    Box(
        Modifier
            .width(PlusColumnWidth)
            .heightIn(min = 48.dp)
            .clickable { onOpenHabits(null) }
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(36.dp).background(colors.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Add, contentDescription = null, Modifier.size(20.dp), tint = colors.primary)
        }
    }
}

/**
 * A column's habit and its completion: a number that informs, without judging it by colour (005 R9). Tapping
 * the name opens the month's habits at this habit (008 R20).
 */
@Composable
private fun HabitHeader(habit: Habit, percentage: Int?, monthName: String, onClick: () -> Unit) {
    // Each language writes the percent sign and the digits its own way.
    val text = percentage?.let { NumberFormat.getPercentInstance().format(it / 100.0) }
    val description = stringResource(R.string.habit_header_description, habit.name, monthName)
    val completion = if (text != null) stringResource(R.string.completion_description, habit.name, text)
    else stringResource(R.string.no_completion_description, habit.name)
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = description
                stateDescription = completion
                role = Role.Button
            }
            .padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.Bottom),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            habit.name,
            textAlign = TextAlign.Center,
            fontSize = HeaderFontSize,
            lineHeight = HeaderLineHeight,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        // So the percentages are on one line, whether a name takes one line or two (005 R9).
        Text(
            text ?: stringResource(R.string.no_percentage),
            Modifier.padding(bottom = 6.dp),
            fontSize = 12.sp,
            lineHeight = HeaderLineHeight,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Wide enough for the longest date of the month, and for the lock with "Day", in any language and font size. */
@Composable
private fun dateColumnWidth(days: List<DayRow>): Dp {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    // Bold, because today's date is, and it can be the longest one.
    val style = LocalTextStyle.current.copy(fontSize = DateFontSize, fontWeight = FontWeight.Bold)
    val headerStyle = LocalTextStyle.current.copy(fontSize = HeaderFontSize, fontWeight = FontWeight.SemiBold)
    val header = stringResource(R.string.date_header)
    val month = days.firstOrNull()?.date
    return remember(month, measurer, density, style, header) {
        val longest = days.maxOfOrNull { measurer.measure(it.date.format(dayFormat), style, maxLines = 1).size.width } ?: 0
        val lock = measurer.measure(header, headerStyle, maxLines = 1).size.width
        with(density) {
            maxOf(MinDateColumnWidth, longest.toDp() + DatePadding * 2, LockPadding + LockIconSize + LockGap + lock.toDp() + 8.dp)
        }
    }
}

@Composable
private fun GridRow(
    scroll: ScrollState,
    dateColumnWidth: Dp,
    dateCell: @Composable () -> Unit,
    habits: List<Habit>,
    columnWidth: Dp,
    modifier: Modifier = Modifier,
    end: @Composable (BoxScope.() -> Unit)? = null,
    cell: @Composable (Habit) -> Unit,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(dateColumnWidth), contentAlignment = Alignment.CenterStart) { dateCell() }
        Row(Modifier.weight(1f).horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
            habits.forEach { habit ->
                Box(Modifier.width(columnWidth), contentAlignment = Alignment.Center) { cell(habit) }
            }
        }
        Box(Modifier.width(PlusColumnWidth), contentAlignment = Alignment.Center) { end?.invoke(this) }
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
    Box(Modifier.size(width = 48.dp, height = 40.dp).then(target), contentAlignment = Alignment.Center) {
        Box(Modifier.size(BoxSize).clip(shape).then(look), contentAlignment = Alignment.Center) {
            if (done) Icon(Icons.Default.Check, contentDescription = null, Modifier.size(16.dp), tint = colors.onTertiary)
        }
    }
}
