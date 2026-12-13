package com.tartaruzz.glyphrelay.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.R

@Composable
internal fun LockScreen(onUnlock: () -> Unit) {
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
        ) {
            Logo(Modifier.size(64.dp))
            Text(stringResource(R.string.locked_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.locked_text), color = LocalTokens.current.secondary, textAlign = TextAlign.Center,
            )
            Button(onUnlock, Modifier.heightIn(min = 48.dp), shape = MaterialTheme.shapes.small) {
                Text(stringResource(R.string.unlock))
            }
        }
    }
}
