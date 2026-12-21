package com.example.habittracker.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.habittracker.R
import com.example.habittracker.domain.Goal
import com.example.habittracker.domain.GoalChoice
import com.example.habittracker.domain.GoalTarget
import com.example.habittracker.domain.Goals
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.RemovedGoal
import java.time.YearMonth
import kotlinx.coroutines.launch

/** Saves [GoalDraft] in a bundle, so the editor keeps what was typed when the screen turns. */
private val GoalDraftSaver = androidx.compose.runtime.saveable.listSaver<GoalDraft, String>(
    save = { listOf(it.kind.name, it.words, it.hours, it.minutes) },
    restore = { GoalDraft(GoalKind.valueOf(it[0]), it[1], it[2], it[3]) },
)

@Composable
internal fun rememberGoalDraft(initial: GoalDraft = GoalDraft()) =
    rememberSaveable(stateSaver = GoalDraftSaver) { mutableStateOf(initial) }

/** A goal error in words (012 R32). */
@Composable
internal fun goalErrorText(error: HabitError?, habit: Habit?, draft: GoalDraft): String? = when (error) {
    null -> null
    HabitError.GoalEmpty -> stringResource(R.string.goal_error_empty)
    HabitError.GoalTime -> stringResource(R.string.goal_error_time)
    HabitError.DuplicateGoal -> stringResource(R.string.goal_error_duplicate, habit?.name.orEmpty(), draft.target.written)
    else -> stringResource(R.string.error_generic)
}

/**
 * The goal editor (012 R31): "Value | Time" (014 R10), then one field for the value, or Hours and Minutes with how the
 * time will be written. Switching keeps what was typed in each. [error] shows under the fields in terracotta (R32);
 * nothing is red before something is typed (014 R9). Choosing Time puts the cursor in Hours (R23).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalEditor(draft: GoalDraft, onChange: (GoalDraft) -> Unit, error: String?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val hoursFocus = remember { FocusRequester() }
    var focusHours by remember { mutableStateOf(false) }
    LaunchedEffect(focusHours, draft.kind) {
        if (focusHours && draft.kind == GoalKind.Time) {
            hoursFocus.requestFocus()
            focusHours = false
        }
    }
    // Out of range, only the field that makes it so is red (R24); any other error marks both.
    val outOfRange = draft.fieldOutOfRange
    fun timeError(field: TimeField) = error != null && (outOfRange == null || outOfRange == field)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val options = listOf(GoalKind.Words to R.string.goal_words, GoalKind.Time to R.string.goal_time)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, (kind, label) ->
                SegmentedButton(
                    selected = draft.kind == kind,
                    onClick = {
                        if (kind == GoalKind.Time && draft.kind != kind) focusHours = true
                        onChange(draft.copy(kind = kind))
                    },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size, RoundedCornerShape(20.dp)),
                    modifier = Modifier.heightIn(min = 40.dp),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = colors.primaryContainer,
                        activeContentColor = colors.onSurface,
                        inactiveContainerColor = Color.Transparent,
                        inactiveContentColor = colors.onSurfaceVariant,
                    ),
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    // Named: a trailing lambda would be the icon of the segment not chosen.
                    icon = {
                        SegmentedButtonDefaults.Icon(
                            active = draft.kind == kind,
                            activeContent = { Icon(Icons.Default.Check, null, Modifier.size(18.dp), tint = colors.primary) },
                        )
                    },
                ) { Text(stringResource(label), fontSize = 14.sp, fontWeight = if (draft.kind == kind) FontWeight.SemiBold else FontWeight.Medium) }
            }
        }
        when (draft.kind) {
            GoalKind.Words -> OutlinedTextField(
                value = draft.words,
                onValueChange = { onChange(draft.withWords(it)) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                label = { Text(stringResource(R.string.goal_field)) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                singleLine = true,
                isError = error != null,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, keyboardType = KeyboardType.Text),
                supportingText = {
                    Row(Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.goal_words_helper), Modifier.weight(1f))
                        Text(stringResource(R.string.name_counter, draft.words.trim().length, Goals.MAX_WORDS))
                    }
                },
            )
            GoalKind.Time -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = draft.hours,
                        onValueChange = { onChange(draft.withHours(it)) },
                        modifier = Modifier.weight(1f).focusRequester(hoursFocus),
                        label = { Text(stringResource(R.string.goal_hours)) },
                        singleLine = true,
                        isError = timeError(TimeField.Hours),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    OutlinedTextField(
                        value = draft.minutes,
                        onValueChange = { onChange(draft.withMinutes(it)) },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.goal_minutes)) },
                        singleLine = true,
                        isError = timeError(TimeField.Minutes),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                // "From 1 minute to 24 hours." until a time is typed, then how it is written (R23); over 24 hours the
                // error says it instead (R24).
                when {
                    draft.totalMinutes in 1..Goals.MAX_MINUTES -> Text(
                        bold(stringResource(R.string.goal_written, draft.target.written), draft.target.written),
                        fontSize = 14.sp,
                        color = colors.onSurfaceVariant,
                    )
                    error == null -> Text(stringResource(R.string.goal_time_range), fontSize = 14.sp, color = colors.onSurfaceVariant)
                }
            }
        }
        if (error != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (outOfRange != null) Icon(Icons.Default.Warning, contentDescription = null, Modifier.size(16.dp), tint = colors.error)
                Text(
                    error,
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.error,
                )
            }
        }
    }
}

/** [text] with [part] in bold, where it is. */
internal fun bold(text: String, part: String): AnnotatedString = buildAnnotatedString {
    val at = if (part.isEmpty()) -1 else text.indexOf(part)
    if (at < 0) return@buildAnnotatedString append(text)
    append(text.substring(0, at))
    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(part) }
    append(text.substring(at + part.length))
}

