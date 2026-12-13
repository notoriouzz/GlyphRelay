package com.tartaruzz.glyphrelay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.R

private val topics = listOf(
    R.string.manual_setup to R.string.manual_setup_text,
    R.string.manual_shortcut to R.string.manual_shortcut_text,
    R.string.manual_template to R.string.manual_template_text,
    R.string.manual_undo to R.string.manual_undo_text,
    R.string.manual_tile to R.string.manual_tile_text,
    R.string.manual_keyboard to R.string.manual_keyboard_text,
    R.string.manual_groups to R.string.manual_groups_text,
    R.string.manual_scope to R.string.manual_scope_text,
    R.string.manual_fields to R.string.manual_fields_text,
    R.string.manual_browsers to R.string.manual_browsers_text,
    R.string.manual_battery to R.string.manual_battery_text,
    R.string.manual_files to R.string.manual_files_text,
    R.string.manual_lock to R.string.manual_lock_text,
    R.string.manual_privacy to R.string.manual_privacy_text,
)

@Composable
internal fun ManualScreen(onBack: () -> Unit) {
    var expanded by rememberSaveable { mutableIntStateOf(-1) }
    BackHandler(onBack = onBack)
    Page(stringResource(R.string.manual), onBack) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            for ((index, topic) in topics.withIndex()) {
                val isOpen = expanded == index
                val state = stringResource(if (isOpen) R.string.expanded else R.string.collapsed)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .clickable(role = Role.Button) { expanded = if (isOpen) -1 else index }
                        .semantics { stateDescription = state }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(topic.first), Modifier.weight(1f))
                    Icon(
                        painterResource(R.drawable.ic_expand), null, Modifier.rotate(if (isOpen) 180f else 0f),
                        tint = LocalTokens.current.secondary,
                    )
                }
                if (isOpen) {
                    Text(
                        stringResource(topic.second), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        color = LocalTokens.current.replacement, style = MaterialTheme.typography.bodyMedium,
                    )
                }
                HorizontalDivider()
            }
        }
    }
}
