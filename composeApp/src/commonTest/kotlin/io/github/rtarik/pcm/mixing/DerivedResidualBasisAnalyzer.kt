package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.test.Test

class DerivedResidualBasisAnalyzer {

    private data class CachedSpectralColor(
        val mixSpace: DoubleArray,
        val reflectance: DoubleArray,
        val darkChromaticWeight: Double,
        val reflectanceLuminance: Double,
        val complementaryProfile: SpectralData.ComplementaryMixProfile,
    )

    private data class Contribution(
        val label: String,
        val weight: Double,
        val deltaE: Double,
        val predicted: String,
        val target: String,
    )

    private class BasisAccumulator(
        private val name: String,
        private val centreResidual: Boolean = false,
    ) {
        private val weightedResidual = DoubleArray(SpectralData.N / 2)
        private var totalWeight = 0.0
        private val contributions = mutableListOf<Contribution>()

        fun add(
            sample: GroundTruthDataset.MixSample,
            weight: Double,
            deltaE: Double,
            residual: DoubleArray,
            predicted: Color,
        ) {
            if (weight <= 1e-8) return
            totalWeight += weight
            for (index in residual.indices) {
                weightedResidual[index] += weight * residual[index]
            }
            contributions += Contribution(
                label = "${sample.palette}/${sample.label}",
                weight = weight,
                deltaE = deltaE,
                predicted = hex(predicted),
                target = hex(sample.target),
            )
        }

        fun print() {
            if (totalWeight <= 1e-8) {
                println("=== $name ===")
                println("No contributing samples.")
                println()
                return
            }

            val averaged = DoubleArray(weightedResidual.size) { index -> weightedResidual[index] / totalWeight }
            val shaped = if (!centreResidual) averaged else {
                val mean = averaged.average()
                DoubleArray(averaged.size) { index -> averaged[index] - mean }
            }
            val smoothed = smoothResidual(shaped, passes = 2)
            val maxAbs = smoothed.maxOf { abs(it) }.coerceAtLeast(1e-8)
            val normalised = DoubleArray(smoothed.size) { index -> smoothed[index] / maxAbs }

            println("=== $name ===")
            println("Total weight: ${fmt4(totalWeight)}")
            println("Top contributors:")
            contributions
                .sortedByDescending { it.weight }
                .take(10)
                .forEach { contribution ->
                    println(
                        "  weight=${fmt4(contribution.weight)}  ΔE=${fmt4(contribution.deltaE)}  " +
                            "${contribution.predicted} -> ${contribution.target}  ${contribution.label}",
                    )
                }
            println()
            println("$name = doubleArrayOf(")
            normalised.forEachIndexed { index, value ->
                val suffix = if (index == normalised.lastIndex) "" else ","
                println("    ${fmt6(value)}$suffix")
            }
            println(")")
            println()
        }
    }

    @Test
    fun analyze() {
        val originalParams = SpectralData.params
        val params = MixingParameters()
        SpectralData.params = params

        val cache = mutableMapOf<Int, CachedSpectralColor>()
        val violetBasis = BasisAccumulator("LEARNED_VIOLET_KS_RESIDUAL_BASIS", centreResidual = true)
        val darkVioletBasis = BasisAccumulator("LEARNED_DARK_VIOLET_KS_RESIDUAL_BASIS")

        for (sample in GroundTruthDataset.samples) {
            if (sample.inputs.size < 2) continue

            val prepared = Array(sample.inputs.size) { index ->
                prepareColor(sample.inputs[index], cache)
            }
            val parts = IntArray(sample.inputs.size) { 1 }
            val predictedReflectance = SpectralData.mixPreparedReflectance(
                mixSpaces = Array(prepared.size) { index -> prepared[index].mixSpace },
                reflectances = Array(prepared.size) { index -> prepared[index].reflectance },
                darkChromaticWeights = DoubleArray(prepared.size) { index -> prepared[index].darkChromaticWeight },
                reflectanceLuminances = DoubleArray(prepared.size) { index -> prepared[index].reflectanceLuminance },
                complementaryProfiles = Array(prepared.size) { index -> prepared[index].complementaryProfile },
                parts = parts,
            ) ?: continue

            val predictedColor = SpectralData.reflectanceToColor(predictedReflectance)
            val deltaE = deltaE(predictedColor, sample.target)
            val targetReflectance = SpectralData.colorToReflectance(sample.target).copyOf()
            val residual = DoubleArray(predictedReflectance.size) { index ->
                reflectanceToKs(targetReflectance[index]) - reflectanceToKs(predictedReflectance[index])
            }

            val opponentStress = SpectralData.opponentMixStress(
                complementaryProfiles = Array(prepared.size) { index -> prepared[index].complementaryProfile },
                parts = parts,
            )
            val darkStress = SpectralData.darkChromaticMixStress(
                darkChromaticWeights = DoubleArray(prepared.size) { index -> prepared[index].darkChromaticWeight },
                parts = parts,
            )
            val targetMagenta = sample.target.red > sample.target.green && sample.target.blue > sample.target.green

            violetBasis.add(
                sample = sample,
                weight = if (!targetMagenta) 0.0 else {
                    deltaE * opponentStress.violet * opponentStress.violet * (1.0 - darkStress).coerceIn(0.0, 1.0)
                },
                deltaE = deltaE,
                residual = residual,
                predicted = predictedColor,
            )
            darkVioletBasis.add(
                sample = sample,
                weight = deltaE * sqrt((opponentStress.violet * darkStress).coerceIn(0.0, 1.0)),
                deltaE = deltaE,
                residual = residual,
                predicted = predictedColor,
            )
        }

        violetBasis.print()
        darkVioletBasis.print()

        SpectralData.params = originalParams
    }

