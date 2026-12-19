package com.example.habittracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.semantics.heading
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
private val MinBoxHeight = 38.dp
private val BoxLineHeight = 15.sp
private val LogoWidth = 200.dp
private const val LogoRatio = 1050f / 994f
private val monthTitleFormat = DateTimeFormatter.ofPattern("MMMM yyyy")
private val dayFormat = DateTimeFormatter.ofPattern("EEE d")

@Composable
fun MonthScreen(viewModel: MonthViewModel, monthHabits: MonthHabitsViewModel, onChooseHabits: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val monthHabitsState by monthHabits.uiState.collectAsStateWithLifecycle()
    // Kept here and not with its button, which goes as soon as the first habit is created (006 R10).
    var showCreate by rememberSaveable { mutableStateOf(false) }
    MonthScreenContent(
        state = state,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onChooseHabits = onChooseHabits,
        onCreateFirst = { showCreate = true },
        onToggle = viewModel::setCompleted,
        onStartEditing = viewModel::startEditing,
        onStopEditing = viewModel::stopEditing,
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
    onChooseHabits: () -> Unit,
    onCreateFirst: () -> Unit,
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
                    val currentIsEmpty = state.isCurrentMonth && state.habits.isEmpty()
                    if (state.isCurrentMonth && !currentIsEmpty) TodayBanner(state)
                    // An empty current month keeps its single button (003 R13): there is nothing to tick.
                    if (!currentIsEmpty || state.isEditing) EditRow(state, onStartEditing, onStopEditing)
                    when {
                        state.habits.isNotEmpty() -> HabitGrid(state, onToggle)
                        // Without editing a past month only says so; the Edit row is the way in (004 R6).
                        !state.isCurrentMonth && !state.isEditing -> CenteredMessage(stringResource(R.string.empty_past_month)) {}
                        state.hasNoHabits -> FirstHabit(onCreateFirst)
                        else -> EmptyMonth(state, onChooseHabits)
                    }
                }
            }
        }
    }
}

/** There are habits, but this month tracks none: one button to choose them (003 R13, 004 R6). */
@Composable
private fun EmptyMonth(state: MonthUiState.Ready, onChooseHabits: () -> Unit) {
    val monthName = state.month.format(monthNameFormat)
    CenteredMessage(
        if (state.isCurrentMonth) stringResource(R.string.month_empty, monthName) else stringResource(R.string.empty_past_month),
    ) {
        Button(onChooseHabits, Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.track_habits_for, monthName), fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Before the first habit: the whole logo, which shows only here, and the first step (006 R10, R14). */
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

// ---- Today banner (006 R17) -------------------------------------------------------------------

/**
 * What has been ticked today. It only shows: ticking happens in the grid, so nothing here can be tapped, and
 * a screen reader gets it as one text.
 */
@Composable
private fun TodayBanner(state: MonthUiState.Ready) {
    val done = state.todayDone ?: return
    val day = state.today.format(dayFormat)
    val (ticked, open) = state.habits.partition { it.id in done }
    val none = stringResource(R.string.today_none)
    fun names(habits: List<Habit>) = if (habits.isEmpty()) none else habits.joinToString { it.name }
    val description = stringResource(R.string.today_description, day, names(ticked), names(open))
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                stringResource(R.string.today_title, day),
                Modifier.padding(horizontal = 14.dp),
                fontSize = 16.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Bold,
            )
            TodayBoxes(state.habits, done)
        }
    }
}

/**
 * Boxes that all have the same size, in column order. Three per row, or two at a large font size. Up to two
 * rows; with more habits than that, the two rows scroll sideways (004 R14).
 */
@Composable
private fun TodayBoxes(habits: List<Habit>, done: Set<String>) {
    val gap = 6.dp
    val sides = 12.dp
    val density = LocalDensity.current
    val perRow = if (density.fontScale > 1.3f) 2 else 3
    // Room for two lines of text in every box, so a long name doesn't make its box taller than the others.
    val height = maxOf(MinBoxHeight, with(density) { BoxLineHeight.toDp() } * 2 + 8.dp)
    if (habits.size <= perRow * 2) {
        Column(Modifier.padding(horizontal = sides), verticalArrangement = Arrangement.spacedBy(gap)) {
            habits.chunked(perRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { TodayBox(it.name, it.id in done, Modifier.weight(1f).height(height)) }
                    repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    } else {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // A little narrower than in a full row, so the next column peeks in and invites a swipe.
            val width = (maxWidth - sides - gap * perRow) / (perRow + 0.25f)
            LazyRow(contentPadding = PaddingValues(horizontal = sides), horizontalArrangement = Arrangement.spacedBy(gap)) {
                items(habits.chunked(2), key = { it.first().id }) { column ->
                    Column(Modifier.width(width), verticalArrangement = Arrangement.spacedBy(gap)) {
                        column.forEach { TodayBox(it.name, it.id in done, Modifier.fillMaxWidth().height(height)) }
                    }
                }
            }
        }
    }
}

/** Green with a check, or quiet with only the name: an empty checkbox or an outline would invite a tap. */
@Composable
private fun TodayBox(name: String, ticked: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val content = if (ticked) colors.onPrimaryContainer else colors.onSurfaceVariant
    Row(
        modifier
            .background(if (ticked) colors.primaryContainer else colors.surfaceContainerHigh, RoundedCornerShape(8.dp))
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        if (ticked) Icon(Icons.Default.Check, contentDescription = null, Modifier.size(14.dp), tint = content)
        Text(
            name,
            Modifier.weight(1f, fill = false),
            fontSize = 13.sp,
            lineHeight = BoxLineHeight,
            fontWeight = if (ticked) FontWeight.SemiBold else FontWeight.Medium,
            color = content,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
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

    // Open on today (current month) or the top (past months), with a little context above today. Today is only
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
                        GridCell(day, habit, onToggle)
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

/** A rounded square: filled when done. Stronger, with a 48dp target, on a day that can be changed; else read-only. */
@Composable
private fun GridCell(day: DayRow, habit: Habit, onToggle: (LocalDate, String, Boolean) -> Unit) {
    val canTick = day.isEditable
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
