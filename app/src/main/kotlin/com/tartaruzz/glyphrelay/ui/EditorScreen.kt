package com.tartaruzz.glyphrelay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.R
import com.tartaruzz.glyphrelay.data.LibraryStore
import com.tartaruzz.glyphrelay.data.Settings
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.RuleProblem
import com.tartaruzz.glyphrelay.domain.conflictFor
import com.tartaruzz.glyphrelay.domain.hasTemplate
import com.tartaruzz.glyphrelay.domain.render
import com.tartaruzz.glyphrelay.domain.save
import com.tartaruzz.glyphrelay.domain.toSingleLine
import java.util.UUID
import kotlinx.coroutines.launch

/** A new rule or a copy gets its own identity, so it must pass the conflict check itself. */
@Composable
internal fun EditorScreen(store: LibraryStore, library: Library, settings: Settings, source: Rule, isNew: Boolean, onCreated: (id: String) -> Unit, onClose: () -> Unit) {
    val id = rememberSaveable { if (isNew) UUID.randomUUID().toString() else source.id }
    val start = source.copy(id = id)
    var trigger by rememberSaveable { mutableStateOf(start.trigger) }
    var replacement by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(start.replacement, TextRange(start.replacement.length)))
    }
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
    // Missing input only counts as a mistake after the first try to save.
    var attempted by rememberSaveable { mutableStateOf(false) }
    var focused by rememberSaveable { mutableStateOf(!isNew) }
    val triggerFocus = remember { FocusRequester() }
    val replacementFocus = remember { FocusRequester() }
    val noteFocus = remember { FocusRequester() }
    val appsInView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()

    val draft = start.copy(
        trigger = trigger, replacement = replacement.text, groupId = groupId, keepSpace = keepSpace,
        caseSensitive = caseSensitive, enabled = enabled, apps = if (limited) apps.toSet() else null, note = note,
    )
    val problems = draft.problems()
    val conflict = library.conflictFor(draft)
    val close = { if (draft != start) discarding = true else onClose() }

    if (pickingApps) {
        AppPickerScreen(stringResource(R.string.choose_apps), apps.toSet(), { pickingApps = false }) { apps = ArrayList(it) }
        return
    }
    LaunchedEffect(Unit) {
        if (focused) return@LaunchedEffect
        focused = true
        if (trigger.isEmpty()) triggerFocus.requestFocus() else if (replacement.text.isEmpty()) replacementFocus.requestFocus()
    }
    BackHandler(onBack = close)
    Page(
        title = stringResource(if (isNew) R.string.new_rule else R.string.edit_rule),
        onBack = close,
        actions = {
            TextButton({
                attempted = true
                // The first field that needs attention shows its message and gets the focus.
                when {
                    conflict != null || problems.any(triggerProblems::contains) -> triggerFocus.requestFocus()
                    problems.any(replacementProblems::contains) -> replacementFocus.requestFocus()
                    RuleProblem.NO_APPS in problems -> scope.launch { appsInView.bringIntoView() }
                    RuleProblem.NOTE_TOO_LONG in problems -> noteFocus.requestFocus()
                    draft == start && !isNew -> onClose()
                    else -> scope.launch {
                        // After a failure the editor stays open, so nothing typed is lost.
                        if (store.tryUpdate { it.save(draft, System.currentTimeMillis()) } != null) {
                            if (isNew) onCreated(id)
                            onClose()
                        }
                    }
                }
            }) { Text(stringResource(R.string.save)) }
        },
    ) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val triggerError = when {
                attempted && RuleProblem.TRIGGER_EMPTY in problems -> stringResource(R.string.trigger_empty)
                RuleProblem.TRIGGER_WHITESPACE in problems -> stringResource(R.string.trigger_whitespace)
                RuleProblem.TRIGGER_TOO_LONG in problems -> stringResource(R.string.trigger_too_long)
                conflict != null -> stringResource(R.string.conflict, conflict.trigger, conflict.replacement)
                else -> null
            }
            OutlinedTextField(
                value = trigger, onValueChange = { trigger = it.toSingleLine() },
                modifier = Modifier.fillMaxWidth().focusRequester(triggerFocus),
                singleLine = true, isError = triggerError != null, label = { Text(stringResource(R.string.trigger)) },
                supportingText = { Text(triggerError ?: stringResource(R.string.trigger_help)) },
                // A shortcut is not a word, so the keyboard must not correct it.
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
            )
            val preview = remember(draft.replacement, settings) { draft.replacement.render(settings.templateContext()).text }
            val replacementError = when {
                attempted && RuleProblem.REPLACEMENT_EMPTY in problems -> stringResource(R.string.replacement_empty)
                RuleProblem.REPLACEMENT_TOO_LONG in problems -> stringResource(R.string.replacement_too_long)
                RuleProblem.TEMPLATE in problems -> stringResource(R.string.template_error)
                else -> null
            }
            OutlinedTextField(
                value = replacement,
                onValueChange = { new ->
                    val text = new.text.toSingleLine()
                    replacement = if (text == new.text) new else TextFieldValue(text, TextRange(text.length))
                },
                // Still one line of text, but a long one wraps so that all of it can be read.
                modifier = Modifier.fillMaxWidth().focusRequester(replacementFocus), maxLines = 5,
                isError = replacementError != null, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                label = { Text(stringResource(R.string.replacement)) },
                supportingText = {
                    Text(
                        replacementError ?: if (draft.replacement.hasTemplate()) stringResource(R.string.preview, preview)
                        else stringResource(R.string.replacement_help),
                    )
                },
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp),
            ) {
                for ((label, token) in insertions) {
                    AssistChip(
                        onClick = {
                            val (from, to) = replacement.selection.run { min to max }
                            replacement = TextFieldValue(
                                replacement.text.replaceRange(from, to, token), TextRange(from + token.length),
                            )
                        },
                        label = { Text(stringResource(label)) },
                    )
                }
            }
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
                    icon = R.drawable.ic_forward,
                    value = if (apps.isEmpty()) stringResource(R.string.choose_apps)
                    else pluralStringResource(R.plurals.app_count, apps.size, apps.size),
                ) { pickingApps = true }
                if (apps.isEmpty()) {
                    Text(
                        stringResource(R.string.no_apps), Modifier.bringIntoViewRequester(appsInView), color = LocalTokens.current.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }

            SectionTitle(stringResource(R.string.note))
            OutlinedTextField(
                value = note, onValueChange = { note = it }, modifier = Modifier.fillMaxWidth().focusRequester(noteFocus),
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

private val insertions = listOf(
    R.string.insert_date to "{date}", R.string.insert_tomorrow to "{date+1}", R.string.insert_time to "{time}",
    R.string.insert_week to "{week}", R.string.insert_cursor to "{cursor}",
)

private val triggerProblems = setOf(RuleProblem.TRIGGER_EMPTY, RuleProblem.TRIGGER_WHITESPACE, RuleProblem.TRIGGER_TOO_LONG)
private val replacementProblems = setOf(
    RuleProblem.REPLACEMENT_EMPTY, RuleProblem.REPLACEMENT_LINE_BREAK, RuleProblem.REPLACEMENT_TOO_LONG, RuleProblem.TEMPLATE,
)
