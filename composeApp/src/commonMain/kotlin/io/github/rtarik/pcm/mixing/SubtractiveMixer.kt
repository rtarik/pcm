package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import io.github.rtarik.pcm.model.PaletteColor
import kotlin.math.pow

/**
 * Subtractive color mixing using weighted geometric mean in linear RGB.
 *
 * Paint pigments absorb light — mixing two pigments combines their absorptions
 * multiplicatively, which in linear RGB corresponds to a geometric mean of
 * reflectance values weighted by the ratio of parts.
 *
 * Blue + Yellow → Green because:
 *   Blue absorbs red/green-ish light, Yellow absorbs blue light →
 *   together they mostly reflect green.
 */
object SubtractiveMixer {

    private const val EPSILON = 0.005f

    /**
     * Mix [colors] in the given [parts] ratio using subtractive logic.
     * Returns null when total parts is zero (nothing to mix).
     */
    fun mix(colors: List<PaletteColor>, parts: List<Int>): Color? {
        require(colors.size == parts.size) { "colors and parts must have equal size" }

        val totalParts = parts.sum()
        if (totalParts == 0) return null

        val weights = parts.map { it.toFloat() / totalParts }

        // Weighted geometric mean per channel in linear RGB space.
        var rLog = 0f
        var gLog = 0f
        var bLog = 0f

        for (i in colors.indices) {
            val w = weights[i]
            if (w == 0f) continue

            val (rLin, gLin, bLin) = srgbToLinear(colors[i].color)

            rLog += w * ln(rLin.coerceAtLeast(EPSILON))
            gLog += w * ln(gLin.coerceAtLeast(EPSILON))
            bLog += w * ln(bLin.coerceAtLeast(EPSILON))
        }

        val rMixed = exp(rLog).coerceIn(0f, 1f)
        val gMixed = exp(gLog).coerceIn(0f, 1f)
        val bMixed = exp(bLog).coerceIn(0f, 1f)

        return linearToSrgb(rMixed, gMixed, bMixed)
    }

    // --- sRGB ↔ linear conversions (IEC 61966-2-1) ---

    private fun srgbToLinear(color: Color): Triple<Float, Float, Float> =
        Triple(
            srgbChannelToLinear(color.red),
            srgbChannelToLinear(color.green),
            srgbChannelToLinear(color.blue),
        )

    private fun srgbChannelToLinear(v: Float): Float =
        if (v <= 0.04045f) v / 12.92f
        else ((v + 0.055f) / 1.055f).pow(2.4f)

    private fun linearToSrgb(r: Float, g: Float, b: Float): Color =
        Color(
            red = linearChannelToSrgb(r),
            green = linearChannelToSrgb(g),
            blue = linearChannelToSrgb(b),
        )

    private fun linearChannelToSrgb(v: Float): Float =
        if (v <= 0.0031308f) (v * 12.92f).coerceIn(0f, 1f)
        else ((1.055f * v.pow(1f / 2.4f)) - 0.055f).coerceIn(0f, 1f)

    // kotlin.math.ln / exp operate on Double; thin Float wrappers
    private fun ln(x: Float): Float = kotlin.math.ln(x.toDouble()).toFloat()
    private fun exp(x: Float): Float = kotlin.math.exp(x.toDouble()).toFloat()
}
