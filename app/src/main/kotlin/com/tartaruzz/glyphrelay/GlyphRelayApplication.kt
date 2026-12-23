package com.tartaruzz.glyphrelay

import android.app.Application
import com.tartaruzz.glyphrelay.data.FileTransfer
import com.tartaruzz.glyphrelay.data.LibraryStore
import com.tartaruzz.glyphrelay.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

internal class GlyphRelayApplication : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings by lazy { SettingsStore(this) }
    val library by lazy { LibraryStore(this) }
    val transfer by lazy { FileTransfer(scope, library, settings) }

    /** App lock: true from a successful unlock until the app leaves the screen. Never stored. */
    val unlocked = MutableStateFlow(false)

    override fun onCreate() {
        super.onCreate()
        loadLibrary()
    }

    fun loadLibrary() {
        scope.launch {
            library.tryLoad() ?: return@launch
            // v0.1.0 kept its single rule and switch here. Both have been copied by now.
            settings.update { it }
            deleteSharedPreferences("poc_rule")
        }
    }
}
