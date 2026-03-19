package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.rtarik.pcm.model.PaletteColor
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SubtractiveMixerTest {

    private val blue = PaletteColor(Color(0xFF283593))   // Ultramarine Blue
    private val yellow = PaletteColor(Color(0xFFFDD835)) // Cadmium Yellow Medium
    private val white = PaletteColor(Color(0xFFFFFFFF))  // Titanium White
    private val black = PaletteColor(Color(0xFF1A1A1A))  // Ivory Black
    private val red = PaletteColor(Color(0xFFE53935))    // Cadmium Red Medium

    @Test
    fun zeroPartsReturnsNull() {
        assertNull(SubtractiveMixer.mix(listOf(blue, yellow), listOf(0, 0)))
    }

    @Test
    fun singleColorReturnsSameColor() {
        val result = SubtractiveMixer.mix(listOf(red), listOf(3))
        assertNotNull(result)
        assertColorsClose(red.color, result, tolerance = 2)
    }

    @Test
    fun blueAndYellowMakeGreen() {
        val result = SubtractiveMixer.mix(listOf(blue, yellow), listOf(1, 1))
        assertNotNull(result)
        val argb = result.toArgb()
        val g = (argb shr 8) and 0xFF
        val r = (argb shr 16) and 0xFF
        val b = argb and 0xFF
        // Green channel should dominate
        assertTrue(g > r, "Green ($g) should be greater than Red ($r)")
        assertTrue(g > b, "Green ($g) should be greater than Blue ($b)")
    }

    @Test
    fun addingWhiteLightens() {
        val pure = SubtractiveMixer.mix(listOf(blue), listOf(1))!!
        val tinted = SubtractiveMixer.mix(listOf(blue, white), listOf(1, 1))!!
        val pureLum = luminance(pure)
        val tintedLum = luminance(tinted)
        assertTrue(tintedLum > pureLum, "Tinted ($tintedLum) should be lighter than pure ($pureLum)")
    }

    @Test
    fun addingBlackDarkens() {
        val pure = SubtractiveMixer.mix(listOf(blue), listOf(1))!!
        val shaded = SubtractiveMixer.mix(listOf(blue, black), listOf(1, 1))!!
        val pureLum = luminance(pure)
        val shadedLum = luminance(shaded)
        assertTrue(shadedLum < pureLum, "Shaded ($shadedLum) should be darker than pure ($pureLum)")
    }

    private fun luminance(c: Color): Float =
        0.299f * c.red + 0.587f * c.green + 0.114f * c.blue

    private fun assertColorsClose(expected: Color, actual: Color, tolerance: Int) {
        val eArgb = expected.toArgb()
        val aArgb = actual.toArgb()
        val dr = kotlin.math.abs(((eArgb shr 16) and 0xFF) - ((aArgb shr 16) and 0xFF))
        val dg = kotlin.math.abs(((eArgb shr 8) and 0xFF) - ((aArgb shr 8) and 0xFF))
        val db = kotlin.math.abs((eArgb and 0xFF) - (aArgb and 0xFF))
        assertTrue(
            dr <= tolerance && dg <= tolerance && db <= tolerance,
            "Colors differ by ($dr,$dg,$db), tolerance=$tolerance",
        )
    }
}
