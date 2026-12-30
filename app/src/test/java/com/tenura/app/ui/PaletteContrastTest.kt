package com.tenura.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.tenura.app.ui.theme.DarkPalette
import com.tenura.app.ui.theme.LightPalette
import com.tenura.app.ui.theme.Palette
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every important text/background pair must meet WCAG AA (4.5:1) in both light and dark themes. */
class PaletteContrastTest {

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return maxOf(la, lb).toDouble() / minOf(la, lb).toDouble()
    }

    private fun check(p: Palette) {
        val pairs = listOf(
            "ink/card" to (p.ink to p.card),
            "ink/background" to (p.ink to p.background),
            "muted/card" to (p.muted to p.card),
            "muted/background" to (p.muted to p.background),
            "tealLink/card" to (p.tealLink to p.card),
            "tealLink/tealTint" to (p.tealLink to p.tealTint),
            "brassText/card" to (p.brassText to p.card),
            "brassText/brassTint" to (p.brassText to p.brassTint),
            "success" to (p.successText to p.successTint),
            "danger" to (p.dangerText to p.dangerTint),
            "tealDeep/brass" to (p.tealDeep to p.brass),
            "white/teal" to (Color.White to p.teal),
            "ink/chatBubble" to (p.ink to p.chatBubble),
        )
        pairs.forEach { (name, colors) ->
            val ratio = contrast(colors.first, colors.second)
            assertTrue("${if (p.isDark) "Dark" else "Light"} $name contrast is $ratio", ratio >= 4.5)
        }
    }

    @Test fun lightPaletteIsReadable() = check(LightPalette)

    @Test fun darkPaletteIsReadable() = check(DarkPalette)
}
