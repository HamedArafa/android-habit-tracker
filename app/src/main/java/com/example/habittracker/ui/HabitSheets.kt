package com.example.habittracker.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.habittracker.R
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** What confirming a [NameSheet] led to. */
private sealed interface SheetResult {
    data class Refused(val error: HabitError) : SheetResult
    data object Close : SheetResult
    /** Empties the field for the next habit and says what happened (004 R2, 005 R7). */
    data class Next(val message: String) : SheetResult
}

/**
 * The Create habit sheet, for the month in [state] (006 R16). Typing the name of a habit that the month
 * doesn't track offers to track that one (006 R13). It stays open, emptied, for the next habit (004 R2).
 */
@Composable
fun CreateHabitSheet(
    state: MonthHabitsUiState.Ready,
    onCreate: (name: String) -> CreateResult,
    onTrack: (id: String) -> CreateResult,
    onDismiss: () -> Unit,
) {
    val resources = LocalContext.current.resources
    val monthName = monthLabel(state.month, state.currentMonth)

    fun CreateResult.toSheet(): SheetResult = when (this) {
        is CreateResult.Rejected -> SheetResult.Refused(error)
        is CreateResult.Created ->
            SheetResult.Next(resources.getString(R.string.sheet_tracked, habit.name, monthLabel(trackedIn, state.currentMonth)))
    }

    NameSheet(
        title = stringResource(R.string.create_habit_for, monthName),
        confirm = stringResource(R.string.create),
        names = state.names,
        onConfirm = { onCreate(it).toSheet() },
        onDismiss = onDismiss,
        existing = ExistingHabits(monthName, state::tracks) { onTrack(it.id).toSheet() },
        needsText = true,
    ) { button -> Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) { button() } }
}

@Composable
fun RenameHabitSheet(habit: Habit, names: List<Habit>, onRename: (String) -> HabitError?, onDismiss: () -> Unit) =
    NameSheet(
        title = stringResource(R.string.rename_title),
        confirm = stringResource(R.string.save),
        names = names,
        onConfirm = { onRename(it).closeOrRefuse() },
        onDismiss = onDismiss,
        initial = habit.name,
        renaming = habit,
        lastRow = { RenameHint(it) },
    )

/**
 * Only for older data, which can have two habits with one name: the month already tracks the other one, so
 * [habit] first needs a name of its own (006, edge cases).
 */
@Composable
fun TrackWithNameSheet(habit: Habit, names: List<Habit>, onTrack: (String) -> HabitError?, onDismiss: () -> Unit) =
    NameSheet(
        title = stringResource(R.string.track_with_name_title),
        confirm = stringResource(R.string.track),
        names = names.filter { it.id != habit.id },
        onConfirm = { onTrack(it).closeOrRefuse() },
        onDismiss = onDismiss,
        initial = habit.name,
        lastRow = { RenameHint(it) },
    )

/** How the Create habit sheet deals with the name of a habit that exists (006 R13). */
private class ExistingHabits(
    val monthName: String,
    val isTracked: (id: String) -> Boolean,
    val onTrack: (Habit) -> SheetResult,
)

private fun HabitError?.closeOrRefuse(): SheetResult = if (this == null) SheetResult.Close else SheetResult.Refused(this)

