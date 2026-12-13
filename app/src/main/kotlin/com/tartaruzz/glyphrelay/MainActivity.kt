package com.tartaruzz.glyphrelay

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.service.ExpansionService
import com.tartaruzz.glyphrelay.ui.EditorScreen
import com.tartaruzz.glyphrelay.ui.GlyphRelayTheme
import com.tartaruzz.glyphrelay.ui.HomeScreen
import com.tartaruzz.glyphrelay.ui.LocalTokens
import com.tartaruzz.glyphrelay.ui.OnboardingScreen
import com.tartaruzz.glyphrelay.ui.ServiceStatus
import com.tartaruzz.glyphrelay.ui.SettingsScreen
import java.util.Locale

class MainActivity : ComponentActivity() {
    private var allowed by mutableStateOf(false)

    /** Applies the language chosen in the app. This works the same on every supported Android version. */
    override fun attachBaseContext(base: Context) {
        val tag = (base.applicationContext as GlyphRelayApplication).settings.state.value.language
        val locale = Configuration().apply { setLocale(Locale.forLanguageTag(tag)) }
        super.attachBaseContext(if (tag.isEmpty()) base else base.createConfigurationContext(locale))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as GlyphRelayApplication
        val language = app.settings.state.value.language
        setContent {
            val settings by app.settings.state.collectAsState()
            val loaded by app.library.state.collectAsState()
            val bound by ExpansionService.bound.collectAsState()
            // Null means no editor. An empty id means a new rule.
            var editing by rememberSaveable { mutableStateOf<String?>(null) }
            var duplicate by rememberSaveable { mutableStateOf(false) }
            var inSettings by rememberSaveable { mutableStateOf(false) }
            val saved = rememberSaveableStateHolder()
            LaunchedEffect(settings.language) { if (settings.language != language) recreate() }

            GlyphRelayTheme(settings) {
                val dark = LocalTokens.current.dark
                LaunchedEffect(dark) {
                    val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                    enableEdgeToEdge(style, style)
                }
                val library = loaded ?: return@GlyphRelayTheme
                val target = editing
                val status = when {
                    !bound -> if (allowed) ServiceStatus.WAITING else ServiceStatus.PERMISSION
                    !settings.enabled -> ServiceStatus.OFF
                    library.rules.none { it.enabled } -> ServiceStatus.NO_RULES
                    else -> ServiceStatus.ON
                }
                when {
                    !settings.introduced -> OnboardingScreen(
                        status = status,
                        onOpenPermission = { open(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                        onOpenBattery = { open(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) },
                        onDone = { app.settings.update { it.copy(introduced = true) } },
                    )
                    target != null -> {
                        val rule = library.rules.firstOrNull { it.id == target }
                        EditorScreen(
                            app.library, library,
                            source = rule ?: Rule(
                                "", "", keepSpace = settings.keepSpace, caseSensitive = settings.caseSensitive,
                            ),
                            isNew = rule == null || duplicate,
                        ) { editing = null }
                    }
                    inSettings -> SettingsScreen(
                        settings = settings,
                        version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty(),
                        onChange = app.settings::update,
                        onOpenPermission = { open(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                        onOpenBattery = { open(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) },
                        onOpenKofi = { open(Intent.ACTION_VIEW, "https://ko-fi.com/tartaruzz") },
                        onBack = { inSettings = false },
                    )
                    // Keeps the chosen tab, search and scroll position while another screen is open.
                    else -> saved.SaveableStateProvider("home") {
                        HomeScreen(
                            store = app.library,
                            library = library,
                            settings = settings,
                            status = status,
                            onSettings = app.settings::update,
                            onOpenPermission = { open(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                            onOpenSettings = { inSettings = true },
                            onEdit = { id, copy -> duplicate = copy; editing = id.orEmpty() },
                        )
                    }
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

    private fun open(action: String, url: String? = null) {
        try {
            startActivity(Intent(action, url?.let(Uri::parse)))
        } catch (_: ActivityNotFoundException) {
            // The phone has no browser or no such settings page. There is nothing else to offer.
        }
    }
}
