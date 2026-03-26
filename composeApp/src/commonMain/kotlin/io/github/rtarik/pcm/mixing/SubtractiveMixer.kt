package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import io.github.rtarik.pcm.model.PaletteColor
/**
 * Subtractive color mixing using Kubelka-Munk K/S averaging.
 *
 * Each sRGB colour is upsampled to a pigment-like spectral reflectance curve,
 * converted to K/S absorption values, remapped into effective concentrations,
 * and then converted back to sRGB.
 *
 * This spectral approach correctly produces green when mixing blue and yellow —
 * something that 3-channel RGB/CMY models cannot do because they lose the
 * wavelength-by-wavelength overlap information.
 *
 * Absorption (K) values are combined using a power mean with exponent < 1,
 * which softens the compounding of absorption and produces brighter, more
 * realistic secondary colours (e.g. a visible purple from red + blue instead
 * of a muddy near-black).
 */
object SubtractiveMixer {

    /** Small guard value to avoid 0^p issues. */
    internal const val EPSILON = 1e-12

    /**
     * Mix [colors] in the given [parts] ratio using subtractive logic.
     * Returns null when total parts is zero (nothing to mix).
     */
    fun mix(colors: List<PaletteColor>, parts: List<Int>): Color? {
        require(colors.size == parts.size) { "colors and parts must have equal size" }

        val activeIndices = parts.indices.filter { parts[it] > 0 }
        if (activeIndices.isEmpty()) return null
        // Preserve the original swatch exactly when there is no actual mixing.
        if (activeIndices.size == 1) return colors[activeIndices.first()].color

        val mixSpaces = Array(colors.size) { index ->
            SpectralData.colorToMixSpace(colors[index].color)
        }
        val reflectances = Array(colors.size) { index ->
            SpectralData.colorToReflectance(colors[index].color)
        }
        val darkChromaticWeights = DoubleArray(colors.size) { index ->
            SpectralData.colorDarkChromaticWeight(colors[index].color)
        }
        val reflectanceLuminances = DoubleArray(colors.size) { index ->
            SpectralData.reflectanceLuminance(reflectances[index])
        }
        val complementaryProfiles = Array(colors.size) { index ->
            SpectralData.colorComplementaryProfile(colors[index].color)
        }
        val physicalMix = SpectralData.mixPreparedToColor(
            mixSpaces = mixSpaces,
            reflectances = reflectances,
            darkChromaticWeights = darkChromaticWeights,
            reflectanceLuminances = reflectanceLuminances,
            complementaryProfiles = complementaryProfiles,
            parts = IntArray(parts.size) { index -> parts[index] },
        )
        val learnedBlend = SpectralData.params.learnedMixerBlend
        if (physicalMix == null || learnedBlend <= 0.0) return physicalMix

        return LearnedMixerModel.predictBlended(
            colors = colors,
            parts = parts,
            physical = physicalMix,
            blend = learnedBlend,
        ) ?: physicalMix
    }
}
