package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.rtarik.pcm.model.PaletteColor
import kotlin.test.Test

/**
 * Side-by-side comparison of mixing results with old vs new parameters.
 * Not a real test — just prints results for visual inspection.
 */
class ParameterComparison {

    /** Default (unoptimised) dual sigmoid parameters — used as the "old" baseline. */
    private val oldParams = MixingParameters()

    private fun hex(c: Color): String {
        val argb = c.toArgb()
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return "#${r.toString(16).padStart(2, '0')}${g.toString(16).padStart(2, '0')}${b.toString(16).padStart(2, '0')}"
    }

    private fun mix(colors: List<Color>): Color? {
        val pc = colors.map { PaletteColor(it) }
        val parts = List(colors.size) { 1 }
        return SubtractiveMixer.mix(pc, parts)
    }

    data class TestCase(val label: String, val colors: List<Color>)

    @Test
    fun compare() {
        val cases = listOf(
            TestCase("Red+Blue (primary)", listOf(Color(0xFFE53935), Color(0xFF283593))),
            TestCase("Red+Blue (pure)", listOf(Color(0xFFFF0000), Color(0xFF0000FF))),
            TestCase("Red+Yellow (primary)", listOf(Color(0xFFE53935), Color(0xFFFDD835))),
            TestCase("Blue+Yellow (primary)", listOf(Color(0xFF283593), Color(0xFFFDD835))),
            TestCase("White+Black", listOf(Color(0xFFFFFFFF), Color(0xFF1A1A1A))),
            TestCase("Blue+White (primary)", listOf(Color(0xFF283593), Color(0xFFFFFFFF))),
            TestCase("Yellow+White (primary)", listOf(Color(0xFFFDD835), Color(0xFFFFFFFF))),
            TestCase("Red+Black (primary)", listOf(Color(0xFFE53935), Color(0xFF1A1A1A))),
            TestCase("10:1 White+Red tint", listOf(Color(0xFFFFFFFF), Color(0xFFE53935))),
            TestCase("10:1 White+Yellow tint", listOf(Color(0xFFFFFFFF), Color(0xFFFDD835))),
            TestCase("Crimson+Phthalo (oils)", listOf(Color(0xFF8D0001), Color(0xFF000F89))),
            TestCase("Watercolor Red+Blue", listOf(Color(0xFFD44242), Color(0xFF2541A2))),
            TestCase("Red+Blue+White (primary)", listOf(Color(0xFFE53935), Color(0xFF283593), Color(0xFFFFFFFF))),
        )

        fun pad(s: String, w: Int) = s + " ".repeat((w - s.length).coerceAtLeast(0))
        println("${pad("Mix", 30)}  ${pad("Old", 10)}  ${pad("New", 10)}")
        println("-".repeat(55))

        for (case in cases) {
            SpectralData.params = oldParams
            val oldResult = mix(case.colors)

            SpectralData.params = MixingParameters() // current (optimized)
            val newResult = mix(case.colors)

            println("${pad(case.label, 30)}  ${pad(oldResult?.let { hex(it) } ?: "null", 10)}  ${pad(newResult?.let { hex(it) } ?: "null", 10)}")
        }

        // Restore
        SpectralData.params = MixingParameters()
    }
}
