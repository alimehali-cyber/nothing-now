package app.yal.fit

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.yal.fit.data.ThemeMode
import app.yal.fit.ui.theme.Palette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The two theme token tables: Midnight (the original dark sky) and Pretty
 * (white, ice blue, navy, burgundy). Semantic hues keep their family but
 * darken on Pretty so they stay legible on white.
 */
class ThemePaletteTest {

    @Test
    fun darkIsTheOriginalNightSky() {
        Palette.apply(ThemeMode.DARK)
        assertFalse(Palette.isLight)
        assertEquals(Color(0xFF060A12), Palette.night)
        assertEquals(Color(0xFF5FE3B4), Palette.accent)
        assertEquals(Color(0xFFF3F7FC), Palette.text)
        assertEquals(Color(0xFFFFFFFF), Palette.dockSelectedStart)
        assertEquals(22.dp, Palette.cardPadding)
    }

    @Test
    fun prettyIsLightWithBurgundyIceNavyAndWhite() {
        Palette.apply(ThemeMode.PRETTY)
        assertTrue(Palette.isLight)
        assertEquals(Color(0xFFFFFFFF), Palette.pageTop)
        assertEquals(Color(0xFF10234B), Palette.text)
        assertEquals(Color(0xFF7F1233), Palette.accent)
        assertEquals(Color(0xFF1B3A6B), Palette.accentSecondary)
        assertEquals(Color(0xFF8E1B3F), Palette.dockSelectedStart)
        assertEquals(Color(0xFF16336B), Palette.dockSelectedEnd)
        assertEquals(Color(0xFFFFFFFF), Palette.onDockSelected)
        assertEquals(26.dp, Palette.cardPadding)
        Palette.apply(ThemeMode.DARK)
    }
}
