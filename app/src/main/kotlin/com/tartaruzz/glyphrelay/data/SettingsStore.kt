package com.tartaruzz.glyphrelay.data

import android.content.Context
import android.content.SharedPreferences
import com.tartaruzz.glyphrelay.domain.SortOrder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal data class Settings(
    val enabled: Boolean = true,
    val sort: SortOrder = SortOrder.ALPHABETICAL,
)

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
)

private fun SharedPreferences.Editor.write(settings: Settings) = this
    .putBoolean("enabled", settings.enabled)
    .putString("sort", settings.sort.name)

private inline fun <reified T : Enum<T>> SharedPreferences.enum(key: String, default: T): T =
    enumValues<T>().firstOrNull { it.name == getString(key, null) } ?: default
