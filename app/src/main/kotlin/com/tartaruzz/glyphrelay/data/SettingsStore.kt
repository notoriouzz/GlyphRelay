package com.tartaruzz.glyphrelay.data

import android.content.Context
import com.tartaruzz.glyphrelay.domain.DEFAULT_DATE
import com.tartaruzz.glyphrelay.domain.DEFAULT_TIME
import com.tartaruzz.glyphrelay.domain.SortOrder
import com.tartaruzz.glyphrelay.domain.TemplateContext
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Empty follows the phone. */
internal val LANGUAGES = listOf("", "en", "nl")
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
    /** Asks for the screen lock of the phone before showing the app. */
    val appLock: Boolean = false,
) {
    /** The language chosen here, or the language of the phone. */
    val locale: Locale get() = if (language.isEmpty()) Locale.getDefault() else Locale.forLanguageTag(language)

    fun templateContext() = TemplateContext(ZonedDateTime.now(), locale, dateFormat, timeFormat)
}

internal class SettingsStore(context: Context) {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(
        preferences.all.toSettings(
            Settings(
                enabled = context.getSharedPreferences("poc_rule", Context.MODE_PRIVATE)
                    .getBoolean("enabled", true),
            ),
        ),
    )
    val state = current.asStateFlow()

    fun update(change: (Settings) -> Settings) {
        val new = change(current.value)
        preferences.edit().apply {
            for ((key, value) in new.toMap()) when (value) {
                is Boolean -> putBoolean(key, value)
                is String -> putString(key, value)
                is Set<*> -> putStringSet(key, value.filterIsInstance<String>().toSet())
            }
        }.apply()
        current.value = new
    }
}

/** The stored form, used for both the preferences and a backup. Values are a Boolean, String or Set of String. */
internal fun Settings.toMap(): Map<String, Any> = mapOf(
    "enabled" to enabled,
    "sort" to sort.name,
    "theme" to theme.name,
    "accent" to accent.name,
    "language" to language,
    "keep_space" to keepSpace,
    "case_sensitive" to caseSensitive,
    "date_format" to dateFormat,
    "time_format" to timeFormat,
    "backspace_undo" to backspaceUndo,
    "blocked_apps" to blockedApps,
    "untyped_fields" to untypedFields,
    "introduced" to introduced,
    "app_lock" to appLock,
)

/** These belong to this installation, so a backup neither contains nor changes them. */
private val localKeys = setOf("introduced", "app_lock")

internal fun Settings.forBackup(): Map<String, Any> = toMap() - localKeys

internal fun Settings.restoredFrom(backup: Map<String, Any>): Settings = (backup - localKeys).toSettings(this)

/** Every missing or unusable value falls back to [default]. */
private fun Map<String, *>.toSettings(default: Settings) = Settings(
    enabled = value("enabled", default.enabled),
    sort = enum("sort", default.sort),
    theme = enum("theme", default.theme),
    accent = enum("accent", default.accent),
    language = (this["language"] as? String)?.takeIf { it in LANGUAGES } ?: default.language,
    keepSpace = value("keep_space", default.keepSpace),
    caseSensitive = value("case_sensitive", default.caseSensitive),
    dateFormat = (this["date_format"] as? String)?.takeIf { it in DATE_FORMATS } ?: default.dateFormat,
    timeFormat = (this["time_format"] as? String)?.takeIf { it in TIME_FORMATS } ?: default.timeFormat,
    backspaceUndo = value("backspace_undo", default.backspaceUndo),
    blockedApps = (this["blocked_apps"] as? Set<*>)?.filterIsInstance<String>()?.toSet() ?: default.blockedApps,
    untypedFields = value("untyped_fields", default.untypedFields),
    introduced = value("introduced", default.introduced),
    appLock = value("app_lock", default.appLock),
)

private fun Map<String, *>.value(key: String, default: Boolean) = this[key] as? Boolean ?: default

private inline fun <reified T : Enum<T>> Map<String, *>.enum(key: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == this[key] } ?: default
