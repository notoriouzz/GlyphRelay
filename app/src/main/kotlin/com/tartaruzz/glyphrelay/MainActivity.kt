package com.tartaruzz.glyphrelay

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.data.GlyphRelayApplication
import com.tartaruzz.glyphrelay.data.RuleStore
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.service.ExpansionService

class MainActivity : ComponentActivity() {
    private var allowed by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = (application as GlyphRelayApplication).ruleStore
        setContent {
            val bound by ExpansionService.bound.collectAsState()
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) NightColors else DayColors) {
                RuleSetup(store, allowed, bound) {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val component = ComponentName(this, ExpansionService::class.java)
        allowed = getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { service ->
                service.resolveInfo.serviceInfo.let {
                    ComponentName(it.packageName, it.name) == component
                }
            }
    }
}

@Composable
private fun RuleSetup(store: RuleStore, allowed: Boolean, bound: Boolean, openSettings: () -> Unit) {
    val settings by store.state.collectAsState()
    var trigger by rememberSaveable { mutableStateOf(settings.rule?.trigger ?: "mail1") }
    var replacement by rememberSaveable {
        mutableStateOf(settings.rule?.replacement ?: "mail1@hotmail.com")
    }
    var keepSpace by rememberSaveable { mutableStateOf(settings.rule?.keepSpace ?: false) }
    var caseSensitive by rememberSaveable { mutableStateOf(settings.rule?.caseSensitive ?: false) }
    val draft = Rule(trigger, replacement, caseSensitive, keepSpace)
    val status = when {
        !allowed -> R.string.state_permission
        !bound -> R.string.state_waiting
        !settings.enabled -> R.string.expansion_state_off
        settings.rule == null -> R.string.state_no_rule
        else -> R.string.expansion_state_on
    }

    Surface(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.safeDrawingPadding().imePadding()
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.disclosure))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.expansion))
                    Text(stringResource(status), style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = settings.enabled,
                    onCheckedChange = store::setEnabled,
                    modifier = Modifier.padding(start = 8.dp)
                        .switchLabel(stringResource(R.string.expansion)),
                )
            }
            Button(onClick = openSettings) { Text(stringResource(R.string.open_settings)) }
            OutlinedTextField(
                value = trigger,
                onValueChange = { trigger = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.trigger)) },
                singleLine = true,
                isError = !draft.isValid() && replacement.isNotBlank(),
            )
            OutlinedTextField(
                value = replacement,
                onValueChange = { replacement = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.replacement)) },
                minLines = 2,
            )
            RuleOption(R.string.keep_space, keepSpace) { keepSpace = it }
            RuleOption(R.string.case_sensitive, caseSensitive) { caseSensitive = it }
            Button(
                onClick = { store.saveRule(draft) },
                enabled = draft.isValid() && settings.rule != draft,
            ) { Text(stringResource(R.string.save_rule)) }
            if (settings.rule == draft) {
                Text(stringResource(R.string.saved))
            } else if (!draft.isValid()) {
                Text(stringResource(R.string.invalid_rule))
            }
            Text(stringResource(R.string.fixture_help))
            Spacer(Modifier.padding(bottom = 4.dp))
        }
    }
}

@Composable
private fun RuleOption(label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(
            checked = checked,
            onCheckedChange = onChange,
            modifier = Modifier.switchLabel(stringResource(label)),
        )
        Text(stringResource(label))
    }
}

private fun Modifier.switchLabel(label: String) = semantics { contentDescription = label }

private val NightColors = darkColorScheme(
    background = Color(0xFF101318), surface = Color(0xFF101318),
    primary = Color(0xFF9DAFFF), onSurface = Color(0xFFF1F3F8),
    onSurfaceVariant = Color(0xFFA5ABBA),
)
private val DayColors = lightColorScheme(
    background = Color(0xFFF7F8FC), surface = Color(0xFFF7F8FC),
    primary = Color(0xFF5266BA), onSurface = Color(0xFF172033),
    onSurfaceVariant = Color(0xFF536078),
)
