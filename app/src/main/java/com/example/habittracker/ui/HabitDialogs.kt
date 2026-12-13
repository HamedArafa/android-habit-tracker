package com.example.habittracker.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.example.habittracker.R
import com.example.habittracker.domain.Habit
import com.example.habittracker.domain.HabitError
import com.example.habittracker.domain.HabitRules

@Composable
private fun HabitError.message(): String = when (this) {
    HabitError.BlankName -> stringResource(R.string.error_blank_name)
    HabitError.NameTooLong -> stringResource(R.string.error_name_too_long, HabitRules.MAX_NAME_LENGTH)
    HabitError.DuplicateName -> stringResource(R.string.error_duplicate_name)
    else -> stringResource(R.string.error_generic)
}

/** Dialog listing this month's habits with add / rename / remove. */
@Composable
fun ManageHabitsDialog(
    habits: List<Habit>,
    onAdd: (String) -> HabitError?,
    onRename: (id: String, name: String) -> HabitError?,
    onRemove: (id: String) -> Unit,
    onClose: () -> Unit,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    // Only the id is kept so a rename/remove always acts on the live habit, never a stale copy.
    var renamingId by rememberSaveable { mutableStateOf<String?>(null) }
    var removingId by rememberSaveable { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(stringResource(R.string.habits_this_month)) },
        text = {
            Column {
                Text(
                    stringResource(R.string.habits_hint),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                LazyColumn(Modifier.weight(1f, fill = false)) {
                    items(habits, key = { it.id }) { habit ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(habit.name, Modifier.weight(1f))
                            IconButton(onClick = { renamingId = habit.id }) {
                                Icon(Icons.Default.Edit, stringResource(R.string.rename_habit))
                            }
                            IconButton(onClick = { removingId = habit.id }) {
                                Icon(Icons.Default.Delete, stringResource(R.string.remove_habit))
                            }
                        }
                    }
                }
                TextButton(onClick = { adding = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(stringResource(R.string.add_habit), Modifier.padding(start = 8.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.close)) } },
    )

    if (adding) {
        HabitNameDialog(
            title = stringResource(R.string.add_habit),
            initial = "",
            onConfirm = onAdd,
            onDismiss = { adding = false },
        )
    }
    habits.firstOrNull { it.id == renamingId }?.let { habit ->
        HabitNameDialog(
            title = stringResource(R.string.rename_habit),
            initial = habit.name,
            onConfirm = { onRename(habit.id, it) },
            onDismiss = { renamingId = null },
        )
    }
    habits.firstOrNull { it.id == removingId }?.let { habit ->
        AlertDialog(
            onDismissRequest = { removingId = null },
            title = { Text(stringResource(R.string.remove_title, habit.name)) },
            text = { Text(stringResource(R.string.remove_message)) },
            confirmButton = {
                TextButton(onClick = { onRemove(habit.id); removingId = null }) {
                    Text(stringResource(R.string.remove))
                }
            },
            dismissButton = { TextButton(onClick = { removingId = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Name entry shared by "add" and "rename". Stays open and shows the reason if the name is rejected. */
@Composable
fun HabitNameDialog(
    title: String,
    initial: String,
    onConfirm: (String) -> HabitError?,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    var error by remember { mutableStateOf<HabitError?>(null) }

    fun submit() {
        error = onConfirm(text)
        if (error == null) onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; error = null },
                label = { Text(stringResource(R.string.habit_name)) },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it.message()) } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
        },
        confirmButton = { TextButton(onClick = ::submit) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
