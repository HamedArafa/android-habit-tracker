package com.example.habittracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val DateColumnWidth = 76.dp
private val MinHabitColumnWidth = 72.dp
private val TileHeight = 76.dp
private val monthTitleFormat = DateTimeFormatter.ofPattern("MMMM yyyy")
private val dayFormat = DateTimeFormatter.ofPattern("EEE d")

@Composable
fun MonthScreen(viewModel: MonthViewModel, onOpenHabits: () -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    MonthScreenContent(
        state = state,
        onPreviousMonth = viewModel::previousMonth,
        onNextMonth = viewModel::nextMonth,
        onOpenHabits = onOpenHabits,
        onToggle = viewModel::setCompleted,
        onRetry = viewModel::retryLoad,
        onToggleChip = { viewModel.toggleSetupChip(it) },
        onCreate = viewModel::createHabit,
        onTrackExisting = viewModel::trackExisting,
    )
}

@Composable
fun MonthScreenContent(
    state: MonthUiState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenHabits: () -> Unit,
    onToggle: (LocalDate, String, Boolean) -> Unit,
    onRetry: () -> Unit,
    onToggleChip: (String) -> Unit,
    onCreate: (String, Boolean) -> HabitError?,
    onTrackExisting: (String) -> HabitError?,
) {
    var showNewHabit by rememberSaveable { mutableStateOf(false) }
    // The setup view stays up after the first chip is tapped, until "Start tracking" (002 R13).
    var inSetup by rememberSaveable { mutableStateOf(false) }
    val ready = state as? MonthUiState.Ready
    val currentMonthEmpty = ready != null && ready.isCurrentMonth && ready.habits.isEmpty()
    LaunchedEffect(currentMonthEmpty) { if (currentMonthEmpty) inSetup = true }

    Scaffold(
        topBar = {
            MonthHeader(
                title = ready?.month?.format(monthTitleFormat).orEmpty(),
                canGoBack = ready != null,
                canGoForward = ready?.canGoToNextMonth == true,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onOpenHabits = onOpenHabits.takeIf { ready != null },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                MonthUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                MonthUiState.LoadFailed -> CenteredMessage(stringResource(R.string.loading_failed)) {
                    Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
                }
                is MonthUiState.Ready -> Column(Modifier.fillMaxSize()) {
                    if (state.saveFailed) SaveFailedBanner()
                    when {
                        state.isCurrentMonth && (inSetup || state.habits.isEmpty()) -> SetupContent(
                            state = state,
                            onToggleChip = onToggleChip,
                            onCreateOwn = { showNewHabit = true },
                            onOpenHabits = onOpenHabits,
                            onStart = { inSetup = false },
                        )
                        state.habits.isEmpty() -> CenteredMessage(stringResource(R.string.empty_past_month)) {}
                        else -> {
                            if (state.isCurrentMonth) TodayCard(state, onToggle)
                            HabitGrid(state, onToggle)
                        }
                    }
                }
            }
        }
    }

    if (showNewHabit && ready != null) {
        HabitNameSheet(
            month = YearMonth.from(ready.today),
            library = ready.library,
            linkedNow = ready.linkedNow,
            onDismiss = { showNewHabit = false },
            onCreate = onCreate,
            onTrackExisting = onTrackExisting,
        )
    }
}

@Composable
private fun MonthHeader(
    title: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onOpenHabits: (() -> Unit)?,
) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding() // edge-to-edge: keep the header out from under the status bar
                .padding(horizontal = 8.dp)
                .height(64.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPreviousMonth, enabled = canGoBack) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month))
            }
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = onNextMonth, enabled = canGoForward) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month))
            }
            Spacer(Modifier.weight(1f))
            if (onOpenHabits != null) {
                IconButton(onClick = onOpenHabits) {
                    Icon(Icons.AutoMirrored.Filled.List, stringResource(R.string.open_habits))
                }
            }
        }
    }
}

