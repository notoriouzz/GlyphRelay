package com.tartaruzz.glyphrelay.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.tartaruzz.glyphrelay.data.Accent
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    private fun contrast(a: Color, b: Color): Float {
        val (low, high) = listOf(a.luminance(), b.luminance()).sorted()
        return (high + 0.05f) / (low + 0.05f)
    }

    @Test
    fun everyAccentKeepsTextReadable() {
        for (accent in Accent.entries - Accent.DYNAMIC) for (dark in listOf(true, false)) {
            val t = accent.tokens(dark) { error("No wallpaper here") }
            val pairs = mapOf(
                "text" to (t.text to t.background), "text on header" to (t.text to t.header),
                "shortcut" to (t.accentText to t.background), "selected row" to (t.accentText to t.selectedTab),
                "selected replacement" to (t.replacement to t.selectedTab),
                "replacement" to (t.replacement to t.background), "secondary" to (t.secondary to t.background),
                "secondary on header" to (t.secondary to t.header), "tab" to (t.secondary to t.surface),
                "disabled selected row" to (t.secondary to t.selectedTab),
                "link" to (t.primary to t.background), "dialog button" to (t.primary to t.surface),
                "button" to (t.onPrimary to t.primary), "error" to (t.error to t.background),
            )
            for ((name, colors) in pairs) {
                val ratio = contrast(colors.first, colors.second)
                assertTrue("$accent dark=$dark $name is $ratio", ratio >= 4.5f)
            }
        }
    }
}