/** The sage box with an emerald info icon that says what will happen (012 R33, R36). */
@Composable
internal fun SageNote(text: AnnotatedString, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.primaryContainer, RoundedCornerShape(12.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(Icons.Default.Info, contentDescription = null, Modifier.size(20.dp), tint = colors.primary)
        Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = colors.onSurface)
    }
}

/** The emerald, full-width, 48 dp button of the goal sheet and the join page (012 R34). */
@Composable
internal fun GoalButton(text: String, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp),
        colors = ButtonDefaults.buttonColors(
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}

/** A radio row, 56 dp at least: [title] in 16 sp, [subtitle] in 13 sp moss (012 R29). */
@Composable
internal fun RadioRow(
    selected: Boolean,
    title: String,
    subtitle: String?,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    titleWeight: FontWeight = FontWeight.SemiBold,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, Modifier.padding(horizontal = 12.dp))
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = titleWeight)
            subtitle?.let { Text(it, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        trailing?.invoke()
    }
}

/** Where a goal is used, under it on the sheet (012 R29). */
@Composable
private fun GoalOption.usedText(isMonthsGoal: Boolean, month: YearMonth, current: YearMonth): String = when {
    // "December's goal · used Sep to Dec": the first and the last month it was used.
    isMonthsGoal -> stringResource(
        R.string.goal_used_here,
        month.format(monthNameFormat),
        if (months.size > 1) stringResource(R.string.month_run_a11y, months.first().format(shortMonthNameFormat), months.last().format(shortMonthNameFormat))
        else (months.firstOrNull() ?: month).format(shortMonthNameFormat),
    )
    lastUsed != null -> stringResource(R.string.goal_last_used, monthLabel(lastUsed!!, current))
    else -> stringResource(R.string.goal_not_used)
}

/** What the goal sheet is showing: the list, a new goal, or a goal being edited. */
private sealed interface GoalSheetPage {
    data object List : GoalSheetPage
    data object New : GoalSheetPage
    data class Edit(val goal: Goal) : GoalSheetPage
}

