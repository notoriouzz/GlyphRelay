package com.tartaruzz.glyphrelay.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.R
import com.tartaruzz.glyphrelay.data.ExportFormat
import com.tartaruzz.glyphrelay.data.FileTransfer
import com.tartaruzz.glyphrelay.data.ImportMode
import com.tartaruzz.glyphrelay.data.TransferResult
import com.tartaruzz.glyphrelay.data.TransferState
import com.tartaruzz.glyphrelay.domain.Group
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.Merge
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.TransferFile

private const val MIN_PASSWORD = 8

/** Scrollable dialog with one main action, so long texts and large fonts always fit. */
@Composable
private fun ActionDialog(
    title: String,
    confirm: String,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { content() }
    },
    confirmButton = { TextButton(onConfirm, enabled = enabled) { Text(confirm) } },
    dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
)

@Composable
private fun PasswordField(state: TextFieldState, label: Int, error: Int?) = OutlinedSecureTextField(
    state, isError = error != null,
    label = { Text(stringResource(label)) },
    supportingText = error?.let { { Text(stringResource(it)) } },
)

@Composable
internal fun BackupDialog(onDismiss: () -> Unit, onBackup: (password: String) -> Unit) {
    // Not saveable on purpose: Android would write the password into the saved state.
    val passwordState = remember { TextFieldState() }
    val repeatedState = remember { TextFieldState() }
    val password = passwordState.text.toString()
    val repeated = repeatedState.text.toString()
    val short = password.isNotEmpty() && password.length < MIN_PASSWORD
    ActionDialog(
        stringResource(R.string.make_backup), stringResource(R.string.save), !short && password == repeated, onDismiss,
        onConfirm = { onDismiss(); onBackup(password) },
    ) {
        Text(stringResource(R.string.backup_text))
        PasswordField(passwordState, R.string.password_optional, R.string.password_short.takeIf { short })
        if (password.isEmpty()) {
            Text(stringResource(R.string.export_warning))
        } else {
            PasswordField(
                repeatedState, R.string.password_repeat,
                R.string.password_differs.takeIf { repeated.isNotEmpty() && repeated != password },
            )
            Text(stringResource(R.string.password_warning))
        }
    }
}

/** With an empty [selection] the user picks everything or one group. */
@Composable
internal fun ExportDialog(
    library: Library,
    selection: Set<String>,
    onDismiss: () -> Unit,
    onExport: (ids: Set<String>?, format: ExportFormat) -> Unit,
) {
    var format by remember { mutableStateOf(ExportFormat.JSON) }
    var group by remember { mutableStateOf<String?>(null) }
    ActionDialog(
        stringResource(R.string.export_rules), stringResource(R.string.export), true, onDismiss,
        onConfirm = {
            onDismiss()
            val ids = selection.ifEmpty {
                group?.let { id -> library.rules.filter { it.groupId == id }.mapTo(HashSet(), Rule::id) }
            }
            onExport(ids, format)
        },
    ) {
        if (selection.isNotEmpty()) {
            Text(pluralStringResource(R.plurals.rule_count, selection.size, selection.size))
        } else if (library.groups.isNotEmpty()) {
            Column(Modifier.selectableGroup()) {
                ChoiceRow(stringResource(R.string.all_rules), group == null) { group = null }
                for (item in library.groups.sortedBy(Group::position)) {
                    ChoiceRow(item.name, group == item.id) { group = item.id }
                }
            }
        }
        SectionTitle(stringResource(R.string.file_type))
        Column(Modifier.selectableGroup()) {
            ChoiceRow(stringResource(R.string.format_json), format == ExportFormat.JSON) { format = ExportFormat.JSON }
            ChoiceRow(stringResource(R.string.format_csv), format == ExportFormat.CSV) { format = ExportFormat.CSV }
            ChoiceRow(stringResource(R.string.format_txt), format == ExportFormat.TXT) { format = ExportFormat.TXT }
        }
        Text(stringResource(R.string.export_warning))
    }
}

@Composable
internal fun DeleteAllDialog(onDismiss: () -> Unit, onDelete: () -> Unit) {
    var sure by remember { mutableStateOf(false) }
    ActionDialog(stringResource(R.string.delete_all), stringResource(R.string.delete), sure, onDismiss, onDelete) {
        Text(stringResource(R.string.delete_all_text))
        ToggleRow(stringResource(R.string.delete_all_sure), sure, checkbox = true) { sure = it }
    }
}

