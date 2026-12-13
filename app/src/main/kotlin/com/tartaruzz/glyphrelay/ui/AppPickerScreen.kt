package com.tartaruzz.glyphrelay.ui

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.tartaruzz.glyphrelay.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class InstalledApp(val id: String, val label: String)

/** Lists apps with a launcher icon. That is all the package visibility this app asks for. */
@Composable
internal fun AppPickerScreen(title: String, selected: Set<String>, onBack: () -> Unit, onChange: (Set<String>) -> Unit) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    val installed by produceState<List<InstalledApp>?>(null) {
        value = withContext(Dispatchers.IO) { installedApps(context) }
    }
    // A chosen app may have been uninstalled. Keep it listed so it can still be unchecked.
    val known = installed.orEmpty()
    val missing = if (installed == null) emptyList() else
        (selected - known.mapTo(HashSet()) { it.id }).sorted().map { InstalledApp(it, it) }
    BackHandler(onBack = onBack)
    Page(title, onBack) {
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.search_apps)) },
        )
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
            items((missing + known).filter { it.label.contains(query.trim(), ignoreCase = true) }, key = { it.id }) { app ->
                ToggleRow(app.label, app.id in selected, detail = app.id, checkbox = true) { on ->
                    onChange(if (on) selected + app.id else selected - app.id)
                }
            }
        }
    }
}

private fun installedApps(context: Context): List<InstalledApp> {
    val packages = context.packageManager
    return packages.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { InstalledApp(it.activityInfo.packageName, it.activityInfo.applicationInfo.loadLabel(packages).toString()) }
        .filter { it.id != context.packageName }
        .distinctBy(InstalledApp::id)
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, InstalledApp::label))
}
