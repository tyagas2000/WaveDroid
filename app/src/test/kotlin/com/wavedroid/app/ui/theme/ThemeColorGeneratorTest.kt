package com.wavedroid.app.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ThemeColorGeneratorTest {

    @Test
    fun `rgbToHsl and hslToArgb round-trip cleanly`() {
        val seed = 0xFF1E88E5L
        val (h, s, l) = ThemeColorGenerator.rgbToHsl(seed)
        val reconstructed = ThemeColorGenerator.hslToArgb(h, s, l)
        assertEquals(0xFFL, (reconstructed ushr 24) and 0xFFL)
        assertTrue(abs(((reconstructed shr 16) and 0xFFL) - ((seed shr 16) and 0xFFL)) <= 2L)
        assertTrue(abs(((reconstructed shr 8) and 0xFFL) - ((seed shr 8) and 0xFFL)) <= 2L)
        assertTrue(abs((reconstructed and 0xFFL) - (seed and 0xFFL)) <= 2L)
    }

    @Test
    fun `generateDarkPalette respects AMOLED black background and differs from light palette`() {
        val seed = 0xFF7E57C2L
        val dark = ThemeColorGenerator.generateDarkPalette(seed, amoled = false)
        val amoled = ThemeColorGenerator.generateDarkPalette(seed, amoled = true)
        val light = ThemeColorGenerator.generateLightPalette(seed)

        assertEquals(0xFF000000L, amoled.background)
        assertEquals(0xFF000000L, amoled.surface)
        assertNotEquals(0xFF000000L, dark.background)
        assertNotEquals(dark.primary, light.primary)
        assertEquals(0xFFFFFFFFL, light.surface)
    }

    @Test
    fun `parseHexColor and formatHexColor handle 6-char, 8-char, and invalid inputs`() {
        assertEquals(0xFF1E88E5L, ThemeColorGenerator.parseHexColor("#1E88E5"))
        assertEquals(0xFF1E88E5L, ThemeColorGenerator.parseHexColor("1e88e5"))
        assertEquals(0xFF00897BL, ThemeColorGenerator.parseHexColor("8000897B"))
        assertNull(ThemeColorGenerator.parseHexColor("#XYZ123"))
        assertNull(ThemeColorGenerator.parseHexColor("123"))
        assertEquals("#C62828", ThemeColorGenerator.formatHexColor(ThemeColorGenerator.DEFAULT_ACCENT_ARGB))
    }
}
