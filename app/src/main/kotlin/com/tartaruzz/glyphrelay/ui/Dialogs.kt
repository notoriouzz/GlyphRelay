package com.tartaruzz.glyphrelay.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.tartaruzz.glyphrelay.R
import com.tartaruzz.glyphrelay.domain.Group
import com.tartaruzz.glyphrelay.domain.GroupProblem
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.groupProblem

@Composable
internal fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** The phone could not open the rules, or could not save a change while they were [loaded]. */
@Composable
internal fun StoreFailedDialog(loaded: Boolean, onConfirm: () -> Unit) = AlertDialog(
    onDismissRequest = onConfirm,
    text = { Text(stringResource(if (loaded) R.string.save_failed else R.string.load_failed)) },
    confirmButton = { TextButton(onConfirm) { Text(stringResource(if (loaded) R.string.ok else R.string.try_again)) } },
)

@Composable
internal fun <T> ChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T?,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                for ((value, label) in options) ChoiceRow(label, value == selected) { onDismiss(); onSelect(value) }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun GroupChoiceDialog(
    title: String,
    library: Library,
    selected: String?,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) = ChoiceDialog(
    title,
    listOf<Pair<String?, String>>(null to stringResource(R.string.no_group)) +
        library.groups.sortedBy(Group::position).map { it.id to it.name },
    selected, onDismiss, onSelect,
)

@Composable
internal fun GroupNameDialog(library: Library, group: Group, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by remember { mutableStateOf(group.name) }
    val problem = library.groupProblem(name, group.id)
    val error = problem.takeIf { name.isNotEmpty() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (group.id.isEmpty()) R.string.add_group else R.string.rename_group)) },
        text = {
            OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true, isError = error != null,
                label = { Text(stringResource(R.string.group_name)) },
                supportingText = error?.let { { Text(stringResource(it.label)) } },
            )
        },
        confirmButton = {
            TextButton({ onDismiss(); onSave(name) }, enabled = problem == null) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private val GroupProblem.label: Int
    get() = when (this) {
        GroupProblem.EMPTY -> R.string.group_empty
        GroupProblem.TOO_LONG -> R.string.group_too_long
        GroupProblem.RESERVED -> R.string.group_reserved
        GroupProblem.DUPLICATE -> R.string.group_duplicate
    }
