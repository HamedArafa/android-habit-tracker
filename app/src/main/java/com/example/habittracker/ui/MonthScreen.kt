package com.example.habittracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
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
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val MinDateColumnWidth = 76.dp
private val DatePadding = 8.dp
private val MinHabitColumnWidth = 72.dp
private val DateFontSize = 14.sp
private val HeaderLineHeight = 15.sp
private val MinTileHeight = 40.dp
private val TileLineHeight = 16.sp
private val monthTitleFormat = DateTimeFormatter.ofPattern("MMMM yyyy")
private val dayFormat = DateTimeFormatter.ofPattern("EEE d")

@Composable
fun MonthScreen(viewModel: MonthViewModel, onChooseHabits: () -> Unit, onOpenHabits: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MonthScreenContent(
        state = state,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onChooseHabits = onChooseHabits,
        onOpenHabits = onOpenHabits,
        onToggle = viewModel::setCompleted,
        onStartEditing = viewModel::startEditing,
        onStopEditing = viewModel::stopEditing,
        onRetry = viewModel::retryLoad,
    )
}

@Composable
fun MonthScreenContent(
    state: MonthUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onChooseHabits: () -> Unit,
    onOpenHabits: () -> Unit,
    onToggle: (LocalDate, String, Boolean) -> Unit,
    onStartEditing: () -> Unit,
    onStopEditing: () -> Unit,
    onRetry: () -> Unit,
) {
    val ready = state as? MonthUiState.Ready

    Scaffold(
        topBar = {
            MonthHeader(
                month = ready?.month,
                canGoForward = ready?.canGoToNextMonth == true,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                // A past month's habits can only be changed while it is being edited (004 R6).
                onChooseHabits = onChooseHabits.takeIf { ready != null && (ready.isCurrentMonth || ready.isEditing) },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                MonthUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                MonthUiState.LoadFailed -> LoadFailedMessage(onRetry)
                is MonthUiState.Ready -> Column(Modifier.fillMaxSize()) {
                    if (state.saveFailed) SaveFailedBanner()
                    val currentIsEmpty = state.isCurrentMonth && state.active.isEmpty()
                    if (state.isCurrentMonth && !currentIsEmpty) TodayCard(state, onToggle)
                    // An empty current month keeps its single button (003 R13): there is nothing to tick.
                    if (!currentIsEmpty || state.isEditing) EditRow(state, onStartEditing, onStopEditing)
                    when {
                        currentIsEmpty -> EmptyMonth(state, if (state.libraryIsEmpty) onOpenHabits else onChooseHabits)
                        state.habits.isEmpty() -> EmptyPastMonth(state, onChooseHabits)
                        else -> HabitGrid(state, onToggle)
                    }
                }
            }
        }
    }
}

