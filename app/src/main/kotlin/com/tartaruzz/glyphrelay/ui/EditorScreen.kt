package com.tartaruzz.glyphrelay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.R
import com.tartaruzz.glyphrelay.data.LibraryStore
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.RuleProblem
import com.tartaruzz.glyphrelay.domain.conflictFor
import com.tartaruzz.glyphrelay.domain.save
import com.tartaruzz.glyphrelay.domain.toSingleLine
import java.util.UUID
import kotlinx.coroutines.launch

/** [source] is the rule to edit or copy. A copy gets its own identity, so it must pass the conflict check itself. */
@Composable
internal fun EditorScreen(store: LibraryStore, library: Library, source: Rule?, duplicate: Boolean, onClose: () -> Unit) {
    val isNew = source == null || duplicate
    val id = rememberSaveable { if (isNew) UUID.randomUUID().toString() else source.id }
    val start = (source ?: Rule("", "")).copy(id = id)
    var trigger by rememberSaveable { mutableStateOf(start.trigger) }
    var replacement by rememberSaveable { mutableStateOf(start.replacement) }
    var groupId by rememberSaveable { mutableStateOf(start.groupId) }
    var keepSpace by rememberSaveable { mutableStateOf(start.keepSpace) }
    var caseSensitive by rememberSaveable { mutableStateOf(start.caseSensitive) }
    var enabled by rememberSaveable { mutableStateOf(start.enabled) }
    var limited by rememberSaveable { mutableStateOf(start.apps != null) }
    var apps by rememberSaveable { mutableStateOf(ArrayList(start.apps.orEmpty())) }
    var note by rememberSaveable { mutableStateOf(start.note) }
    var pickingApps by rememberSaveable { mutableStateOf(false) }
    var pickingGroup by rememberSaveable { mutableStateOf(false) }
    var discarding by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val draft = start.copy(
        trigger = trigger, replacement = replacement, groupId = groupId, keepSpace = keepSpace,
        caseSensitive = caseSensitive, enabled = enabled, apps = if (limited) apps.toSet() else null, note = note,
    )
    val problems = draft.problems()
    val conflict = library.conflictFor(draft)
    val close = { if (draft != start) discarding = true else onClose() }

    if (pickingApps) {
        AppPickerScreen(stringResource(R.string.choose_apps), apps.toSet(), { pickingApps = false }) { apps = ArrayList(it) }
        return
    }
    BackHandler(onBack = close)
    Page(
        title = stringResource(if (isNew) R.string.new_rule else R.string.edit_rule),
        onBack = close,
        actions = {
            TextButton(
                enabled = (draft != start || isNew) && problems.isEmpty() && conflict == null,
                onClick = {
                    scope.launch {
                        store.update { it.save(draft, System.currentTimeMillis()) }
                        onClose()
                    }
                },
            ) { Text(stringResource(R.string.save)) }
        },
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val triggerError = when {
                RuleProblem.TRIGGER_WHITESPACE in problems -> stringResource(R.string.trigger_whitespace)
                RuleProblem.TRIGGER_TOO_LONG in problems -> stringResource(R.string.trigger_too_long)
                conflict != null -> stringResource(R.string.conflict, conflict.trigger, conflict.replacement)
                else -> null
            }
            Field(R.string.trigger, trigger, triggerError, stringResource(R.string.trigger_help)) { trigger = it }
            Field(
                R.string.replacement, replacement,
                if (RuleProblem.REPLACEMENT_TOO_LONG in problems) stringResource(R.string.replacement_too_long) else null,
                stringResource(R.string.replacement_help),
            ) { replacement = it }
            ToggleRow(stringResource(R.string.rule_enabled), enabled) { enabled = it }
            ToggleRow(stringResource(R.string.keep_space), keepSpace, stringResource(R.string.keep_space_help)) { keepSpace = it }
            ToggleRow(
                stringResource(R.string.case_sensitive), caseSensitive, stringResource(R.string.case_sensitive_help),
            ) { caseSensitive = it }

            SectionTitle(stringResource(R.string.group))
            ValueRow(library.groups.firstOrNull { it.id == groupId }?.name ?: stringResource(R.string.no_group)) {
                pickingGroup = true
            }

            SectionTitle(stringResource(R.string.where))
            ChoiceRow(stringResource(R.string.all_apps), !limited) { limited = false }
            ChoiceRow(stringResource(R.string.selected_apps), limited) { limited = true }
            if (limited) {
                ValueRow(
                    if (apps.isEmpty()) stringResource(R.string.choose_apps)
                    else pluralStringResource(R.plurals.app_count, apps.size, apps.size),
                ) { pickingApps = true }
                if (apps.isEmpty()) {
                    Text(
                        stringResource(R.string.no_apps), color = LocalTokens.current.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            SectionTitle(stringResource(R.string.note))
            OutlinedTextField(
                value = note, onValueChange = { note = it }, modifier = Modifier.fillMaxWidth(),
                isError = RuleProblem.NOTE_TOO_LONG in problems,
                supportingText = {
                    Text(stringResource(if (RuleProblem.NOTE_TOO_LONG in problems) R.string.note_too_long else R.string.note_help))
                },
            )
        }
    }
    if (pickingGroup) {
        GroupChoiceDialog(stringResource(R.string.group), library, groupId, { pickingGroup = false }) { groupId = it }
    }
    if (discarding) {
        ConfirmDialog(
            stringResource(R.string.discard_title), stringResource(R.string.discard_text),
            stringResource(R.string.discard), onDismiss = { discarding = false }, onConfirm = onClose,
        )
    }
}

/** One line only. Pasted line breaks become spaces. */
@Composable
private fun Field(label: Int, value: String, error: String?, help: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { onChange(it.toSingleLine()) }, modifier = Modifier.fillMaxWidth(),
        singleLine = true, isError = error != null, label = { Text(stringResource(label)) },
        supportingText = { Text(error ?: help) },
    )
}
