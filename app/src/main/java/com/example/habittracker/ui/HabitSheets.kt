package com.example.habittracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.habittracker.R
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.DateTimeFormatter

internal val monthNameFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM")

/**
 * The New habit sheet (002 R2, R6, R12) and, with [renaming] set, the rename sheet (002 R10).
 *
 *  - Length and duplicate problems show inline as you type; "blank" only after Save. Save stays enabled.
 *  - A duplicate of a library habit that isn't tracked this month offers to track that one instead (AC4).
 *  - "Track in <month>" is on by default. [month] is read live, so a month rollover while the sheet is
 *    open applies to the new month; the rules use today's date at the moment of saving.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitNameSheet(
    month: YearMonth,
    library: List<Habit>,
    linkedNow: Set<String>,
    onDismiss: () -> Unit,
    onCreate: (name: String, track: Boolean) -> HabitError?,
    onTrackExisting: (id: String) -> HabitError?,
    renaming: Habit? = null,
    onRename: (id: String, name: String) -> HabitError? = { _, _ -> null },
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close() {
        scope.launch { sheetState.hide() }.invokeOnCompletion { onDismiss() }
    }

    var text by rememberSaveable { mutableStateOf(renaming?.name.orEmpty()) }
    var track by rememberSaveable { mutableStateOf(true) }
    var triedToSave by remember { mutableStateOf(false) }
    var rejected by remember { mutableStateOf<HabitError?>(null) }

    val monthName = month.format(monthNameFormat)
    val problem = HabitRules.nameProblem(library, text, ignoreId = renaming?.id)
        ?.takeUnless { it.error == HabitError.BlankName && !triedToSave }
    val duplicate = problem?.existing
    val errorText: String? = when {
        duplicate != null && duplicate.id in linkedNow ->
            stringResource(R.string.error_duplicate_tracked, duplicate.name, monthName)
        duplicate != null -> stringResource(R.string.error_duplicate_in_library, duplicate.name)
        problem != null -> problem.error.message()
        else -> rejected?.message()
    }

    fun save() {
        triedToSave = true
        val error = if (renaming != null) onRename(renaming.id, text) else onCreate(text, track)
        rejected = error
        if (error == null) close()
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                stringResource(if (renaming != null) R.string.rename_title else R.string.new_habit),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; rejected = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.habit_name)) },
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
                if (renaming == null && duplicate != null && duplicate.id !in linkedNow) {
                    FilledTonalButton(onClick = { if (onTrackExisting(duplicate.id) == null) close() }) {
                        Icon(Icons.Default.Add, contentDescription = null, Modifier.size(18.dp))
                        Text(
                            stringResource(R.string.track_existing_instead, duplicate.name, monthName),
                            Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
            if (renaming == null) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background, RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val label = stringResource(R.string.track_in_month, monthName)
                    Column(Modifier.weight(1f)) {
                        Text(label, style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(R.string.track_in_month_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = track,
                        onCheckedChange = { track = it },
                        modifier = Modifier.semantics { contentDescription = label },
                    )
                }
            } else {
                Text(
                    stringResource(R.string.rename_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(
                    onClick = ::close,
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = ::save,
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.onSurface,
                        contentColor = MaterialTheme.colorScheme.surface,
                    ),
                ) { Text(stringResource(R.string.save)) }
            }
        }
    }
}

/** Delete is the only destructive action, so it alone is confirmed, saying what is lost (002 R3, R17). */
@Composable
fun DeleteHabitDialog(row: HabitRow, month: YearMonth, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val monthName = month.format(monthNameFormat)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_title, row.habit.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    when {
                        !row.linked -> stringResource(R.string.delete_body_library)
                        row.checkmarksThisMonth == 0 -> stringResource(R.string.delete_body_linked_none, monthName)
                        else -> pluralStringResource(
                            R.plurals.delete_body_linked, row.checkmarksThisMonth, row.checkmarksThisMonth, monthName,
                        )
                    },
                )
                Text(stringResource(R.string.delete_history))
                if (row.linked) {
                    Text(
                        stringResource(R.string.delete_break_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.delete)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun HabitError.message(): String = when (this) {
    HabitError.BlankName -> stringResource(R.string.error_blank_name)
    HabitError.NameTooLong -> stringResource(R.string.error_name_too_long, HabitRules.MAX_NAME_LENGTH)
    else -> stringResource(R.string.error_generic)
}
