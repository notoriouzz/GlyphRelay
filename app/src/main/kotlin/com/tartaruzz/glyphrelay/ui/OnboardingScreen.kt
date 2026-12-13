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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.R
import com.tartaruzz.glyphrelay.service.ExpansionService

@Composable
internal fun OnboardingScreen(
    status: ServiceStatus,
    onOpenPermission: () -> Unit,
    onOpenBattery: () -> Unit,
    onDone: () -> Unit,
) {
    val connected = status != ServiceStatus.PERMISSION && status != ServiceStatus.WAITING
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

                SectionTitle(stringResource(R.string.intro_access_title))
                Text(stringResource(R.string.intro_access_text))
                if (connected) {
                    Text(
                        stringResource(R.string.intro_access_done),
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        color = LocalTokens.current.accentText,
                    )
                } else {
                    Button(
                        onOpenPermission, Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.small,
                    ) { Text(stringResource(R.string.intro_access_button)) }
                    Text(
                        stringResource(R.string.intro_access_blocked), color = LocalTokens.current.secondary,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                SectionTitle(stringResource(R.string.intro_try_title))
                TestField(status)

                SectionTitle(stringResource(R.string.intro_battery_title))
                Text(stringResource(R.string.intro_battery_text))
                OutlinedButton(
                    onOpenBattery, Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.small,
                ) { Text(stringResource(R.string.battery_settings)) }
            }
            Button(
                onDone, Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
            ) { Text(stringResource(if (connected) R.string.intro_done else R.string.intro_later)) }
        }
    }
}

/** The only field in this app that the service may change. It always knows the demo rule. */
@Composable
private fun TestField(status: ServiceStatus) {
    val demo = ExpansionService.DEMO_RULE
    var text by rememberSaveable { mutableStateOf("") }
    val works = demo.replacement in text
    OutlinedTextField(
        value = text, onValueChange = { text = it }, singleLine = true,
        modifier = Modifier.fillMaxWidth().semantics { testTagsAsResourceId = true }.testTag(ExpansionService.TEST_FIELD),
        label = { Text(stringResource(R.string.intro_try_field)) },
        supportingText = {
            Text(
                when {
                    works -> stringResource(R.string.intro_try_works)
                    status == ServiceStatus.ON || status == ServiceStatus.NO_RULES ->
                        stringResource(R.string.intro_try_help, demo.trigger, demo.replacement)
                    else -> stringResource(status.label)
                },
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        },
    )
}