@Composable
internal fun SaveFailedBanner() {
    Text(
        stringResource(R.string.save_failed),
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(12.dp),
        color = MaterialTheme.colorScheme.onErrorContainer,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
internal fun CenteredMessage(text: String, action: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        Box(Modifier.padding(top = 16.dp)) { action() }
    }
}

// ---- First launch / empty current month (002 R13) ---------------------------------------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupContent(
    state: MonthUiState.Ready,
    onToggleChip: (String) -> Unit,
    onCreateOwn: () -> Unit,
    onOpenHabits: () -> Unit,
    onStart: () -> Unit,
) {
    val monthName = state.month.format(monthNameFormat)
    val added = state.habits.size
    val unlinkedLibrary = state.library.count { it.id !in state.linkedNow }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 32.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DecorativeWeek()
                Text(
                    stringResource(R.string.setup_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.setup_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // No pre-installed habits: the list holds only what the user adds (002 R13).
            if (state.setupChips.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionLabel(stringResource(R.string.setup_your_habits), Modifier)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.setupChips.forEach { chip -> SetupChipButton(chip, onClick = { onToggleChip(chip.id) }) }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DashedButton(stringResource(R.string.setup_create_own), onClick = onCreateOwn)
                if (unlinkedLibrary > 0) {
                    TextButton(onClick = onOpenHabits, Modifier.align(Alignment.CenterHorizontally)) {
                        Text(stringResource(R.string.setup_choose_existing))
                    }
                }
            }
        }
        Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (added > 0) pluralStringResource(R.plurals.setup_added, added, added, monthName)
                else stringResource(R.string.setup_none_added, monthName),
                Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Button(
                onClick = onStart,
                enabled = added > 0,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface,
                ),
            ) { Text(stringResource(R.string.setup_start), fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun DecorativeWeek() {
    val primary = MaterialTheme.colorScheme.primary
    val light = MaterialTheme.colorScheme.primaryContainer
    val empty = MaterialTheme.colorScheme.surfaceVariant
    Row(Modifier.padding(bottom = 12.dp).clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(primary, primary, light, primary, null, empty, empty).forEach { fill ->
            Box(
                Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .then(if (fill != null) Modifier.background(fill) else Modifier.border(2.dp, primary, RoundedCornerShape(6.dp))),
            )
        }
    }
}

@Composable
private fun SetupChipButton(chip: SetupChip, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (chip.selected) colors.primary else colors.surfaceContainerLowest,
        contentColor = if (chip.selected) colors.onPrimary else colors.onSurface,
        border = if (chip.selected) null else BorderStroke(1.dp, colors.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .heightIn(min = 40.dp)
            .toggleable(value = chip.selected, role = Role.Checkbox, onValueChange = { onClick() }),
    ) {
        Row(
            Modifier.padding(start = if (chip.selected) 12.dp else 16.dp, end = 16.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (chip.selected) Icon(Icons.Default.Check, contentDescription = null, Modifier.size(18.dp))
            Text(chip.name, fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun DashedButton(text: String, onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.outline
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .drawBehind {
                drawRoundRect(
                    color = color,
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))),
                    cornerRadius = CornerRadius(size.height / 2),
                )
            },
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    ) {
        Icon(Icons.Default.Add, contentDescription = null, Modifier.size(20.dp))
        Text(text, Modifier.padding(start = 8.dp), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

// ---- Today card (002 R14) ---------------------------------------------------------------------

@Composable
private fun TodayCard(state: MonthUiState.Ready, onToggle: (LocalDate, String, Boolean) -> Unit) {
    val done = state.todayDone ?: return
    val total = state.habits.size
    val doneCount = state.habits.count { it.id in done }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.today_title, state.today.format(dayFormat)),
                    Modifier.weight(1f),
                    fontSize = 17.sp,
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
            TodayTiles(state.habits, done) { habit, checked -> onToggle(state.today, habit.id, checked) }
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

/** Three tiles per row. Up to six habits show as two rows; more scroll sideways in two rows. */
@Composable
private fun TodayTiles(habits: List<Habit>, done: Set<String>, onToggle: (Habit, Boolean) -> Unit) {
    val gap = 8.dp
    if (habits.size <= 6) {
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            habits.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEach { habit ->
                        TodayTile(habit, habit.id in done, Modifier.weight(1f)) { onToggle(habit, it) }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    } else {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // A little less than a third, so the next column peeks in and invites a swipe.
            val tileWidth = (maxWidth - gap * 2) / 3.25f
            LazyRow(horizontalArrangement = Arrangement.spacedBy(gap)) {
                items(habits.chunked(2), key = { it.first().id }) { column ->
                    Column(Modifier.width(tileWidth), verticalArrangement = Arrangement.spacedBy(gap)) {
                        column.forEach { habit ->
                            TodayTile(habit, habit.id in done, Modifier.fillMaxWidth()) { onToggle(habit, it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayTile(habit: Habit, checked: Boolean, modifier: Modifier, onToggle: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (checked) colors.primary else colors.surfaceContainerLowest,
        contentColor = if (checked) colors.onPrimary else colors.onSurface,
        border = if (checked) null else BorderStroke(1.5.dp, colors.outline.copy(alpha = 0.45f)),
        modifier = modifier
            .heightIn(min = TileHeight)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onToggle),
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (checked) {
                Icon(Icons.Default.Check, contentDescription = null, Modifier.size(22.dp))
            } else {
                Box(Modifier.padding(1.dp).size(20.dp).border(2.dp, colors.outline, RoundedCornerShape(6.dp)))
            }
            Text(
                habit.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

// ---- Month grid (001 R10–R15) -----------------------------------------------------------------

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

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val available = maxWidth - DateColumnWidth - 32.dp
        val columnWidth: Dp = maxOf(MinHabitColumnWidth, available / state.habits.size)

        Column(Modifier.padding(horizontal = 16.dp)) {
            GridRow(
                scroll = horizontalScroll,
                dateCell = {
                    Text(
                        stringResource(R.string.date_header).uppercase(),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                habits = state.habits,
                columnWidth = columnWidth,
                modifier = Modifier.heightIn(min = 36.dp).padding(vertical = 6.dp),
            ) { habit ->
                Text(
                    habit.name,
                    textAlign = TextAlign.Center,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(state.days, key = { it.date.toEpochDay() }) { day ->
                    GridRow(
                        scroll = horizontalScroll,
                        dateCell = {
                            Text(
                                day.date.format(dayFormat),
                                fontSize = 14.sp,
                                fontWeight = if (day.isToday) FontWeight.Bold else FontWeight.Normal,
                                color = if (day.isFuture) MaterialTheme.colorScheme.outline
                                else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        habits = state.habits,
                        columnWidth = columnWidth,
                        modifier = Modifier
                            .height(if (day.isToday) 48.dp else 40.dp)
                            .then(
                                if (day.isToday) Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp))
                                else Modifier,
                            ),
                        dateStart = if (day.isToday) 8.dp else 0.dp,
                    ) { habit ->
                        GridCell(day, habit, onToggle)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
private fun GridRow(
    scroll: ScrollState,
    dateCell: @Composable () -> Unit,
    habits: List<Habit>,
    columnWidth: Dp,
    modifier: Modifier = Modifier,
    dateStart: Dp = 0.dp,
    cell: @Composable (Habit) -> Unit,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(DateColumnWidth).padding(start = dateStart), contentAlignment = Alignment.CenterStart) {
            dateCell()
        }
        Row(Modifier.weight(1f).horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
            habits.forEach { habit ->
                Box(Modifier.width(columnWidth), contentAlignment = Alignment.Center) { cell(habit) }
            }
        }
    }
}

/** A rounded square: filled when done; today's are tappable (48dp target), all others read-only. */
@Composable
private fun GridCell(day: DayRow, habit: Habit, onToggle: (LocalDate, String, Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val done = habit.id in day.completed
    val description = stringResource(R.string.cell_description, habit.name, day.date.format(dayFormat))
    val stateText = stringResource(if (done) R.string.cell_done else R.string.cell_not_done)
    val shape = RoundedCornerShape(6.dp)
    val fill: Color = when {
        !done -> Color.Transparent
        day.isToday -> colors.primary
        else -> colors.secondary
    }
    val border: BorderStroke? = when {
        done -> null
        day.isToday -> BorderStroke(2.dp, colors.primary)
        day.isFuture -> BorderStroke(1.5.dp, colors.outlineVariant)
        else -> BorderStroke(1.5.dp, colors.outline.copy(alpha = 0.5f))
    }
    val target = if (day.isEditable) {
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
