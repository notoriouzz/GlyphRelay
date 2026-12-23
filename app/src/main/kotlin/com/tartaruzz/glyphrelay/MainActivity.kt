package com.tartaruzz.glyphrelay

import android.annotation.SuppressLint
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.CancellationSignal
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.tartaruzz.glyphrelay.data.TransferState
import com.tartaruzz.glyphrelay.domain.Rule
import com.tartaruzz.glyphrelay.service.ExpansionService
import com.tartaruzz.glyphrelay.ui.EditorScreen
import com.tartaruzz.glyphrelay.ui.ExportDialog
import com.tartaruzz.glyphrelay.ui.GlyphRelayTheme
import com.tartaruzz.glyphrelay.ui.HomeScreen
import com.tartaruzz.glyphrelay.ui.LocalTokens
import com.tartaruzz.glyphrelay.ui.LockScreen
import com.tartaruzz.glyphrelay.ui.OnboardingScreen
import com.tartaruzz.glyphrelay.ui.ServiceStatus
import com.tartaruzz.glyphrelay.ui.SettingsScreen
import com.tartaruzz.glyphrelay.ui.Starter
import com.tartaruzz.glyphrelay.ui.TestScreen
import com.tartaruzz.glyphrelay.ui.example
import com.tartaruzz.glyphrelay.ui.StoreFailedDialog
import com.tartaruzz.glyphrelay.ui.TransferDialogs
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    private val app get() = application as GlyphRelayApplication
    private var allowed by mutableStateOf(false)
    /** Without a screen lock there is nothing to ask for, and the app must not become unreachable. */
    private var secured by mutableStateOf(false)
    /** Whether Android already lets the app run without battery limits. */
    private var unrestricted by mutableStateOf(false)
    private var prompted = false

    private val createFile = registerForActivityResult(CreateFile) { app.transfer.write(contentResolver, it) }
    private val openFile = registerForActivityResult(ActivityResultContracts.OpenDocument()) {
        app.transfer.read(contentResolver, it)
    }

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.inChosenLanguage())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val language = app.settings.state.value.language
        setContent {
            val settings by app.settings.state.collectAsState()
            val loaded by app.library.state.collectAsState()
            val failed by app.library.failed.collectAsState()
            val bound by ExpansionService.bound.collectAsState()
            // Null means no editor. An empty id means a new rule.
            var editing by rememberSaveable { mutableStateOf<String?>(null) }
            var duplicate by rememberSaveable { mutableStateOf(false) }
            // The example that a new rule starts from, and a new rule that has not been announced yet.
            var starter by rememberSaveable { mutableStateOf<Starter?>(null) }
            var created by rememberSaveable { mutableStateOf<String?>(null) }
            // Null means no test screen. An empty id means no rule in particular.
            var testing by rememberSaveable { mutableStateOf<String?>(null) }
            var inSettings by rememberSaveable { mutableStateOf(false) }
            // The rules to export. Empty means the dialog asks which ones.
            var exporting by rememberSaveable { mutableStateOf<ArrayList<String>?>(null) }
            val unlocked by app.unlocked.collectAsState()
            val transfer by app.transfer.state.collectAsState()
            val saved = rememberSaveableStateHolder()
            LaunchedEffect(transfer) {
                (transfer as? TransferState.Save)?.takeUnless { it.asked }?.let {
                    it.asked = true
                    launchPicker { createFile.launch(it) }
                }
            }
            LaunchedEffect(settings.appLock) {
                if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!settings.appLock)
            }
            LaunchedEffect(settings.language) { if (settings.language != language) recreate() }

            GlyphRelayTheme(settings) {
                val dark = LocalTokens.current.dark
                LaunchedEffect(dark) {
                    val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark }
                    enableEdgeToEdge(style, style)
                }
                if (settings.appLock && secured && !unlocked) {
                    LockScreen(::unlock)
                    return@GlyphRelayTheme
                }
                // Keeps unsaved edits and scroll positions while the lock screen is in front.
                saved.SaveableStateProvider("unlocked") {
                    val screens = rememberSaveableStateHolder()
                    if (failed) StoreFailedDialog(loaded != null) {
                        app.library.failed.value = false
                        if (loaded == null) app.loadLibrary()
                    }
                    val library = loaded ?: return@SaveableStateProvider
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
                            example = library.rules.example(),
                            settings = settings,
                            unrestricted = unrestricted,
                            onOpenPermission = { open(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                            onAllowBattery = ::allowBattery,
                            onDone = { app.settings.update { it.copy(introduced = true) } },
                        )
                        target != null -> {
                            val rule = library.rules.firstOrNull { it.id == target }
                            EditorScreen(
                                app.library, library, settings,
                                source = rule ?: Rule(
                                    starter?.let { stringResource(it.trigger) }.orEmpty(), starter?.replacement.orEmpty(),
                                    keepSpace = settings.keepSpace, caseSensitive = settings.caseSensitive,
                                ),
                                isNew = rule == null || duplicate,
                                onCreated = { created = it },
                            ) { editing = null }
                        }
                        inSettings -> SettingsScreen(
                            settings = settings,
                            version = packageManager.getPackageInfo(packageName, 0).versionName.orEmpty(),
                            secured = secured,
                            onChange = app.settings::update,
                            onOpenPermission = { open(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                            onOpenBattery = { open(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) },
                            onOpenKofi = { open(Intent.ACTION_VIEW, "https://ko-fi.com/tartaruzz") },
                            onLock = ::setLock,
                            onBackup = { password -> app.transfer.backup(fileName("backup"), password) },
                            onExport = { exporting = arrayListOf() },
                            onImport = { launchPicker { openFile.launch(arrayOf("*/*")) } },
                            onDeleteAll = { getSystemService(ActivityManager::class.java).clearApplicationUserData() },
                            onBack = { inSettings = false },
                        )
                        testing != null -> TestScreen(
                            library, settings, status,
                            ruleId = testing.orEmpty(),
                            onSettings = app.settings::update,
                            onOpenPermission = { open(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                            onBack = { testing = null },
                        )
                        // Keeps the chosen tab, search and scroll position while another screen is open.
                        else -> screens.SaveableStateProvider("home") {
                            HomeScreen(
                                store = app.library,
                                library = library,
                                settings = settings,
                                status = status,
                                onSettings = app.settings::update,
                                onOpenPermission = { open(Settings.ACTION_ACCESSIBILITY_SETTINGS) },
                                onOpenSettings = { inSettings = true },
                                onExport = { exporting = ArrayList(it) },
                                created = created,
                                onCreatedShown = { created = null },
                                onEdit = { id, copy -> starter = null; duplicate = copy; editing = id.orEmpty() },
                                onStarter = { starter = it; duplicate = false; editing = "" },
                                onTest = { testing = it },
                            )
                        }
                    }
                    val noGroup = stringResource(R.string.no_group)
                    exporting?.let { ids ->
                        ExportDialog(library, ids.toSet(), { exporting = null }) { chosen, format ->
                            app.transfer.export(fileName("rules"), chosen, format, noGroup)
                        }
                    }
                    TransferDialogs(app.transfer, transfer, library)
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        // On Android 10 the PIN screen is an activity that stops this one. Asking again after a cancel would never end.
        if (app.unlocked.value || Build.VERSION.SDK_INT >= 30) prompted = false
        app.unlocked.value = false
    }

    private fun fileName(kind: String) = "glyphrelay-$kind-${LocalDate.now()}"

    private fun unlock() {
        prompted = true
        authenticate(R.string.unlock) { app.unlocked.value = true }
    }

    /** Asks for the screen lock first, so nobody turns on a lock they cannot open. */
    private fun setLock(on: Boolean) = authenticate(if (on) R.string.app_lock else R.string.app_lock_off) {
        app.unlocked.value = true
        app.settings.update { it.copy(appLock = on) }
    }

    /** Android shows the prompt and checks the fingerprint, face or PIN. GlyphRelay only hears whether it was right. */
    private fun authenticate(title: Int, onSuccess: () -> Unit) {
        val prompt = BiometricPrompt.Builder(this).setTitle(getString(title))
        if (Build.VERSION.SDK_INT >= 30) {
            prompt.setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
        } else {
            @Suppress("DEPRECATION")
            prompt.setDeviceCredentialAllowed(true)
        }
        prompt.build().authenticate(
            CancellationSignal(), mainExecutor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            },
        )
    }

    override fun onResume() {
        super.onResume()
        secured = getSystemService(KeyguardManager::class.java).isDeviceSecure
        // Once per visit. After a cancel the user taps Unlock, so the prompt cannot keep coming back.
        if (app.settings.state.value.appLock && secured && !app.unlocked.value && !prompted) unlock()
        unrestricted = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
        val component = ComponentName(this, ExpansionService::class.java)
        allowed = getSystemService(AccessibilityManager::class.java)
            .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .any { service ->
                service.resolveInfo.serviceInfo.let { ComponentName(it.packageName, it.name) == component }
            }
    }

    /** Android asks the user itself. Google Play limits this request to some kinds of apps, see docs/DEVELOPMENT.md. */
    @SuppressLint("BatteryLife")
    private fun allowBattery() = open(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, "package:$packageName")

    private fun open(action: String, url: String? = null) {
        try {
            startActivity(Intent(action, url?.let(Uri::parse)))
        } catch (_: ActivityNotFoundException) {
            // The phone has no browser or no such settings page. There is nothing else to offer.
        }
    }

    private fun launchPicker(launch: () -> Unit) = try {
        launch()
    } catch (_: ActivityNotFoundException) {
        // A phone without a file picker cannot export or import.
        app.transfer.close()
    }
}

/** Lets the user choose where a new file goes. The app never sees other files. */
private object CreateFile : ActivityResultContract<TransferState.Save, Uri?>() {
    override fun createIntent(context: Context, input: TransferState.Save) = Intent(Intent.ACTION_CREATE_DOCUMENT)
        .addCategory(Intent.CATEGORY_OPENABLE).setType(input.mime).putExtra(Intent.EXTRA_TITLE, input.name)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        intent?.data.takeIf { resultCode == Activity.RESULT_OK }
}
