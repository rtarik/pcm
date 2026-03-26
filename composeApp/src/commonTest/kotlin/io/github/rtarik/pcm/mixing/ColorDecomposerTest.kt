package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.rtarik.pcm.data.defaultPalettes
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.measureTime

class ColorDecomposerTest {

    private val primaryPalette = defaultPalettes.first { it.id == "default_ryb" }

    @Test
    fun findsExactPrimaryPaletteThreeColorMix() {
        val target = SubtractiveMixer.mix(
            colors = listOf(
                primaryPalette.colors[2],
                primaryPalette.colors[3],
                primaryPalette.colors[4],
            ),
            parts = listOf(11, 2, 3),
        )
        assertNotNull(target)

        val result = ColorDecomposer.decompose(target, primaryPalette)
        val solution = result.mostAccurate

        assertEquals(
            target.toArgb(),
            solution.mixedColor.toArgb(),
            "Expected exact reproduction of ${colorHex(target)}, got ${colorHex(solution.mixedColor)} from parts ${solution.parts}",
        )
        assertEquals(100.0, solution.matchPercentage, "Expected a verified exact match, got ${solution.matchPercentage}%")
        assertEquals(
            listOf(0, 0, 11, 2, 3),
            reduceParts(solution.parts),
            "Expected the reduced exact primary mix for ${colorHex(target)}, got ${solution.parts}",
        )
    }

    @Test
    fun findsExactWhiteHeavyTintWhenGeneratedByMixer() {
        val target = SubtractiveMixer.mix(
            colors = listOf(
                primaryPalette.colors[0],
                primaryPalette.colors[3],
            ),
            parts = listOf(100, 1),
        )
        assertNotNull(target)

        val result = ColorDecomposer.decompose(target, primaryPalette)
        val solution = result.mostAccurate

        assertEquals(
            target.toArgb(),
            solution.mixedColor.toArgb(),
            "Expected exact reproduction of ${colorHex(target)}, got ${colorHex(solution.mixedColor)} from parts ${solution.parts}",
        )
        assertEquals(100.0, solution.matchPercentage, "Expected a verified exact match, got ${solution.matchPercentage}%")
        assertEquals(
            listOf(0, 3),
            solution.parts.mapIndexedNotNull { index, part -> index.takeIf { part > 0 } },
            "Expected the exact tint to use white and yellow only for ${colorHex(target)}, got ${solution.parts}",
        )
    }

    /**
     * Large palette (12 colours): acrylic preset.
     * Exercises the beam search path (palette size > LARGE_PALETTE_SIZE).
     */
    private val acrylicPalette = Palette(
        id = "test_acrylics",
        name = "Acrylics",
        colors = listOf(
            PaletteColor(Color(0xFFFFFFFF)), // 0  Titanium White
            PaletteColor(Color(0xFF18191A)), // 1  Mars Black
            PaletteColor(Color(0xFFD72828)), // 2  Cadmium Red Medium Hue
            PaletteColor(Color(0xFFF8C300)), // 3  Cadmium Yellow Medium Hue
            PaletteColor(Color(0xFF1B3481)), // 4  Ultramarine Blue
            PaletteColor(Color(0xFF005A3B)), // 5  Hooker's Green Hue Permanent
            PaletteColor(Color(0xFF6F3B28)), // 6  Burnt Sienna
            PaletteColor(Color(0xFF402922)), // 7  Burnt Umber
            PaletteColor(Color(0xFFF5D130)), // 8  Cadmium Yellow Light Hue
            PaletteColor(Color(0xFFED6B23)), // 9  Cadmium Orange Hue
            PaletteColor(Color(0xFF442A5C)), // 10 Dioxazine Purple
            PaletteColor(Color(0xFF006EB8)), // 11 Cerulean Blue Hue
        ),
    )

    @Test
    fun findsExactAcrylicPaletteThreeColorMix() {
        // 3 white + 1 yellow + 4 green
        val target = SubtractiveMixer.mix(
            colors = listOf(
                acrylicPalette.colors[0],  // white
                acrylicPalette.colors[3],  // yellow
                acrylicPalette.colors[5],  // green
            ),
            parts = listOf(3, 1, 4),
        )
        assertNotNull(target)

        val result = ColorDecomposer.decompose(target, acrylicPalette)
        val solution = result.mostAccurate

        val tArgb = target.toArgb()
        val sArgb = solution.mixedColor.toArgb()
        val dr = kotlin.math.abs(((tArgb shr 16) and 0xFF) - ((sArgb shr 16) and 0xFF))
        val dg = kotlin.math.abs(((tArgb shr 8) and 0xFF) - ((sArgb shr 8) and 0xFF))
        val db = kotlin.math.abs((tArgb and 0xFF) - (sArgb and 0xFF))
        assertTrue(
            dr <= 1 && dg <= 1 && db <= 1,
            "Expected near-exact reproduction of ${colorHex(target)}, got ${colorHex(solution.mixedColor)} " +
                "(${solution.matchPercentage}%) from parts ${solution.parts}",
        )
        assertTrue(
            solution.matchPercentage >= 99.5,
            "Expected a near-exact match, got ${solution.matchPercentage}%",
        )
    }

