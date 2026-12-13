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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.tartaruzz.glyphrelay.service.ExpansionService
import com.tartaruzz.glyphrelay.ui.EditorScreen
import com.tartaruzz.glyphrelay.ui.GlyphRelayTheme
import com.tartaruzz.glyphrelay.ui.HomeScreen
import com.tartaruzz.glyphrelay.ui.ServiceStatus

class MainActivity : ComponentActivity() {
    private var allowed by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as GlyphRelayApplication
        setContent {
            val settings by app.settings.state.collectAsState()
            val loaded by app.library.state.collectAsState()
            val bound by ExpansionService.bound.collectAsState()
            // Null means the list is open. An empty id means a new rule.
            var editing by rememberSaveable { mutableStateOf<String?>(null) }
            var duplicate by rememberSaveable { mutableStateOf(false) }
            GlyphRelayTheme {
                val library = loaded ?: return@GlyphRelayTheme
                val target = editing
                if (target != null) {
                    EditorScreen(app.library, library, library.rules.firstOrNull { it.id == target }, duplicate) {
                        editing = null
                    }
                } else {
                    HomeScreen(
                        store = app.library,
                        library = library,
                        settings = settings,
                        status = when {
                            !bound -> if (allowed) ServiceStatus.WAITING else ServiceStatus.PERMISSION
                            !settings.enabled -> ServiceStatus.OFF
                            library.rules.none { it.enabled } -> ServiceStatus.NO_RULES
                            else -> ServiceStatus.ON
                        },
                        onSettings = app.settings::update,
                        onOpenPermission = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        onEdit = { id, copy -> duplicate = copy; editing = id.orEmpty() },
                    )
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
                service.resolveInfo.serviceInfo.let { ComponentName(it.packageName, it.name) == component }
            }
    }
}
