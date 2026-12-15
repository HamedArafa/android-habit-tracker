package com.example.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.habittracker.R
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The New habit sheet: only a name (003 R3). Offers to restore an archived habit of that name (R17). It
 * stays open, emptied, for the next habit (004 R2).
 */
@Composable
fun NewHabitSheet(names: List<Habit>, onCreate: (String) -> HabitError?, onRestore: (Habit) -> HabitError?, onDismiss: () -> Unit) =
    NameSheet(
        title = stringResource(R.string.new_habit),
        confirm = stringResource(R.string.create),
        names = names,
        onConfirm = onCreate,
        onDismiss = onDismiss,
        onRestore = onRestore,
        staysOpen = true,
    )

@Composable
fun RenameHabitSheet(habit: Habit, names: List<Habit>, onRename: (String) -> HabitError?, onDismiss: () -> Unit) =
    NameSheet(
        title = stringResource(R.string.rename_title),
        confirm = stringResource(R.string.save),
        names = names,
        onConfirm = onRename,
        onDismiss = onDismiss,
        initial = habit.name,
        hint = stringResource(R.string.rename_hint),
        renaming = habit,
    )

/** Only for older data, where a library habit can already have the archived habit's name (003 R17). */
@Composable
fun RestoreWithNameSheet(habit: Habit, names: List<Habit>, onRestore: (String) -> HabitError?, onDismiss: () -> Unit) =
    NameSheet(
        title = stringResource(R.string.restore_title),
        confirm = stringResource(R.string.restore),
        names = names.filter { it.id != habit.id },
        onConfirm = onRestore,
        onDismiss = onDismiss,
        initial = habit.name,
        hint = stringResource(R.string.rename_hint),
    )

/**
 * Length and duplicate problems show as you type; "blank" only after confirming. A taken name also
 * disables [confirm] (003 R3); the rules refuse it anyway. The sheet opens ready to type (004 R1).
 *
 * If it [staysOpen], confirming empties the field and says what was added (004 R2, R8).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NameSheet(
    title: String,
    confirm: String,
    names: List<Habit>,
    onConfirm: (String) -> HabitError?,
    onDismiss: () -> Unit,
    initial: String = "",
    hint: String? = null,
    renaming: Habit? = null,
    onRestore: ((Habit) -> HabitError?)? = null,
    staysOpen: Boolean = false,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    val resources = LocalContext.current.resources
    // The cursor starts after the current name (004 R1).
    var field by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
    }
    val text = field.text
    /** "<name> is in your library", until typing starts again (004 R8). */
    var added by rememberSaveable { mutableStateOf<String?>(null) }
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
            if (taken.archived) R.string.error_duplicate_archived else R.string.error_duplicate_in_library,
            taken.name,
        )
        problem != null -> problem.error.message()
        else -> rejected?.message()
    }

    fun readyForNext(message: String) {
        added = message
        field = TextFieldValue()
        triedToSave = false
    }

    fun save() {
        // Read again: the keyboard's Done key or a second tap can come before the next frame.
        val name = field.text
        if (accepted || (staysOpen && name.isBlank())) return
        if (HabitRules.nameProblem(names, name, renaming)?.existing != null) return
        triedToSave = true
        val error = onConfirm(name)
        rejected = error
        when {
            error != null -> Unit
            staysOpen -> readyForNext(resources.getString(R.string.created, name.trim()))
            else -> {
                accepted = true
                close()
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        val focus = remember { FocusRequester() }
        val keyboard = LocalSoftwareKeyboardController.current
        val window = LocalWindowInfo.current
        LaunchedEffect(Unit) {
            // The sheet is its own window, and the keyboard can't open before that window has the focus.
            snapshotFlow { window.isWindowFocused }.first { it }
            focus.requestFocus()
            keyboard?.show()
        }

        Column(
            Modifier
                .fillMaxWidth()
                // Outside the scrolling, so what is above the keyboard can be scrolled to the buttons.
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = field,
                onValueChange = {
                    if (it.text != field.text) {
                        rejected = null
                        if (it.text.isNotEmpty()) added = null
                    }
                    field = it
                },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text(stringResource(R.string.habit_name)) },
                placeholder = if (added != null) ({ Text(stringResource(R.string.next_habit)) }) else null,
                singleLine = true,
                isError = errorText != null,
                shape = RoundedCornerShape(12.dp),
                supportingText = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(errorText.orEmpty(), Modifier.weight(1f))
                        Text(stringResource(R.string.name_counter, text.trim().length, HabitRules.MAX_NAME_LENGTH))
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { save() }),
            )
            if (staysOpen) AddedLine(added)
            if (restorable != null && onRestore != null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background, RoundedCornerShape(14.dp))
                        .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(R.string.archived_match, restorable.name),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Button(onClick = {
                        // Read again, as in save(): a second tap must not restore twice.
                        if (field.text == text) {
                            rejected = onRestore(restorable)
                            if (rejected == null) readyForNext(resources.getString(R.string.restored, restorable.name))
                        }
                    }) {
                        Text(stringResource(R.string.restore), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (hint != null) {
                Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = ::close,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                ) { Text(stringResource(if (staysOpen) R.string.close else R.string.cancel)) }
                Button(
                    onClick = ::save,
                    enabled = taken == null && !(staysOpen && text.isBlank()),
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface,
                        contentColor = MaterialTheme.colorScheme.surface,
                    ),
                ) { Text(confirm) }
            }
        }
    }
}

/**
 * What was just added. Always there, also when empty, so the buttons don't move and a screen reader
 * announces the change without moving the focus (004 AC17).
 */
@Composable
private fun AddedLine(message: String?) {
    val color = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().heightIn(min = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (message != null) Icon(Icons.Default.Check, contentDescription = null, Modifier.size(18.dp), tint = color)
        Text(
            message.orEmpty(),
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

@Composable
private fun HabitError.message(): String = when (this) {
    HabitError.BlankName -> stringResource(R.string.error_blank_name)
    HabitError.NameTooLong -> stringResource(R.string.error_name_too_long, HabitRules.MAX_NAME_LENGTH)
    else -> stringResource(R.string.error_generic)
}
