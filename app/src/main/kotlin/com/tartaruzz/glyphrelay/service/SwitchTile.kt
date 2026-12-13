package com.tartaruzz.glyphrelay.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.tartaruzz.glyphrelay.GlyphRelayApplication
import com.tartaruzz.glyphrelay.MainActivity
import com.tartaruzz.glyphrelay.R
import com.tartaruzz.glyphrelay.inChosenLanguage

/** The same switch as in the overview. Without accessibility access it opens the app, which explains the setup. */
class SwitchTile : TileService() {
    private val settings get() = (application as GlyphRelayApplication).settings

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.inChosenLanguage())

    override fun onStartListening() = show()

    override fun onClick() {
        if (ExpansionService.bound.value) {
            settings.update { it.copy(enabled = !it.enabled) }
            show()
        } else {
            openApp()
        }
    }

    private fun show() {
        val bound = ExpansionService.bound.value
        val active = bound && settings.state.value.enabled
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            subtitle = getString(if (active) R.string.active else if (bound) R.string.inactive else R.string.tile_setup)
            updateTile()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
        } else {
            startActivityAndCollapse(intent)
        }
    }
}