/**
 * A compact sheet with four rows: the title, the name, a line for the error or the last message, and
 * [lastRow], which gets the [confirm] button (005 R4, R8). It opens ready to type (004 R1).
 *
 * Length and duplicate problems show as you type; "blank" only after confirming, or never if the sheet
 * [needsText], because then confirming is disabled. A taken name also disables it (003 R3); the rules
 * refuse it anyway.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NameSheet(
    title: String,
    confirm: String,
    names: List<Habit>,
    onConfirm: (String) -> SheetResult,
    onDismiss: () -> Unit,
    initial: String = "",
    renaming: Habit? = null,
    existing: ExistingHabits? = null,
    needsText: Boolean = false,
    lastRow: @Composable (button: @Composable () -> Unit) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    // The cursor starts after the current name (004 R1).
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
    }
    val text = field.text
    /** What happened to the last habit, until typing starts again (005 R7). */
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var triedToSave by remember { mutableStateOf(false) }
    var rejected by remember { mutableStateOf<HabitError?>(null) }
    // Once accepted the habit exists, so its own name must not flash as "taken" while the sheet closes.
    var accepted by remember { mutableStateOf(false) }

    val problem = HabitRules.nameProblem(names, text, renaming)
        ?.takeUnless { accepted || (it.error == HabitError.BlankName && !triedToSave) }
    val taken = problem?.existing
    val offered = taken?.takeIf { existing != null && !existing.isTracked(it.id) }
    val errorText: String? = when {
        offered != null -> null // the section that offers it says so
        taken != null && existing != null -> stringResource(R.string.error_already_tracked, taken.name, existing.monthName)
        taken != null -> stringResource(R.string.error_duplicate, taken.name)
        problem != null -> problem.error.message()
        else -> rejected?.message()
    }

    fun handle(result: SheetResult) {
        rejected = (result as? SheetResult.Refused)?.error
        when (result) {
            is SheetResult.Refused -> Unit
            is SheetResult.Next -> {
                message = result.message
                field = TextFieldValue()
                triedToSave = false
            }
            SheetResult.Close -> {
                accepted = true
                close()
            }
        }
    }

    fun save() {
        // Read again: the keyboard's Done key or a second tap can come before the next frame.
        val name = field.text
        if (accepted || (needsText && name.isBlank())) return
        if (HabitRules.nameProblem(names, name, renaming)?.existing != null) return
        triedToSave = true
        handle(onConfirm(name))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { SmallDragHandle() },
    ) {
        val focus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        val window = LocalWindowInfo.current
        LaunchedEffect(Unit) {
            // The sheet is its own window, and the keyboard can't open before that window has the focus.
            snapshotFlow { window.isWindowFocused }.first { it }
            focus.requestFocus()
            keyboard?.show()
        }

        // ModalBottomSheet itself stays above the keyboard and the navigation bar, so more padding for
        // those would be a gap (005 R4). With too little room, at a large font size, the rows scroll.
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
        ) {
            Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f).semantics { heading() }, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                // Its icon lines up with the end of the field.
                IconButton(::close, Modifier.offset(x = 12.dp)) {
                    Icon(
                        Icons.Default.Close,
                        stringResource(R.string.close),
                        Modifier.size(22.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedTextField(
                value = field,
                onValueChange = {
                    if (it.text != field.text) {
                        rejected = null
                        if (it.text.isNotEmpty()) message = null
                    }
                    field = it
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .semantics { if (errorText != null) error(errorText) },
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontSize = 17.sp),
                placeholder = {
                    // Screen readers get the label below instead, which is there with and without text.
                    Text(
                        stringResource(if (message != null) R.string.next_habit else R.string.habit_name),
                        Modifier.clearAndSetSemantics {},
                    )
                },
                suffix = { HiddenLabel(stringResource(R.string.habit_name)) },
                singleLine = true,
                isError = errorText != null,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { save() }),
            )
            StatusLine(errorText, message, count = text.trim().length)
            if (offered != null && existing != null) {
                TrackSection(offered, existing.monthName) {
                    // Read again, as in save(): a second tap must not track twice.
                    if (field.text == text) handle(existing.onTrack(offered))
                }
            }
            lastRow {
                Button(
                    onClick = ::save,
                    enabled = taken == null && !(needsText && text.isBlank()),
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 26.dp),
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                ) { Text(confirm, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

/**
 * Names the field for screen readers and draws nothing. It is inside the field, as Material's own label
 * is: a description on the field itself could be read instead of what was typed. It isn't empty in size,
 * because then it would be left out for screen readers too.
 */
@Composable
private fun HiddenLabel(label: String) = Box(Modifier.size(1.dp).semantics { contentDescription = label })

/** Material's own handle takes 48dp, too much for this sheet (005 R4). */
@Composable
private fun SmallDragHandle() {
    Box(
        Modifier
            .padding(top = 8.dp)
            .size(width = 32.dp, height = 4.dp)
            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), RoundedCornerShape(2.dp)),
    )
}

/**
 * The error, or else what happened to the last habit, and the character count. The text is always there,
 * also when empty, so the rows don't move and a screen reader announces it without moving the focus.
 */
@Composable
private fun StatusLine(error: String?, message: String?, count: Int) {
    val color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp).heightIn(min = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (error == null && message != null) {
            Icon(Icons.Default.Check, contentDescription = null, Modifier.size(18.dp), tint = color)
        }
        Text(
            error ?: message.orEmpty(),
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
        Text(
            stringResource(R.string.name_counter, count, HabitRules.MAX_NAME_LENGTH),
            fontSize = 13.sp,
            lineHeight = 20.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TrackSection(habit: Habit, monthName: String, onTrack: () -> Unit) {
    Row(
        Modifier
            .padding(top = 2.dp, bottom = 8.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            stringResource(R.string.existing_match, habit.name, monthName),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onTrack, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 18.dp)) {
            Text(stringResource(R.string.track), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun RenameHint(button: @Composable () -> Unit) = SideBySideOrStacked(
    {
        Text(
            stringResource(R.string.rename_hint),
            Modifier.padding(vertical = 6.dp),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    },
    button,
    startLines = 2,
)

/**
 * [start] and [end] in one row if [start] fits beside [end] in about [startLines] lines. If not, because
 * of a large font, [start] is above [end], both at full width, so no text is cut off or squeezed into a
 * narrow column.
 */
@Composable
private fun SideBySideOrStacked(start: @Composable () -> Unit, end: @Composable () -> Unit, startLines: Int) {
    Layout(listOf(start, end)) { (startContent, endContent), constraints ->
        val first = startContent.single()
        val second = endContent.single()
        val width = constraints.maxWidth
        val gap = 12.dp.roundToPx()
        val room = width - gap - second.maxIntrinsicWidth(Constraints.Infinity)
        if (first.maxIntrinsicWidth(Constraints.Infinity) <= room * startLines) {
            val button = second.measure(Constraints())
            val rest = first.measure(Constraints.fixedWidth(width - gap - button.width))
            val height = maxOf(button.height, rest.height)
            layout(width, height) {
                rest.placeRelative(0, (height - rest.height) / 2)
                button.placeRelative(width - button.width, (height - button.height) / 2)
            }
        } else {
            val rest = first.measure(Constraints.fixedWidth(width))
            val button = second.measure(Constraints.fixedWidth(width))
            layout(width, rest.height + button.height) {
                rest.placeRelative(0, 0)
                button.placeRelative(0, rest.height)
            }
        }
    }
}

@Composable
private fun HabitError.message(): String = when (this) {
    HabitError.BlankName -> stringResource(R.string.error_blank_name)
    HabitError.NameTooLong -> stringResource(R.string.error_name_too_long, HabitRules.MAX_NAME_LENGTH)
    else -> stringResource(R.string.error_generic)
}
