package com.tartaruzz.glyphrelay.fixture

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper

/**
 * Types a given text through the connection of a real keyboard, at a fixed pace and without corrections.
 * The device tests select it on an emulator. It runs in its own process, like every keyboard.
 */
class TestKeyboard : InputMethodService() {
    private val handler = Handler(Looper.getMainLooper())
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val delay = intent.getLongExtra("delay", 0)
            intent.getStringExtra("text").orEmpty().forEachIndexed { index, char ->
                handler.postDelayed({ currentInputConnection?.commitText(char.toString(), 1) }, index * delay)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(receiver, IntentFilter("$packageName.TYPE"), RECEIVER_EXPORTED)
    }

    override fun onDestroy() {
        unregisterReceiver(receiver)
        super.onDestroy()
    }
}
