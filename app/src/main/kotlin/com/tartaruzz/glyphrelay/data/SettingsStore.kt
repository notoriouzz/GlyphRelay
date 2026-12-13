package com.tartaruzz.glyphrelay.data

import android.content.Context
import android.content.SharedPreferences
import com.tartaruzz.glyphrelay.domain.DEFAULT_DATE
import com.tartaruzz.glyphrelay.domain.DEFAULT_TIME
import com.tartaruzz.glyphrelay.domain.SortOrder
import com.tartaruzz.glyphrelay.domain.TemplateContext
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal val DATE_FORMATS = listOf(DEFAULT_DATE, "d-M-yyyy", "d MMMM yyyy", "EEEE d MMMM", "yyyy-MM-dd", "MM/dd/yyyy")
internal val TIME_FORMATS = listOf(DEFAULT_TIME, "H.mm", "h:mm a")

internal enum class ThemeMode { SYSTEM, LIGHT, DARK }

internal enum class Accent { MIDNIGHT, TEAL, AMBER, ROSE, DYNAMIC }

internal data class Settings(
    val enabled: Boolean = true,
    val sort: SortOrder = SortOrder.ALPHABETICAL,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.MIDNIGHT,
    /** A language tag, or empty to follow the phone. */
    val language: String = "",
    /** Starting values for a new rule. */
    val keepSpace: Boolean = false,
    val caseSensitive: Boolean = false,
    /** Patterns for `{date}` and `{time}` without a format of their own. */
    val dateFormat: String = DEFAULT_DATE,
    val timeFormat: String = DEFAULT_TIME,
    val backspaceUndo: Boolean = false,
    val blockedApps: Set<String> = emptySet(),
    /** Also expand in fields that do not say what kind of input they take. */
    val untypedFields: Boolean = false,
    val introduced: Boolean = false,
) {
    /** The language chosen here, or the language of the phone. */
    val locale: Locale get() = if (language.isEmpty()) Locale.getDefault() else Locale.forLanguageTag(language)

    fun templateContext() = TemplateContext(ZonedDateTime.now(), locale, dateFormat, timeFormat)
}

internal class SettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(
        preferences.read(
            Settings(
                enabled = context.getSharedPreferences("poc_rule", Context.MODE_PRIVATE)
                    .getBoolean("enabled", true),
            ),
        ),
    )
    val state = current.asStateFlow()

    fun update(change: (Settings) -> Settings) {
        val new = change(current.value)
        preferences.edit().write(new).apply()
        current.value = new
    }
}

private fun SharedPreferences.read(default: Settings) = Settings(
    enabled = getBoolean("enabled", default.enabled),
    sort = enum("sort", default.sort),
    theme = enum("theme", default.theme),
    accent = enum("accent", default.accent),
    language = getString("language", null) ?: default.language,
    keepSpace = getBoolean("keep_space", default.keepSpace),
    caseSensitive = getBoolean("case_sensitive", default.caseSensitive),
    dateFormat = getString("date_format", null)?.takeIf { it in DATE_FORMATS } ?: default.dateFormat,
    timeFormat = getString("time_format", null)?.takeIf { it in TIME_FORMATS } ?: default.timeFormat,
    backspaceUndo = getBoolean("backspace_undo", default.backspaceUndo),
    blockedApps = getStringSet("blocked_apps", null)?.toSet() ?: default.blockedApps,
    untypedFields = getBoolean("untyped_fields", default.untypedFields),
    introduced = getBoolean("introduced", default.introduced),
)

private fun SharedPreferences.Editor.write(settings: Settings) = this
    .putBoolean("enabled", settings.enabled)
    .putString("sort", settings.sort.name)
    .putString("theme", settings.theme.name)
    .putString("accent", settings.accent.name)
    .putString("language", settings.language)
    .putBoolean("keep_space", settings.keepSpace)
    .putBoolean("case_sensitive", settings.caseSensitive)
    .putString("date_format", settings.dateFormat)
    .putString("time_format", settings.timeFormat)
    .putBoolean("backspace_undo", settings.backspaceUndo)
    .putStringSet("blocked_apps", settings.blockedApps)
    .putBoolean("untyped_fields", settings.untypedFields)
    .putBoolean("introduced", settings.introduced)

private inline fun <reified T : Enum<T>> SharedPreferences.enum(key: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == getString(key, null) } ?: default
