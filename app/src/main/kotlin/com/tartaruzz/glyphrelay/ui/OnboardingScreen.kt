package com.tartaruzz.glyphrelay.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.R
import com.tartaruzz.glyphrelay.data.Settings
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.domain.shows
import com.tartaruzz.glyphrelay.service.ExpansionService

/** One step at a time. The main button always does the next thing that is needed. */
@Composable
internal fun OnboardingScreen(
    status: ServiceStatus,
    example: Rule,
    settings: Settings,
    unrestricted: Boolean,
    onOpenPermission: () -> Unit,
    onAllowBattery: () -> Unit,
    onDone: () -> Unit,
) {
    val connected = status != ServiceStatus.PERMISSION && status != ServiceStatus.WAITING
    var skipped by rememberSaveable { mutableStateOf(false) }
    val battery = connected && !unrestricted && !skipped
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.safeDrawingPadding().imePadding()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Logo(Modifier.size(48.dp))
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(
                            stringResource(R.string.app_name), Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Text(stringResource(R.string.slogan), color = LocalTokens.current.secondary)
                    }
                }
                Text(stringResource(R.string.intro_what))

                if (connected) Text(
                    stringResource(R.string.intro_access_done), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = LocalTokens.current.accentText,
                )
                when {
                    !connected -> {
                        SectionTitle(stringResource(R.string.intro_access_title))
                        Text(stringResource(R.string.intro_access_text))
                        Text(
                            stringResource(R.string.intro_access_blocked), color = LocalTokens.current.secondary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    battery -> {
                        SectionTitle(stringResource(R.string.intro_battery_title))
                        Text(stringResource(R.string.intro_battery_text))
                    }
                    else -> {
                        SectionTitle(stringResource(R.string.intro_try_title))
                        var text by rememberSaveable { mutableStateOf("") }
                        TestField(status, example.trigger, example.result(settings), text, { text = it })
                    }
                }
            }
            val (label, action) = when {
                !connected -> R.string.intro_access_button to onOpenPermission
                battery -> R.string.intro_battery_button to onAllowBattery
                else -> R.string.intro_done to onDone
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Button(
                    action, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = MaterialTheme.shapes.small,
                ) { Text(stringResource(label)) }
                if (!connected || battery) TextButton(
                    { if (connected) skipped = true else onDone() }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(if (connected) R.string.intro_battery_skip else R.string.intro_later)) }
            }
        }
    }
}

/** The only field in this app that the service may change. It knows every rule that is on, and the demo rule. */
@Composable
internal fun TestField(
    status: ServiceStatus,
    trigger: String,
    expected: String,
    text: String,
    onText: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
) {
    val works = text.shows(expected)
    OutlinedTextField(
        value = text, onValueChange = onText, singleLine = singleLine, maxLines = if (singleLine) 1 else 5,
        modifier = modifier.fillMaxWidth().semantics { testTagsAsResourceId = true }.testTag(ExpansionService.TEST_FIELD),
        label = { Text(stringResource(R.string.intro_try_field)) },
        supportingText = {
            Text(
                when {
                    works -> stringResource(R.string.intro_try_works)
                    status == ServiceStatus.ON || status == ServiceStatus.NO_RULES ->
                        stringResource(R.string.intro_try_help, trigger, expected)
                    else -> stringResource(status.label)
                },
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }, maxLines = 4, overflow = TextOverflow.Ellipsis,
            )
        },
    )
}
