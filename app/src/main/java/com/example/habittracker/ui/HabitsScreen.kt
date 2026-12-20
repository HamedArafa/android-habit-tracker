package com.example.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.wrapContentHeight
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.material3.ripple
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.habittracker.R
import java.time.YearMonth

@Composable
fun HabitsScreen(viewModel: HabitsViewModel, onOpen: (String) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HabitsScreenContent(state, onRetry = viewModel::retryLoad, onOpen = onOpen)
}

/** An overview: every habit, changing nothing (006 R5); each pill opens the habit's chart (010 R18, 011 R18 to R22). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitsScreenContent(state: HabitsUiState, onRetry: () -> Unit, onOpen: (String) -> Unit = {}) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_habits), fontSize = 24.sp, fontWeight = FontWeight.Bold) },
                actions = { BrandMark(end = 12.dp) }, // the bar keeps 4 dp of its own
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                HabitsUiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                HabitsUiState.LoadFailed -> LoadFailedMessage(onRetry)
                is HabitsUiState.Ready -> Overview(state, onOpen)
            }
        }
    }
}

@Composable
private fun Overview(state: HabitsUiState.Ready, onOpen: (String) -> Unit) {
    // Not kept when leaving the screen, so Archived is collapsed each time it opens (003 R15).
    var showArchived by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        if (state.saveFailed) SaveFailedBanner()
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            item(key = "hint") {
                Text(
                    // Also when every habit is archived: those are listed below (006, edge cases).
                    stringResource(if (state.rows.isEmpty()) R.string.habits_empty else R.string.habits_hint),
                    Modifier.padding(start = 8.dp, end = 8.dp, bottom = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // Pills in sections, creation order inside each; a section with no habits isn't shown (011 R18 to R20).
            val monthName = state.month.format(monthNameFormat)
            if (state.now.isNotEmpty()) {
                item(key = "now") { SectionHeading(stringResource(R.string.habits_section_now, monthName, state.now.size)) }
                item(key = "now-pills") { Pills(state.now, Section.Now, state.month, onOpen) }
            }
            if (state.earlier.isNotEmpty()) {
                item(key = "earlier") { SectionHeading(stringResource(R.string.habits_section_earlier, monthName, state.earlier.size)) }
                item(key = "earlier-pills") { Pills(state.earlier, Section.Earlier, state.month, onOpen) }
            }
            if (state.archived.isNotEmpty()) {
                item(key = "archived") {
                    ArchivedHeader(state.archived.size, showArchived) { showArchived = !showArchived }
                }
                if (showArchived) {
                    item(key = "archived-pills") { Pills(state.archived, Section.Archived, state.month, onOpen) }
                }
            }
        }
    }
}

/** Habits' sections, which replace the rows' subtitles (011 R20). */
private enum class Section { Now, Earlier, Archived }

@Composable
private fun SectionHeading(text: String) {
    Text(
        text,
        Modifier
            .fillMaxWidth()
            .heightIn(min = 32.dp)
            .wrapContentHeight(Alignment.CenterVertically)
            .padding(horizontal = 8.dp)
            .semantics { heading() },
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * A section's pills, flowing in rows and wrapping, 8 dp apart (011 R18). Each pill is 40 dp tall with 4 dp of touch
 * area above and below it, so rows are 8 dp apart and every target is 48 dp tall, at any font size (R22).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Pills(rows: List<HabitRow>, section: Section, current: YearMonth, onOpen: (String) -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row -> key(row.habit.id) { HabitPill(row, section, current, onOpen) } }
    }
}

/** A habit as a button: its name, then a chevron that says "opens"; pressed, it turns sage (011 R18, R19). */
@Composable
private fun HabitPill(row: HabitRow, section: Section, current: YearMonth, onOpen: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val monthName = current.format(monthNameFormat)
    val last = row.lastMonth.takeIf { section == Section.Earlier }
    // "Read, tracked in December", then TalkBack adds "Button" and the click label (R19). The name is read whole (R22).
    val sentence = when (section) {
        Section.Now -> stringResource(R.string.habits_pill_now_a11y, row.habit.name, monthName)
        Section.Earlier -> last?.let { stringResource(R.string.habits_pill_earlier_a11y, row.habit.name, monthLabel(it, current)) }
            ?: stringResource(R.string.habits_pill_not_now_a11y, row.habit.name, monthName)
        Section.Archived -> stringResource(R.string.habits_pill_archived_a11y, row.habit.name)
    }
    val shape = RoundedCornerShape(20.dp)
    Box(
        Modifier
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClickLabel = stringResource(R.string.habit_chart_open),
                onClick = { onOpen(row.habit.id) },
            )
            .semantics(mergeDescendants = true) { contentDescription = sentence }
            .padding(vertical = 4.dp),
    ) {
        Row(
            Modifier
                .heightIn(min = 40.dp)
                .clip(shape)
                .background(if (pressed) colors.primaryContainer else colors.surfaceContainerLowest)
                .border(1.dp, if (pressed) colors.primary else colors.outlineVariant, shape)
                .indication(interaction, ripple())
                .clearAndSetSemantics { }
                .padding(start = 16.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                row.habit.name,
                Modifier.weight(1f, fill = false).padding(vertical = 6.dp),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (last != null) {
                // "Meditate · Oct": the month it was last tracked (R20).
                Text(
                    stringResource(R.string.habits_pill_last, "", last.format(shortMonthNameFormat)),
                    fontSize = 13.sp,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Icon(
                painterResource(R.drawable.ic_chevron),
                contentDescription = null,
                Modifier.padding(start = 6.dp).size(16.dp),
                tint = colors.onSurfaceVariant,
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
