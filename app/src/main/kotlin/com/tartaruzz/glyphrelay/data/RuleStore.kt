package com.tartaruzz.glyphrelay.data

import android.app.Application
import android.content.Context
import com.tartaruzz.glyphrelay.domain.Rule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class GlyphRelayApplication : Application() {
    val ruleStore by lazy { RuleStore(this) }
}

internal data class RuleSettings(val rule: Rule?, val enabled: Boolean)

internal class RuleStore(context: Context) {
    private val preferences = context.getSharedPreferences("poc_rule", Context.MODE_PRIVATE)
    private val current = MutableStateFlow(
        RuleSettings(
            rule = preferences.getString("trigger", null)?.let { trigger ->
                Rule(
                    trigger = trigger,
                    replacement = preferences.getString("replacement", "").orEmpty(),
                    caseSensitive = preferences.getBoolean("case_sensitive", false),
                    keepSpace = preferences.getBoolean("keep_space", false),
                ).takeIf(Rule::isValid)
            },
            enabled = preferences.getBoolean("enabled", true),
        ),
    )
    val state = current.asStateFlow()

    fun saveRule(rule: Rule) {
        require(rule.isValid())
        preferences.edit()
            .putString("trigger", rule.trigger)
            .putString("replacement", rule.replacement)
            .putBoolean("case_sensitive", rule.caseSensitive)
            .putBoolean("keep_space", rule.keepSpace)
            .apply()
        current.value = current.value.copy(rule = rule)
    }

    fun setEnabled(enabled: Boolean) {
        preferences.edit().putBoolean("enabled", enabled).apply()
        current.value = current.value.copy(enabled = enabled)
    }
}
