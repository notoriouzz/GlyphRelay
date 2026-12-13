package com.tartaruzz.glyphrelay

import android.content.Context
import android.content.res.Configuration

/** Applies the language chosen in the app. This works the same on every supported Android version. */
internal fun Context.inChosenLanguage(): Context {
    val settings = (applicationContext as GlyphRelayApplication).settings.state.value
    if (settings.language.isEmpty()) return this
    return createConfigurationContext(Configuration().apply { setLocale(settings.locale) })
}