    private fun prepareColor(
        color: Color,
        colorCache: MutableMap<Int, CachedSpectralColor>,
    ): CachedSpectralColor {
        val argb = color.toArgb()
        return colorCache.getOrPut(argb) {
            val reflectance = SpectralData.colorToReflectance(color).copyOf()
            CachedSpectralColor(
                mixSpace = SpectralData.colorToMixSpace(color).copyOf(),
                reflectance = reflectance,
                darkChromaticWeight = SpectralData.colorDarkChromaticWeight(color),
                reflectanceLuminance = SpectralData.reflectanceLuminance(reflectance),
                complementaryProfile = SpectralData.colorComplementaryProfile(color),
            )
        }
    }

    private fun srgbToLinear(v: Float): Double {
        val d = v.toDouble()
        return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
    }

    private fun reflectanceToKs(reflectance: Double): Double {
        val r = reflectance.coerceIn(1e-6, 1.0)
        return ((1.0 - r) * (1.0 - r)) / (2.0 * r)
    }

    private fun colorToXyz(c: Color): DoubleArray {
        val r = srgbToLinear(c.red)
        val g = srgbToLinear(c.green)
        val b = srgbToLinear(c.blue)
        return doubleArrayOf(
            0.4123907992659593 * r + 0.3575843393838777 * g + 0.1804807884018343 * b,
            0.21263900587151033 * r + 0.7151686787677553 * g + 0.07219231536073373 * b,
            0.019330818715591832 * r + 0.11919477979462595 * g + 0.9505321522496605 * b,
        )
    }

    private fun xyzToLab(xyz: DoubleArray): DoubleArray {
        fun f(t: Double): Double = if (t > 0.008856) cbrt(t) else 7.787 * t + 16.0 / 116.0
        val fx = f(xyz[0] / 0.95047)
        val fy = f(xyz[1] / 1.00000)
        val fz = f(xyz[2] / 1.08883)
        return doubleArrayOf(116.0 * fy - 16.0, 500.0 * (fx - fy), 200.0 * (fy - fz))
    }

    private fun deltaE(a: Color, b: Color): Double {
        val labA = xyzToLab(colorToXyz(a))
        val labB = xyzToLab(colorToXyz(b))
        val dL = labA[0] - labB[0]
        val da = labA[1] - labB[1]
        val db = labA[2] - labB[2]
        return sqrt(dL * dL + da * da + db * db)
    }

    companion object {
        private fun fmt4(v: Double): String {
            val scaled = (v * 10000).roundToInt()
            val intPart = scaled / 10000
            val fracPart = (scaled % 10000).let { if (it < 0) -it else it }
            return "$intPart.${fracPart.toString().padStart(4, '0')}"
        }

        private fun fmt6(v: Double): String {
            val scaled = (v * 1000000).roundToInt()
            val intPart = scaled / 1000000
            val fracPart = (scaled % 1000000).let { if (it < 0) -it else it }
            return "$intPart.${fracPart.toString().padStart(6, '0')}"
        }

        private fun hex(c: Color): String {
            val argb = c.toArgb()
            val r = (argb shr 16) and 0xFF
            val g = (argb shr 8) and 0xFF
            val b = argb and 0xFF
            return "#${r.toString(16).padStart(2, '0')}${g.toString(16).padStart(2, '0')}${b.toString(16).padStart(2, '0')}"
        }

        private fun smoothResidual(values: DoubleArray, passes: Int): DoubleArray {
            var current = values.copyOf()
            repeat(passes.coerceAtLeast(0)) {
                current = DoubleArray(current.size) { index ->
                    when (index) {
                        0 -> (2.0 * current[index] + current[index + 1]) / 3.0
                        current.lastIndex -> (current[index - 1] + 2.0 * current[index]) / 3.0
                        else -> (current[index - 1] + 2.0 * current[index] + current[index + 1]) / 4.0
                    }
                }
            }
            return current
        }
    }
}