/**
 * The goal sheet for [habit] in [month] (012 R28 to R34): its earlier goals, "No goal" and "+ New goal", the line
 * that says all the month's ticks count at the new goal, and "Set goal". Each earlier goal has Edit and Remove.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalSheet(
    habit: Habit,
    month: YearMonth,
    current: YearMonth,
    monthGoal: Goal?,
    options: List<GoalOption>,
    ticks: Int,
    onSet: (GoalChoice) -> HabitError?,
    onSetNew: (GoalTarget) -> HabitError?,
    onEdit: (goalId: String, GoalTarget) -> HabitError?,
    onRemove: (goalId: String) -> RemovedGoal?,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }
    val colors = MaterialTheme.colorScheme
    val monthName = month.format(monthNameFormat)
    var page by remember { mutableStateOf<GoalSheetPage>(GoalSheetPage.List) }
    // The month's goal starts chosen; null is "No goal".
    var chosen by rememberSaveable { mutableStateOf(monthGoal?.id) }
    var draft by rememberGoalDraft()
    var tried by remember { mutableStateOf(false) }
    var rejected by remember { mutableStateOf<HabitError?>(null) }
    var saved by remember { mutableStateOf(false) }

    fun back() {
        if (page == GoalSheetPage.List) close() else {
            page = GoalSheetPage.List
            tried = false
            rejected = null
        }
    }

    // Back closes the editor first, then the sheet (R29).
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = page == GoalSheetPage.List),
    ) {
        androidx.activity.compose.BackHandler(enabled = page != GoalSheetPage.List) { back() }
        Column(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 16.dp)) {
            // The list or the editor scrolls; the button stays at the bottom (R34).
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    val title = when (val p = page) {
                        GoalSheetPage.List -> stringResource(R.string.goal_sheet_title, habit.name, monthName)
                        GoalSheetPage.New -> stringResource(R.string.new_goal_for, habit.name)
                        is GoalSheetPage.Edit -> stringResource(R.string.edit_goal)
                    }
                    Text(title, Modifier.weight(1f).semantics { heading() }, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    IconButton(::back, Modifier.offset(x = 12.dp)) {
                        Icon(Icons.Default.Close, stringResource(R.string.close), Modifier.size(22.dp), tint = colors.onSurfaceVariant)
                    }
                }
                when (val p = page) {
                    GoalSheetPage.List -> {
                        Text(stringResource(R.string.goal_sheet_hint, habit.name, monthName), fontSize = 14.sp, color = colors.onSurfaceVariant)
                        if (options.isNotEmpty()) {
                            Text(
                                stringResource(R.string.earlier_goals),
                                Modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() },
                                fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant,
                            )
                        }
                        options.forEach { option ->
                            RadioRow(
                                selected = chosen == option.goal.id,
                                title = option.goal.written,
                                subtitle = option.usedText(option.goal.id == monthGoal?.id, month, current),
                                onSelect = { chosen = option.goal.id },
                                trailing = {
                                    GoalMenu(
                                        option,
                                        onEdit = {
                                            draft = GoalDraft.of(option.goal)
                                            page = GoalSheetPage.Edit(option.goal)
                                        },
                                        onRemove = {
                                            if (onRemove(option.goal.id) != null && chosen == option.goal.id) chosen = monthGoal?.id
                                        },
                                    )
                                },
                            )
                        }
                        RadioRow(
                            selected = chosen == null,
                            title = stringResource(R.string.no_goal),
                            subtitle = stringResource(R.string.no_goal_hint),
                            onSelect = { chosen = null },
                            titleWeight = FontWeight.Medium,
                        )
                        TextButton(
                            onClick = { draft = GoalDraft(); page = GoalSheetPage.New },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, Modifier.size(20.dp))
                            Text(" " + stringResource(R.string.new_goal), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    GoalSheetPage.New, is GoalSheetPage.Edit -> {
                        val editing = (p as? GoalSheetPage.Edit)?.goal?.id
                        if (p is GoalSheetPage.Edit) {
                            Text(stringResource(R.string.edit_goal_hint), Modifier.padding(bottom = 12.dp), fontSize = 14.sp, color = colors.onSurfaceVariant)
                        }
                        val error = rejected ?: draft.error(habit, editing, tried)
                        GoalEditor(draft, { draft = it; rejected = null }, goalErrorText(error, habit, draft), Modifier.padding(top = 4.dp))
                    }
                }
            }

            // R33: before saving, what happens to the month's ticks.
            val choosingNew = page == GoalSheetPage.New
            val newGoalWritten = draft.target.written
            val showLine = page !is GoalSheetPage.Edit &&
                showsWholeMonthLine(ticks, monthGoal?.id, if (choosingNew) null else chosen, choosingNew) &&
                (!choosingNew || draft.canSave(habit))
            if (showLine) {
                val goalText = if (choosingNew) newGoalWritten else options.firstOrNull { it.goal.id == chosen }?.goal?.written
                // "4 rubʿ counts for all of December, days already ticked too." (014 R11, R22)
                val line = if (goalText == null) {
                    stringResource(R.string.goal_whole_month_none, monthName)
                } else {
                    stringResource(R.string.goal_whole_month, monthName, goalText)
                }
                SageNote(bold(line, goalText.orEmpty()), Modifier.padding(top = 12.dp))
            }

            val (label, enabled) = when (val p = page) {
                GoalSheetPage.List -> stringResource(R.string.set_goal) to (chosen != monthGoal?.id)
                // Off while nothing is given, as when something is wrong (014 R9).
                GoalSheetPage.New -> stringResource(R.string.set_goal) to draft.canSave(habit)
                is GoalSheetPage.Edit -> stringResource(R.string.save) to draft.canSave(habit, p.goal.id)
            }
            GoalButton(label, enabled && !saved, modifier = Modifier.padding(top = 12.dp), onClick = {
                // One tap saves once (001 R18); no snackbar, the row shows the change (R34).
                val result = when (val p = page) {
                    GoalSheetPage.List -> onSet(chosen?.let { GoalChoice.Existing(it) } ?: GoalChoice.None)
                    GoalSheetPage.New -> {
                        tried = true
                        if (draft.error(habit, tried = true) != null) return@GoalButton
                        onSetNew(draft.target)
                    }
                    is GoalSheetPage.Edit -> {
                        tried = true
                        if (draft.error(habit, p.goal.id, tried = true) != null) return@GoalButton
                        onEdit(p.goal.id, draft.target).also { if (it == null) { page = GoalSheetPage.List; tried = false } }
                        return@GoalButton
                    }
                }
                rejected = result
                if (result == null) {
                    saved = true
                    close()
                }
            })
        }
    }
}

/** An earlier goal's ⋯: Edit, and Remove for a goal no month uses (012 R30). */
@Composable
private fun GoalMenu(option: GoalOption, onEdit: () -> Unit, onRemove: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, Modifier.width(44.dp).heightIn(min = 48.dp)) {
            Icon(Icons.Default.MoreVert, stringResource(R.string.goal_actions, option.goal.written), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.edit), fontSize = 15.sp) }, onClick = { open = false; onEdit() })
            DropdownMenuItem(
                text = {
                    Column {
                        Text(stringResource(R.string.remove), fontSize = 15.sp)
                        if (option.inUse) {
                            Text(pluralStringResource(R.plurals.goal_used_in, option.months.size, option.months.size), fontSize = 12.sp)
                        }
                    }
                },
                onClick = { open = false; onRemove() },
                enabled = !option.inUse,
            )
        }
    }
}

/**
 * Under the name on the Create sheet (012 R35): "Add a goal (optional)", which opens the editor under "Goal ·
 * optional" with "Remove" to close it again.
 */
@Composable
internal fun OptionalGoal(open: Boolean, onOpen: (Boolean) -> Unit, draft: GoalDraft, onChange: (GoalDraft) -> Unit, error: String?) {
    val colors = MaterialTheme.colorScheme
    if (!open) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { onOpen(true) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(painterResource(R.drawable.ic_target), contentDescription = null, Modifier.size(20.dp), tint = colors.primary)
            Text(stringResource(R.string.add_goal), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.primary)
            Text(stringResource(R.string.optional), fontSize = 15.sp, color = colors.onSurfaceVariant)
        }
        return
    }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.goal_optional_heading), Modifier.weight(1f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
            TextButton(onClick = { onOpen(false) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(stringResource(R.string.remove)) }
        }
        GoalEditor(draft, onChange, error)
    }
}
