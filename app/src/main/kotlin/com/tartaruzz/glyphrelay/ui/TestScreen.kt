package com.tartaruzz.glyphrelay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.R
import com.tartaruzz.glyphrelay.data.FIRST_TRIGGER
import com.tartaruzz.glyphrelay.data.Settings
import com.tartaruzz.glyphrelay.domain.Library
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.render
import com.tartaruzz.glyphrelay.domain.testable
import com.tartaruzz.glyphrelay.domain.visibleRules
import com.tartaruzz.glyphrelay.domain.worked
import com.tartaruzz.glyphrelay.service.ExpansionService

/** A place to type shortcuts and see them work. The rule with [ruleId] comes first. */
@Composable
internal fun TestScreen(
    library: Library,
    settings: Settings,
    status: ServiceStatus,
    ruleId: String,
    onSettings: ((Settings) -> Settings) -> Unit,
    onOpenPermission: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val rules = remember(library, settings.sort, ruleId) {
        library.copy(rules = library.rules.testable()).visibleRules(null, "", settings.sort)
            .sortedByDescending { it.id == ruleId }.ifEmpty { listOf(ExpansionService.DEMO_RULE) }
    }
    var text by rememberSaveable { mutableStateOf("") }
    var done by rememberSaveable { mutableStateOf(arrayListOf<String>()) }

    Page(stringResource(R.string.test_title), onBack) {
        if (status != ServiceStatus.ON && status != ServiceStatus.NO_RULES) {
            StatusBar(Modifier.fillMaxWidth(), status, settings.enabled, onOpenPermission) { on ->
                onSettings { it.copy(enabled = on) }
            }
        }
        LazyColumn(Modifier.weight(1f)) {
            item {
                val focus = remember { FocusRequester() }
                LaunchedEffect(Unit) { focus.requestFocus() }
                TestField(
                    status, rules.first().trigger, rules.first().result(settings), text,
                    onText = { new ->
                        val old = text
                        text = new
                        val now = rules.filter { it.id !in done && it.worked(old, new) { it.result(settings) } }
                        if (now.isNotEmpty()) done = ArrayList(done + now.map(Rule::id))
                    },
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp).focusRequester(focus),
                    singleLine = false,
                )
            }
            item { Box(Modifier.padding(horizontal = 16.dp)) { SectionTitle(stringResource(R.string.test_list)) } }
            items(rules, key = Rule::id) { rule -> TestRow(rule.trigger, rule.result(settings), rule.id in done) }
            if (library.rules.any { !it.enabled }) item {
                Text(
                    stringResource(R.string.test_off), Modifier.padding(16.dp),
                    color = LocalTokens.current.secondary, style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

/** The rule that a test field names. A new installation has the first rule, so that one works right away. */
internal fun List<Rule>.example(): Rule = testable().run {
    firstOrNull { it.trigger.equals(FIRST_TRIGGER, ignoreCase = true) } ?: firstOrNull() ?: ExpansionService.DEMO_RULE
}

/** What the shortcut becomes right now. */
internal fun Rule.result(settings: Settings): String = replacement.render(settings.templateContext()).text

@Composable
private fun TestRow(trigger: String, result: String, works: Boolean) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 16.dp, vertical = 8.dp),
        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
    ) {
        Relay(trigger, result, Modifier.weight(1f))
        Box(Modifier.size(24.dp)) {
            if (works) Icon(
                painterResource(R.drawable.ic_check), stringResource(R.string.intro_try_works), tint = LocalTokens.current.accentText,
            )
        }
    }
}