/** Everything that follows after the user has picked a file. */
@Composable
internal fun TransferDialogs(transfer: FileTransfer, state: TransferState, library: Library) {
    when (state) {
        TransferState.Idle, is TransferState.Save -> Unit
        TransferState.Working -> AlertDialog({}, {}, text = { Text(stringResource(R.string.working)) })
        is TransferState.AskPassword -> {
            val passwordState = remember(state) { TextFieldState() }
            val password = passwordState.text.toString()
            ActionDialog(
                stringResource(R.string.password_title), stringResource(R.string.open), password.isNotEmpty(),
                transfer::close, { transfer.unlock(state.bytes, password) },
            ) {
                PasswordField(
                    passwordState, R.string.password,
                    R.string.password_wrong.takeIf { state.wrong && password.isEmpty() },
                )
            }
        }
        is TransferState.Preview -> ImportDialog(transfer, state.file, library)
        is TransferState.Done -> AlertDialog(
            onDismissRequest = transfer::close,
            confirmButton = { TextButton(transfer::close) { Text(stringResource(R.string.ok)) } },
            text = {
                Text(
                    if (state.line != null) stringResource(R.string.bad_file_line, state.line)
                    else stringResource(state.result.label),
                )
            },
        )
    }
}

@Composable
private fun ImportDialog(transfer: FileTransfer, file: TransferFile, library: Library) {
    var mode by remember(file) { mutableStateOf(ImportMode.SKIP) }
    var confirming by remember(file) { mutableStateOf(false) }
    val result by produceState<Merge?>(null, file, mode, library) { value = transfer.preview(file, mode) }
    if (confirming) {
        ConfirmDialog(
            stringResource(R.string.restore_title),
            pluralStringResource(R.plurals.restore_text, library.rules.size, library.rules.size),
            stringResource(R.string.restore), onDismiss = { confirming = false },
        ) { transfer.import(file, mode) }
        return
    }
    val merge = result
    ActionDialog(
        stringResource(if (file.settings == null) R.string.import_title else R.string.import_backup_title),
        stringResource(if (mode == ImportMode.RESTORE) R.string.restore else R.string.import_action),
        enabled = merge != null && (merge.added + merge.replaced > 0 || mode == ImportMode.RESTORE),
        onDismiss = transfer::close,
        onConfirm = { if (mode == ImportMode.RESTORE) confirming = true else transfer.import(file, mode) },
    ) {
        Text(pluralStringResource(R.plurals.file_rules, file.rules.size, file.rules.size))
        Column(Modifier.selectableGroup()) {
            ChoiceRow(stringResource(R.string.import_skip), mode == ImportMode.SKIP) { mode = ImportMode.SKIP }
            ChoiceRow(stringResource(R.string.import_replace), mode == ImportMode.REPLACE) { mode = ImportMode.REPLACE }
            if (file.settings != null) {
                ChoiceRow(stringResource(R.string.import_restore), mode == ImportMode.RESTORE) { mode = ImportMode.RESTORE }
            }
        }
        if (merge != null) {
            Text(
                listOf(
                    R.string.count_added to merge.added, R.string.count_replaced to merge.replaced,
                    R.string.count_skipped to merge.skipped, R.string.count_invalid to merge.invalid,
                ).filter { (label, count) -> count > 0 || label == R.string.count_added }
                    .map { (label, count) -> stringResource(label, count) }.joinToString("\n"),
            )
        }
    }
}

private val TransferResult.label: Int
    get() = when (this) {
        TransferResult.EXPORTED -> R.string.exported
        TransferResult.EXPORT_FAILED -> R.string.export_failed
        TransferResult.IMPORTED -> R.string.imported
        TransferResult.IMPORT_FAILED -> R.string.import_failed
        TransferResult.UNREADABLE -> R.string.unreadable
        TransferResult.BAD_FILE -> R.string.bad_file
        TransferResult.NEWER_FILE -> R.string.newer_file
        TransferResult.TOO_LARGE -> R.string.too_large
    }
