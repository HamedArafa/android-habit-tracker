package com.example.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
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
import java.time.YearMonth

/** What confirming a [NameSheet] led to. */
private sealed interface SheetResult {
    data class Refused(val error: HabitError) : SheetResult
    data object Close : SheetResult
    /** Empties the field for the next habit and says what happened (004 R2, 005 R7). */
    data class Next(val message: String) : SheetResult
}

/**
 * The Create habit sheet: a name, and whether to track it in [month], the current one (005 R2). Offers to
 * restore an archived habit of that name (003 R17). It stays open, emptied, for the next habit (004 R2).
 */
@Composable
fun CreateHabitSheet(
    names: List<Habit>,
    month: YearMonth,
    onCreate: (name: String, track: Boolean) -> CreateResult,
    onRestore: (id: String, track: Boolean) -> CreateResult,
    onDismiss: () -> Unit,
) {
    val resources = LocalContext.current.resources
    // Ticked each time the sheet opens. While it stays open only the user changes it (005 R7).
    var track by rememberSaveable { mutableStateOf(true) }

    fun CreateResult.toSheet(notTracked: Int): SheetResult = when (this) {
        is CreateResult.Rejected -> SheetResult.Refused(error)
        is CreateResult.Created -> SheetResult.Next(
            if (trackedIn != null) resources.getString(R.string.sheet_tracked, habit.name, trackedIn.format(monthNameFormat))
            else resources.getString(notTracked, habit.name),
        )
    }

    NameSheet(
        title = stringResource(R.string.create_habit),
        confirm = stringResource(R.string.create),
        names = names,
        onConfirm = { onCreate(it, track).toSheet(R.string.sheet_created) },
        onDismiss = onDismiss,
        onRestore = { onRestore(it.id, track).toSheet(R.string.sheet_restored) },
        needsText = true,
    ) { button ->
        SideBySideOrStacked(
            { TrackCheckbox(stringResource(R.string.track_in_month, month.format(monthNameFormat)), track) { track = it } },
            button,
        )
    }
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

/** Only for older data, where a library habit can already have the archived habit's name (003 R17). */
@Composable
fun RestoreWithNameSheet(habit: Habit, names: List<Habit>, onRestore: (String) -> HabitError?, onDismiss: () -> Unit) =
    NameSheet(
        title = stringResource(R.string.restore_title),
        confirm = stringResource(R.string.restore),
        names = names.filter { it.id != habit.id },
        onConfirm = { onRestore(it).closeOrRefuse() },
        onDismiss = onDismiss,
        initial = habit.name,
        lastRow = { RenameHint(it) },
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
    onRestore: ((Habit) -> SheetResult)? = null,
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
    val restorable = taken?.takeIf { it.archived && onRestore != null }
    val errorText: String? = when {
        restorable != null -> null // the restore section says it
        taken != null -> stringResource(
            if (taken.archived) R.string.error_duplicate_archived else R.string.error_duplicate,
            taken.name,
        )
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
            if (restorable != null && onRestore != null) {
                RestoreSection(restorable) {
                    // Read again, as in save(): a second tap must not restore twice.
                    if (field.text == text) handle(onRestore(restorable))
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
private fun RestoreSection(habit: Habit, onRestore: () -> Unit) {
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
            stringResource(R.string.archived_match, habit.name),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onRestore, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 18.dp)) {
            Text(stringResource(R.string.restore), fontWeight = FontWeight.SemiBold)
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

/** The whole row can be tapped, not only the box. */
@Composable
private fun TrackCheckbox(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val box = RoundedCornerShape(6.dp)
    Row(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange)
            .heightIn(min = 48.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(22.dp).then(
                if (checked) Modifier.background(colors.primary, box) else Modifier.border(2.dp, colors.outline, box),
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Icon(Icons.Default.Check, contentDescription = null, Modifier.size(15.dp), tint = colors.onPrimary)
        }
        Text(label, fontSize = 15.sp, fontWeight = FontWeight.Medium)
    }
}

/**
 * [start] and [end] in one row if [start] fits beside [end] in about [startLines] lines. If not, because
 * of a long month name or a large font, [start] is above [end], both at full width, so no text is cut off
 * or squeezed into a narrow column.
 */
@Composable
private fun SideBySideOrStacked(start: @Composable () -> Unit, end: @Composable () -> Unit, startLines: Int = 1) {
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