/** The current month has no habits: one button to the next step (003 R13). */
@Composable
private fun EmptyMonth(state: MonthUiState.Ready, onClick: () -> Unit) {
    val monthName = state.month.format(monthNameFormat)
    CenteredMessage(stringResource(R.string.month_empty, monthName)) {
        Button(onClick, Modifier.heightIn(min = 48.dp)) {
            Text(
                if (state.libraryIsEmpty) stringResource(R.string.create_first_habit)
                else stringResource(R.string.track_habits_for, monthName),
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/** Without editing there is only the text; the Edit row above it is the way in (004 R6). */
@Composable
private fun EmptyPastMonth(state: MonthUiState.Ready, onChooseHabits: () -> Unit) {
    CenteredMessage(stringResource(R.string.empty_past_month)) {
        if (state.isEditing) {
            Button(onChooseHabits, Modifier.heightIn(min = 48.dp)) {
                Text(
                    stringResource(R.string.track_habits_for, state.month.format(monthNameFormat)),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Above the grid in every month: says what can be changed, and turns editing on and off (004 R5). */
@Composable
private fun EditRow(state: MonthUiState.Ready, onStart: () -> Unit, onStop: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val monthName = state.month.format(monthNameFormat)
    val editing = state.isEditing
    Row(
        Modifier
            .padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            .fillMaxWidth()
            .then(if (editing) Modifier.background(colors.primaryContainer, RoundedCornerShape(14.dp)) else Modifier)
            .heightIn(min = 48.dp)
            .padding(start = if (editing) 14.dp else 8.dp, end = if (editing) 6.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (editing) {
            Icon(Icons.Outlined.Edit, contentDescription = null, Modifier.size(18.dp), tint = colors.onPrimaryContainer)
        }
        // The same text in both states, so a screen reader announces the change (004 AC17). A past month
        // has nothing to explain: its button says it all.
        Text(
            when {
                editing -> stringResource(R.string.editing_month, monthName)
                state.isCurrentMonth -> stringResource(R.string.last_days_editable)
                else -> ""
            },
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            fontSize = if (editing) 15.sp else 13.sp,
            fontWeight = if (editing) FontWeight.SemiBold else FontWeight.Normal,
            color = if (editing) colors.onPrimaryContainer else colors.onSurfaceVariant,
        )
        if (editing) {
            Button(onStop, Modifier.heightIn(min = 36.dp), contentPadding = PaddingValues(horizontal = 18.dp)) { Text(stringResource(R.string.done), fontWeight = FontWeight.SemiBold) }
        } else {
            // "Full" sets it apart from the last 3 days, which need no button in the current month.
            val text = stringResource(if (state.isCurrentMonth) R.string.full_edit else R.string.edit)
            val label = stringResource(if (state.isCurrentMonth) R.string.full_edit_month else R.string.edit_month, monthName)
            TextButton(onStart, Modifier.heightIn(min = 48.dp).semantics { contentDescription = label }) {
                Icon(Icons.Outlined.Edit, contentDescription = null, Modifier.size(18.dp))
                Text(text, Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MonthHeader(
    month: YearMonth?,
    canGoForward: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onChooseHabits: (() -> Unit)?,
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
            // The weights give the buttons their space first. The title gets the rest and wraps if it must,
            // so a large font never pushes a button off the screen.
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
            if (month != null && onChooseHabits != null) {
                IconButton(onClick = onChooseHabits) {
                    Icon(
                        painterResource(R.drawable.ic_tune),
                        stringResource(R.string.track_habits_for, month.format(monthNameFormat)),
                    )
                }
            }
        }
    }
}

// ---- Today card (002 R14) ---------------------------------------------------------------------

@Composable
private fun TodayCard(state: MonthUiState.Ready, onToggle: (LocalDate, String, Boolean) -> Unit) {
    val done = state.todayDone ?: return
    val total = state.active.size
    val doneCount = state.active.count { it.id in done }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp),
    ) {
        Column(
            Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.today_title, state.today.format(dayFormat)),
                    Modifier.weight(1f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.today_progress, doneCount, total),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            ProgressBar(if (total == 0) 0f else doneCount.toFloat() / total)
            TodayTiles(state.active, done) { habit, checked -> onToggle(state.today, habit.id, checked) }
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clearAndSetSemantics {},
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .clip(RoundedCornerShape(3.dp))
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

/**
 * Small tiles that all have the same size (004 R14). Three per row, or two at a large font size. Up to two
 * rows; with more habits than that, the two rows scroll sideways.
 */
@Composable
private fun TodayTiles(habits: List<Habit>, done: Set<String>, onToggle: (Habit, Boolean) -> Unit) {
    val gap = 8.dp
    val density = LocalDensity.current
    val perRow = if (density.fontScale > 1.3f) 2 else 3
    // Room for two lines of text in every tile, so a long name doesn't make its tile taller than the others.
    val tileHeight = maxOf(MinTileHeight, with(density) { TileLineHeight.toDp() } * 2 + 8.dp)
    if (habits.size <= perRow * 2) {
        Column {
            habits.chunked(perRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { habit ->
                        TodayTile(habit, habit.id in done, tileHeight, Modifier.weight(1f)) { onToggle(habit, it) }
                    }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    } else {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // A little narrower than in a full row, so the next column peeks in and invites a swipe.
            val tileWidth = (maxWidth - gap * (perRow - 1)) / (perRow + 0.25f)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                items(habits.chunked(2), key = { it.first().id }) { column ->
                    Column(Modifier.width(tileWidth)) {
                        column.forEach { habit ->
                            TodayTile(habit, habit.id in done, tileHeight, Modifier.fillMaxWidth()) { onToggle(habit, it) }
                        }
                    }
                }
            }
        }
    }
}

/** The tap target is 4dp taller than the tile at the top and the bottom, which is also the gap between rows. */
@Composable
private fun TodayTile(habit: Habit, checked: Boolean, height: Dp, modifier: Modifier, onToggle: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .clip(shape)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onToggle)
            .padding(vertical = 4.dp),
    ) {
        Surface(
            shape = shape,
            color = if (checked) colors.primary else colors.surfaceContainerLowest,
            contentColor = if (checked) colors.onPrimary else colors.onSurface,
            border = if (checked) null else BorderStroke(1.5.dp, colors.outline.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().height(height),
        ) {
            Row(
                Modifier.padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (checked) {
                    Icon(Icons.Default.Check, contentDescription = null, Modifier.size(18.dp))
                } else {
                    Box(Modifier.size(18.dp).border(2.dp, colors.outline, RoundedCornerShape(5.dp)))
                }
                Text(
                    habit.name,
                    fontSize = 13.sp,
                    lineHeight = TileLineHeight,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

// ---- Month grid (001 R10–R15, 005 R6) -----------------------------------------------------------------

/**
 * Fixed date column at the start + habit columns that share one horizontal scroll state, so the
 * header and every row scroll together when there are more habits than fit on screen.
 */
@Composable
private fun HabitGrid(state: MonthUiState.Ready, onToggle: (LocalDate, String, Boolean) -> Unit) {
    val horizontalScroll = rememberScrollState()
    val listState = rememberLazyListState()
    val todayIndex = state.days.indexOfFirst { it.isToday }

    // Open on today (current month) or the top (past months); a little context above today.
    LaunchedEffect(state.month) {
        listState.scrollToItem(if (todayIndex >= 0) (todayIndex - 2).coerceAtLeast(0) else 0)
    }

    val dateColumnWidth = dateColumnWidth(state.days)

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val available = maxWidth - dateColumnWidth - 32.dp
        val columnWidth: Dp = maxOf(MinHabitColumnWidth, available / state.habits.size)

        Column(Modifier.padding(horizontal = 16.dp)) {
            GridRow(
                scroll = horizontalScroll,
                dateColumnWidth = dateColumnWidth,
                dateCell = {
                    Text(
                        stringResource(R.string.date_header),
                        fontSize = 13.sp,
                        lineHeight = HeaderLineHeight,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                habits = state.habits,
                columnWidth = columnWidth,
                modifier = Modifier.heightIn(min = 52.dp).padding(bottom = 6.dp),
                // So the percentages are on one line, whether a name takes one line or two (005 R9).
                verticalAlignment = Alignment.Bottom,
            ) { habit -> HabitHeader(habit.name, state.completion?.getValue(habit.id)) }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(state.days, key = { it.date.toEpochDay() }) { day ->
                    GridRow(
                        scroll = horizontalScroll,
                        dateColumnWidth = dateColumnWidth,
                        dateCell = {
                            Text(
                                day.date.format(dayFormat),
                                fontSize = DateFontSize,
                                maxLines = 1,
                                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                                color = if (day.isFuture) MaterialTheme.colorScheme.outline
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        habits = state.habits,
                        columnWidth = columnWidth,
                        modifier = Modifier
                            .heightIn(min = if (day.isEditable) 48.dp else 40.dp)
                            .then(
                                if (day.isToday) Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp))
                                else Modifier,
                            ),
                    ) { habit ->
                        GridCell(day, habit, canTick = state.canTick(day, habit), onToggle)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }
        }
    }
}

/** A column's habit and its completion: a number that informs, without judging it by colour (005 R9). */
@Composable
private fun HabitHeader(name: String, percentage: Int?) {
    // Each language writes the percent sign and the digits its own way.
    val text = percentage?.let { NumberFormat.getPercentInstance().format(it / 100.0) }
    val description = if (text != null) stringResource(R.string.completion_description, name, text)
    else stringResource(R.string.no_completion_description, name)
    Column(
        Modifier.padding(horizontal = 4.dp).clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            name,
            textAlign = TextAlign.Center,
            fontSize = 13.sp,
            lineHeight = HeaderLineHeight,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text ?: stringResource(R.string.no_percentage),
            fontSize = 12.sp,
            lineHeight = HeaderLineHeight,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Wide enough for the longest date of the month, in any language and at any font size. */
@Composable
private fun dateColumnWidth(days: List<DayRow>): Dp {
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    // Bold, because today's date is, and it can be the longest one.
    val style = LocalTextStyle.current.copy(fontSize = DateFontSize, fontWeight = FontWeight.Bold)
    val month = days.firstOrNull()?.date
    return remember(month, measurer, density, style) {
        val longest = days.maxOfOrNull { measurer.measure(it.date.format(dayFormat), style, maxLines = 1).size.width } ?: 0
        maxOf(MinDateColumnWidth, with(density) { longest.toDp() } + DatePadding * 2)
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
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    cell: @Composable (Habit) -> Unit,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = verticalAlignment) {
        Box(Modifier.width(dateColumnWidth).padding(start = DatePadding), contentAlignment = Alignment.CenterStart) {
            dateCell()
        }
        Row(Modifier.weight(1f).horizontalScroll(scroll), verticalAlignment = verticalAlignment) {
            habits.forEach { habit ->
                Box(Modifier.width(columnWidth), contentAlignment = Alignment.Center) { cell(habit) }
            }
        }
    }
}

/** A rounded square: filled when done. Stronger, with a 48dp target, if it [canTick]; else read-only. */
@Composable
private fun GridCell(day: DayRow, habit: Habit, canTick: Boolean, onToggle: (LocalDate, String, Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val done = habit.id in day.completed
    val description = stringResource(R.string.cell_description, habit.name, day.date.format(dayFormat))
    val stateText = stringResource(if (done) R.string.cell_done else R.string.cell_not_done)
    val shape = RoundedCornerShape(6.dp)
    val fill: Color = when {
        !done -> if (canTick) colors.surfaceContainerLowest else Color.Transparent
        canTick -> colors.primary
        else -> colors.secondary
    }
    val border: BorderStroke? = when {
        done -> null
        canTick -> BorderStroke(2.dp, colors.primary)
        day.isFuture -> BorderStroke(1.5.dp, colors.outlineVariant)
        else -> BorderStroke(1.5.dp, colors.outline.copy(alpha = 0.5f))
    }
    val target = if (canTick) {
        Modifier
            .size(48.dp)
            .toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle(day.date, habit.id, it) })
            .semantics { contentDescription = description }
    } else {
        Modifier.size(40.dp).clearAndSetSemantics {
            contentDescription = description
            stateDescription = stateText
        }
    }
    Box(target, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(20.dp)
                .clip(shape)
                .background(fill)
                .then(if (border != null) Modifier.border(border, shape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Default.Check, contentDescription = null, Modifier.size(14.dp), tint = colors.onPrimary)
        }
    }
}