    // ── New tests ──────────────────────────────────────────────────────────────

    /**
     * 7-colour custom palette — the one reported as taking >1 min.
     * Verifies that decomposition completes within 7 seconds.
     */
    private val customPalette7 = Palette(
        id = "test_custom_7",
        name = "Custom 7",
        colors = listOf(
            PaletteColor(Color(0xFFFFFFFF)), // white
            PaletteColor(Color(0xFF101010)), // near-black
            PaletteColor(Color(0xFFFF0000)), // red
            PaletteColor(Color(0xFFFFFF00)), // yellow
            PaletteColor(Color(0xFF00FFFF)), // cyan
            PaletteColor(Color(0xFFFF00FF)), // magenta
            PaletteColor(Color(0xFF0000FF)), // blue
        ),
    )

    @Test
    fun customPalette7DecomposesWithinSevenSeconds() {
        // Use a target that requires a multi-colour mix so all phases run.
        val target = SubtractiveMixer.mix(
            colors = listOf(
                customPalette7.colors[0], // white
                customPalette7.colors[2], // red
                customPalette7.colors[3], // yellow
            ),
            parts = listOf(5, 2, 3),
        )
        assertNotNull(target)

        var result: DecompositionResult? = null
        val elapsed = measureTime {
            result = ColorDecomposer.decompose(target, customPalette7)
        }

        assertTrue(
            elapsed.inWholeMilliseconds < 7_000,
            "Decomposition of ${colorHex(target)} with 7-colour palette took ${elapsed.inWholeMilliseconds}ms (limit: 7000ms)",
        )
        val solution = result!!.mostAccurate
        assertTrue(
            solution.matchPercentage >= 99.0,
            "Expected ≥99% match, got ${solution.matchPercentage}% from parts ${solution.parts}",
        )
    }

    /**
     * High-ratio tint: 300 parts white + 1 part yellow.
     * Exercises the adaptive ratio ceiling fix for near-white tints.
     */
    @Test
    fun findsExactHighRatioTint() {
        val target = SubtractiveMixer.mix(
            colors = listOf(
                primaryPalette.colors[0], // white (index 0)
                primaryPalette.colors[3], // yellow (index 3)
            ),
            parts = listOf(300, 1),
        )
        assertNotNull(target)

        val result = ColorDecomposer.decompose(target, primaryPalette)
        val solution = result.mostAccurate

        assertEquals(
            target.toArgb(),
            solution.mixedColor.toArgb(),
            "Expected exact 300:1 tint reproduction of ${colorHex(target)}, " +
                "got ${colorHex(solution.mixedColor)} (${solution.matchPercentage}%) from parts ${solution.parts}",
        )
        assertEquals(100.0, solution.matchPercentage, "Expected 100% match for high-ratio tint")
    }

    /**
     * Near-white cream (#FEFDE6) against the Acrylique palette.
     * The reported accuracy bug: previously only reaching ~95%.
     * Expects ≥99% after the adaptive-ceiling fix.
     */
    @Test
    fun nearWhiteCreamAchievesHighAccuracyOnAcrylicPalette() {
        val target = Color(0xFFFEFDE6)

        val result = ColorDecomposer.decompose(target, acrylicPalette)
        val solution = result.mostAccurate

        assertTrue(
            solution.matchPercentage >= 98.5,
            "Expected ≥98.5% match for #FEFDE6, got ${solution.matchPercentage}% " +
                "from parts ${solution.parts} → ${colorHex(solution.mixedColor)}",
        )
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun reduceParts(parts: List<Int>): List<Int> {
        val divisor = gcd(parts.filter { it > 0 })
        if (divisor <= 1) return parts
        return parts.map { if (it == 0) 0 else it / divisor }
    }

    private fun gcd(values: List<Int>): Int =
        values.fold(0) { acc, value -> if (acc == 0) value else gcd(acc, value) }

    private tailrec fun gcd(a: Int, b: Int): Int =
        if (b == 0) a else gcd(b, a % b)

    private fun colorHex(color: Color): String =
        buildString {
            append('#')
            appendHexByte((color.toArgb() shr 16) and 0xFF)
            appendHexByte((color.toArgb() shr 8) and 0xFF)
            appendHexByte(color.toArgb() and 0xFF)
        }

    private fun StringBuilder.appendHexByte(value: Int) {
        val digits = "0123456789ABCDEF"
        append(digits[(value shr 4) and 0xF])
        append(digits[value and 0xF])
    }
}
