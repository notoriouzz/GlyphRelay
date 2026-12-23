package com.tartaruzz.glyphrelay.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.R
import com.tartaruzz.glyphrelay.data.Accent
import com.tartaruzz.glyphrelay.data.DATE_FORMATS
import com.tartaruzz.glyphrelay.data.LANGUAGES
import com.tartaruzz.glyphrelay.data.Settings
import com.tartaruzz.glyphrelay.data.TIME_FORMATS
import com.tartaruzz.glyphrelay.data.ThemeMode
import com.tartaruzz.glyphrelay.domain.render
import java.util.Locale

private enum class Open { NOTHING, THEME, ACCENT, LANGUAGE, DATE, TIME, BLOCKED, MANUAL, NO_LOCK, BACKUP, DELETE }

@Composable
internal fun SettingsScreen(
    settings: Settings,
    version: String,
    secured: Boolean,
    onChange: ((Settings) -> Settings) -> Unit,
    onOpenPermission: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenKofi: () -> Unit,
    onLock: (Boolean) -> Unit,
    onBackup: (password: String) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onDeleteAll: () -> Unit,
    onBack: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(Open.NOTHING) }
    val close = { open = Open.NOTHING }
    // Above the early returns, so the manual and app picker return to the same place.
    val scroll = rememberScrollState()
    when (open) {
        Open.BLOCKED -> {
            AppPickerScreen(stringResource(R.string.blocked_apps), settings.blockedApps, close) { apps ->
                onChange { it.copy(blockedApps = apps) }
            }
            return
        }
        Open.MANUAL -> {
            ManualScreen(close)
            return
        }
        Open.THEME -> ChoiceDialog(
            stringResource(R.string.theme), ThemeMode.entries.map { it to stringResource(it.label) },
            settings.theme, close,
        ) { theme -> onChange { it.copy(theme = theme) } }
        Open.ACCENT -> ChoiceDialog(
            stringResource(R.string.accent),
            Accent.entries.filter { it != Accent.DYNAMIC || Build.VERSION.SDK_INT >= 31 }
                .map { it to stringResource(it.label) },
            settings.accent, close,
        ) { accent -> onChange { it.copy(accent = accent) } }
        Open.LANGUAGE -> ChoiceDialog(
            stringResource(R.string.language), languages(), settings.language, close,
        ) { language -> onChange { it.copy(language = language) } }
        Open.DATE -> ChoiceDialog(
            stringResource(R.string.date_format), DATE_FORMATS.map { it to settings.example(it) },
            settings.dateFormat, close,
        ) { format -> onChange { it.copy(dateFormat = format) } }
        Open.TIME -> ChoiceDialog(
            stringResource(R.string.time_format), TIME_FORMATS.map { it to settings.example(it) },
            settings.timeFormat, close,
        ) { format -> onChange { it.copy(timeFormat = format) } }
        Open.NO_LOCK -> ConfirmDialog(
            stringResource(R.string.app_lock), stringResource(R.string.no_screen_lock), stringResource(R.string.ok), close,
        ) {}
        Open.BACKUP -> BackupDialog(close, onBackup)
        Open.DELETE -> DeleteAllDialog(close, onDeleteAll)
        Open.NOTHING -> Unit
    }

    BackHandler(onBack = onBack)
    Page(stringResource(R.string.settings), onBack) {
        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 16.dp)) {
            SectionTitle(stringResource(R.string.appearance))
            ValueRow(stringResource(settings.theme.label), stringResource(R.string.theme)) { open = Open.THEME }
            ValueRow(stringResource(settings.accent.label), stringResource(R.string.accent)) { open = Open.ACCENT }
            ValueRow(
                languages().firstOrNull { it.first == settings.language }?.second ?: settings.language,
                stringResource(R.string.language),
            ) { open = Open.LANGUAGE }

            SectionTitle(stringResource(R.string.new_rules))
            ToggleRow(
                stringResource(R.string.keep_space), settings.keepSpace, stringResource(R.string.keep_space_help),
            ) { on -> onChange { it.copy(keepSpace = on) } }
            ToggleRow(
                stringResource(R.string.case_sensitive), settings.caseSensitive,
                stringResource(R.string.case_sensitive_help),
            ) { on -> onChange { it.copy(caseSensitive = on) } }

            SectionTitle(stringResource(R.string.replacing))
            ValueRow(settings.example(settings.dateFormat), stringResource(R.string.date_format)) { open = Open.DATE }
            ValueRow(settings.example(settings.timeFormat), stringResource(R.string.time_format)) { open = Open.TIME }
            ToggleRow(
                stringResource(R.string.backspace_undo), settings.backspaceUndo,
                stringResource(R.string.backspace_undo_help),
            ) { on -> onChange { it.copy(backspaceUndo = on) } }

            SectionTitle(stringResource(R.string.where))
            ValueRow(
                if (settings.blockedApps.isEmpty()) stringResource(R.string.blocked_none)
                else pluralStringResource(R.plurals.app_count, settings.blockedApps.size, settings.blockedApps.size),
                stringResource(R.string.blocked_apps), R.drawable.ic_forward,
            ) { open = Open.BLOCKED }
            ToggleRow(
                stringResource(R.string.untyped_fields), settings.untypedFields,
                stringResource(R.string.untyped_fields_help),
            ) { on -> onChange { it.copy(untypedFields = on) } }

            SectionTitle(stringResource(R.string.service))
            ValueRow(
                stringResource(R.string.accessibility_settings_help),
                stringResource(R.string.accessibility_settings), R.drawable.ic_forward, onClick = onOpenPermission,
            )
            ValueRow(
                stringResource(R.string.battery_settings_help), stringResource(R.string.battery_settings),
                R.drawable.ic_forward, onClick = onOpenBattery,
            )

            SectionTitle(stringResource(R.string.privacy_data))
            ToggleRow(
                stringResource(R.string.app_lock), settings.appLock && secured, stringResource(R.string.app_lock_help),
            ) { on -> if (secured) onLock(on) else open = Open.NO_LOCK }
            ValueRow(stringResource(R.string.make_backup), icon = null) { open = Open.BACKUP }
            ValueRow(stringResource(R.string.export_rules), icon = null, onClick = onExport)
            ValueRow(stringResource(R.string.import_file), icon = R.drawable.ic_forward, onClick = onImport)
            ValueRow(stringResource(R.string.delete_all), icon = null, color = LocalTokens.current.error) { open = Open.DELETE }

            SectionTitle(stringResource(R.string.help))
            ValueRow(stringResource(R.string.manual), icon = R.drawable.ic_forward) { open = Open.MANUAL }
            ValueRow(stringResource(R.string.show_intro), icon = R.drawable.ic_forward) { onChange { it.copy(introduced = false) } }

            SectionTitle(stringResource(R.string.about))
            Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Logo(Modifier.size(40.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(stringResource(R.string.slogan))
                    Text(
                        stringResource(R.string.about_text, version), color = LocalTokens.current.secondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                // The GitHub icon joins this one once the repository is public.
                IconAction(R.drawable.ic_cup, stringResource(R.string.kofi), onClick = onOpenKofi)
            }
        }
    }
}

/** Shows a format as today's date or the current time, which says more than a pattern. */
private fun Settings.example(pattern: String) = "{date:$pattern}".render(templateContext()).text

@Composable
private fun languages() = LANGUAGES.map { tag ->
    tag to if (tag.isEmpty()) stringResource(R.string.follow_phone) else Locale.forLanguageTag(tag).run { getDisplayLanguage(this) }
}

private val ThemeMode.label: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.follow_phone
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.DARK -> R.string.theme_dark
    }

private val Accent.label: Int
    get() = when (this) {
        Accent.MIDNIGHT -> R.string.accent_midnight
        Accent.TEAL -> R.string.accent_teal
        Accent.AMBER -> R.string.accent_amber
        Accent.ROSE -> R.string.accent_rose
        Accent.DYNAMIC -> R.string.accent_dynamic
    }
