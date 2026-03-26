package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.test.Test

/**
 * Coordinate-descent optimizer that tunes [MixingParameters] against the
 * [GroundTruthDataset] by minimizing weighted mean Delta E (CIELAB).
 *
 * Run the [optimize] test.  It prints the best parameter set found and the
 * mean / max Delta E achieved.  Copy the printed parameters into
 * [MixingParameters] default values.
 *
 * Category weights ensure the optimizer prioritises chromatic mixing accuracy
 * over trivially-easy identity and neutral samples.
 */
class ParameterOptimizer {

    // ── Formatting helpers (KMP has no String.format) ─────────────────────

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

    private fun fmtParam(v: Double): String =
        if (abs(v) in 0.001..1000.0) fmt6(v) else v.toString()

    private fun hex(c: Color): String {
        val argb = c.toArgb()
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return "#${r.toString(16).padStart(2, '0')}${g.toString(16).padStart(2, '0')}${b.toString(16).padStart(2, '0')}"
    }

    // ── CIELAB Delta E ────────────────────────────────────────────────────

    private fun srgbToLinear(v: Float): Double {
        val d = v.toDouble()
        return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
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

    // ── Category weights ──────────────────────────────────────────────────

    private fun categoryWeight(category: String): Double = when (category) {
        "identity" -> 0.1
        "neutral"  -> 0.5
        "white_tint" -> 1.5
        "black_shade" -> 1.0
        "chromatic" -> 3.0
        "cross_palette" -> 3.0
        "three_color" -> 2.0
        else -> 1.0
    }

    // ── Parameter definitions with constrained ranges ─────────────────────

    private enum class SearchScale { LINEAR, LOG }

    private data class ParamDef(
        val name: String,
        val get: (MixingParameters) -> Double,
        val set: (MixingParameters, Double) -> MixingParameters,
        val lo: Double,
        val hi: Double,
        val scale: SearchScale = SearchScale.LINEAR,
    )

    private fun basisResidualParamDef(
        name: String,
        get: (MixingParameters) -> Double,
        set: (MixingParameters, Double) -> MixingParameters,
    ) = ParamDef(name, get, set, -1.0, 1.0)

    private val basisResidualParamDefs = listOf(
        basisResidualParamDef("basisCBlueResidual", { it.basisCBlueResidual }, { p, v -> p.copy(basisCBlueResidual = v) }),
        basisResidualParamDef("basisCGreenResidual", { it.basisCGreenResidual }, { p, v -> p.copy(basisCGreenResidual = v) }),
        basisResidualParamDef("basisCRedResidual", { it.basisCRedResidual }, { p, v -> p.copy(basisCRedResidual = v) }),
        basisResidualParamDef("basisMBlueResidual", { it.basisMBlueResidual }, { p, v -> p.copy(basisMBlueResidual = v) }),
        basisResidualParamDef("basisMGreenResidual", { it.basisMGreenResidual }, { p, v -> p.copy(basisMGreenResidual = v) }),
        basisResidualParamDef("basisMRedResidual", { it.basisMRedResidual }, { p, v -> p.copy(basisMRedResidual = v) }),
        basisResidualParamDef("basisYBlueResidual", { it.basisYBlueResidual }, { p, v -> p.copy(basisYBlueResidual = v) }),
        basisResidualParamDef("basisYGreenResidual", { it.basisYGreenResidual }, { p, v -> p.copy(basisYGreenResidual = v) }),
        basisResidualParamDef("basisYRedResidual", { it.basisYRedResidual }, { p, v -> p.copy(basisYRedResidual = v) }),
        basisResidualParamDef("basisRBlueResidual", { it.basisRBlueResidual }, { p, v -> p.copy(basisRBlueResidual = v) }),
        basisResidualParamDef("basisRGreenResidual", { it.basisRGreenResidual }, { p, v -> p.copy(basisRGreenResidual = v) }),
        basisResidualParamDef("basisRRedResidual", { it.basisRRedResidual }, { p, v -> p.copy(basisRRedResidual = v) }),
        basisResidualParamDef("basisGBlueResidual", { it.basisGBlueResidual }, { p, v -> p.copy(basisGBlueResidual = v) }),
        basisResidualParamDef("basisGGreenResidual", { it.basisGGreenResidual }, { p, v -> p.copy(basisGGreenResidual = v) }),
        basisResidualParamDef("basisGRedResidual", { it.basisGRedResidual }, { p, v -> p.copy(basisGRedResidual = v) }),
        basisResidualParamDef("basisBBlueResidual", { it.basisBBlueResidual }, { p, v -> p.copy(basisBBlueResidual = v) }),
        basisResidualParamDef("basisBGreenResidual", { it.basisBGreenResidual }, { p, v -> p.copy(basisBGreenResidual = v) }),
        basisResidualParamDef("basisBRedResidual", { it.basisBRedResidual }, { p, v -> p.copy(basisBRedResidual = v) }),
    )

    private val frozenParamDefs = listOf(
        ParamDef(
            "learnedMixerBlend",
            { it.learnedMixerBlend },
            { p, v -> p.copy(learnedMixerBlend = v) },
            0.0,
            1.0,
        ),
        ParamDef(
            "derivedVioletMixResidualScale",
            { it.derivedVioletMixResidualScale },
            { p, v -> p.copy(derivedVioletMixResidualScale = v) },
            0.0,
            0.15,
        ),
        ParamDef(
            "derivedDarkVioletMixResidualScale",
            { it.derivedDarkVioletMixResidualScale },
            { p, v -> p.copy(derivedDarkVioletMixResidualScale = v) },
            0.0,
            0.20,
        ),
        ParamDef(
            "derivedGreenMixResidualScale",
            { it.derivedGreenMixResidualScale },
            { p, v -> p.copy(derivedGreenMixResidualScale = v) },
            0.0,
            0.25,
        ),
        ParamDef(
            "opponentPairBasisBlend",
            { it.opponentPairBasisBlend },
            { p, v -> p.copy(opponentPairBasisBlend = v) },
            0.0,
            1.0,
        ),
        ParamDef(
            "opponentPairBasisLuminanceLift",
            { it.opponentPairBasisLuminanceLift },
            { p, v -> p.copy(opponentPairBasisLuminanceLift = v) },
            0.0,
            1.0,
        ),
    ) + basisResidualParamDefs

    private val searchParamDefs = listOf(
        ParamDef("concentrationExponent", { it.concentrationExponent }, { p, v -> p.copy(concentrationExponent = v) }, 0.8, 2.0),
        ParamDef("absorptionPowerMeanExponent", { it.absorptionPowerMeanExponent }, { p, v -> p.copy(absorptionPowerMeanExponent = v) }, 0.2, 0.95),
        ParamDef(
            "spectralBasisReflectanceBlend",
            { it.spectralBasisReflectanceBlend },
            { p, v -> p.copy(spectralBasisReflectanceBlend = v) },
            0.0,
            1.0,
        ),
        ParamDef(
            "spectralJsKsMixBlend",
            { it.spectralJsKsMixBlend },
            { p, v -> p.copy(spectralJsKsMixBlend = v) },
            0.0,
            1.0,
        ),
        ParamDef(
            "derivedVioletKsResidualScale",
            { it.derivedVioletKsResidualScale },
            { p, v -> p.copy(derivedVioletKsResidualScale = v) },
            0.0,
            0.35,
        ),
        ParamDef(
            "derivedDarkVioletKsResidualScale",
            { it.derivedDarkVioletKsResidualScale },
            { p, v -> p.copy(derivedDarkVioletKsResidualScale = v) },
            0.0,
            0.50,
        ),
    ) + listOf(
        ParamDef(
            "darkChromaticAbsorptionPowerMeanExponent",
            { it.darkChromaticAbsorptionPowerMeanExponent },
            { p, v -> p.copy(darkChromaticAbsorptionPowerMeanExponent = v) },
            0.2,
            0.95,
        ),
        ParamDef(
            "darkChromaticScatteringEnvelopeBlend",
            { it.darkChromaticScatteringEnvelopeBlend },
            { p, v -> p.copy(darkChromaticScatteringEnvelopeBlend = v) },
            0.0,
            1.0,
        ),
        ParamDef(
            "darkChromaticResidualBasisScale",
            { it.darkChromaticResidualBasisScale },
            { p, v -> p.copy(darkChromaticResidualBasisScale = v) },
            0.0,
            3.0,
        ),
        ParamDef(
            "dualSigmoidRegularisation",
            { it.dualSigmoidRegularisation },
            { p, v -> p.copy(dualSigmoidRegularisation = v) },
            0.001,
            0.2,
            SearchScale.LOG,
        ),
        ParamDef(
            "dualSigmoidSkipResidualThreshold",
            { it.dualSigmoidSkipResidualThreshold },
            { p, v -> p.copy(dualSigmoidSkipResidualThreshold = v) },
            1e-8,
            1e-4,
            SearchScale.LOG,
        ),
        ParamDef(
            "dualSigmoidImprovementRatio",
            { it.dualSigmoidImprovementRatio },
            { p, v -> p.copy(dualSigmoidImprovementRatio = v) },
            0.75,
            0.995,
        ),
        ParamDef(
            "darkChromaticChromaThreshold",
            { it.darkChromaticChromaThreshold },
            { p, v -> p.copy(darkChromaticChromaThreshold = v) },
            0.35,
            0.85,
        ),
        ParamDef(
            "darkChromaticLuminanceThreshold",
            { it.darkChromaticLuminanceThreshold },
            { p, v -> p.copy(darkChromaticLuminanceThreshold = v) },
            0.05,
            0.35,
        ),
        ParamDef(
            "darkChromaticRegularisationScale",
            { it.darkChromaticRegularisationScale },
            { p, v -> p.copy(darkChromaticRegularisationScale = v) },
            0.05,
            1.0,
        ),
        ParamDef(
            "darkChromaticDualSigmoidImprovementRatio",
            { it.darkChromaticDualSigmoidImprovementRatio },
            { p, v -> p.copy(darkChromaticDualSigmoidImprovementRatio = v) },
            0.92,
            0.999,
        ),
        ParamDef("absorptionBoostFactor", { it.absorptionBoostFactor }, { p, v -> p.copy(absorptionBoostFactor = v) }, 0.2, 2.0),
        ParamDef("absorptionBoostLuminanceFloor", { it.absorptionBoostLuminanceFloor }, { p, v -> p.copy(absorptionBoostLuminanceFloor = v) }, 0.05, 0.8),
        ParamDef("absorptionBoostLuminanceThreshold", { it.absorptionBoostLuminanceThreshold }, { p, v -> p.copy(absorptionBoostLuminanceThreshold = v) }, 0.05, 0.4),
        ParamDef("darkAbsorptionBoostFactor", { it.darkAbsorptionBoostFactor }, { p, v -> p.copy(darkAbsorptionBoostFactor = v) }, 0.0, 3.0),
        ParamDef("scatteringChromaticMultiplier", { it.scatteringChromaticMultiplier }, { p, v -> p.copy(scatteringChromaticMultiplier = v) }, 1.0, 12.0),
        ParamDef("scatteringChromaticLuminanceFloor", { it.scatteringChromaticLuminanceFloor }, { p, v -> p.copy(scatteringChromaticLuminanceFloor = v) }, 0.1, 0.8),
        ParamDef("scatteringBaseLuminanceScale", { it.scatteringBaseLuminanceScale }, { p, v -> p.copy(scatteringBaseLuminanceScale = v) }, 1.0, 10.0),
        ParamDef("scatteringNeutralLuminanceScale", { it.scatteringNeutralLuminanceScale }, { p, v -> p.copy(scatteringNeutralLuminanceScale = v) }, 1.0, 12.0),
        ParamDef("scatteringMin", { it.scatteringMin }, { p, v -> p.copy(scatteringMin = v) }, 0.05, 1.0),
        ParamDef("scatteringMax", { it.scatteringMax }, { p, v -> p.copy(scatteringMax = v) }, 4.0, 20.0),
        ParamDef("scatteringShapeBase", { it.scatteringShapeBase }, { p, v -> p.copy(scatteringShapeBase = v) }, 0.2, 0.85),
        ParamDef("scatteringShapeChromaScale", { it.scatteringShapeChromaScale }, { p, v -> p.copy(scatteringShapeChromaScale = v) }, 0.05, 0.7),
        ParamDef("pigmentStrengthBase", { it.pigmentStrengthBase }, { p, v -> p.copy(pigmentStrengthBase = v) }, 0.3, 1.5),
        ParamDef("pigmentStrengthLuminanceScale", { it.pigmentStrengthLuminanceScale }, { p, v -> p.copy(pigmentStrengthLuminanceScale = v) }, 0.1, 1.5),
        ParamDef("pigmentStrengthNeutralityScale", { it.pigmentStrengthNeutralityScale }, { p, v -> p.copy(pigmentStrengthNeutralityScale = v) }, 0.0, 0.5),
        ParamDef("pigmentStrengthMin", { it.pigmentStrengthMin }, { p, v -> p.copy(pigmentStrengthMin = v) }, 0.3, 1.2),
        ParamDef("pigmentStrengthMax", { it.pigmentStrengthMax }, { p, v -> p.copy(pigmentStrengthMax = v) }, 0.8, 2.0),
    )

    private val allParamDefs = searchParamDefs.take(7) + frozenParamDefs + searchParamDefs.drop(7)

    private fun ParamDef.toSearchSpace(value: Double): Double =
        when (scale) {
            SearchScale.LINEAR -> value
            SearchScale.LOG -> ln(value)
        }

    private fun ParamDef.fromSearchSpace(value: Double): Double =
        when (scale) {
            SearchScale.LINEAR -> value
            SearchScale.LOG -> exp(value)
        }

    // ── Loss function ─────────────────────────────────────────────────────

    private data class OptimizationProfile(
        val name: String,
        val samples: List<GroundTruthDataset.MixSample>,
        val objectivePercentileWeight: Double = 0.0,
        val objectiveMaxWeight: Double = 0.0,
        val maxPasses: Int = 5,
    ) {
        val usesTailObjective: Boolean
            get() = objectivePercentileWeight > 0.0 || objectiveMaxWeight > 0.0
    }

    private data class LossResult(
        val objective: Double,
        val mean: Double,
        val p95: Double,
        val max: Double,
        val worstLabel: String,
    )

    private val fullProfile = OptimizationProfile(
        name = "weighted, full dataset",
        samples = GroundTruthDataset.samples,
    )

    private val pilotProfile by lazy {
        OptimizationProfile(
            name = "pilot stress subset",
            samples = buildPilotSamples(),
            objectivePercentileWeight = 0.15,
            objectiveMaxWeight = 0.05,
            maxPasses = 3,
        )
    }

    private val PENALTY = LossResult(1e6, 1e6, 1e6, 1e6, "INVALID")

    private fun buildPilotSamples(): List<GroundTruthDataset.MixSample> {
        val selected = linkedMapOf<String, GroundTruthDataset.MixSample>()

        fun addMatching(predicate: (GroundTruthDataset.MixSample) -> Boolean) {
            GroundTruthDataset.samples
                .filter(predicate)
                .forEach { sample ->
                    val key = "${sample.category}/${sample.palette}/${sample.label}"
                    selected[key] = sample
                }
        }

        addMatching { it.palette == "oils" && it.category in setOf("chromatic", "white_tint", "black_shade") }
        addMatching { it.category == "three_color" }
        addMatching { it.palette in setOf("primary", "modern") && it.category in setOf("chromatic", "white_tint", "black_shade", "neutral") }

        return selected.values.toList()
    }

    private fun percentile(values: List<Double>, fraction: Double): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val index = ((sorted.lastIndex) * fraction.coerceIn(0.0, 1.0)).roundToInt()
        return sorted[index.coerceIn(0, sorted.lastIndex)]
    }

    private data class CachedSpectralColor(
        val mixSpace: DoubleArray,
        val reflectance: DoubleArray,
        val darkChromaticWeight: Double,
        val reflectanceLuminance: Double,
        val complementaryProfile: SpectralData.ComplementaryMixProfile,
    )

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

    private fun mixColors(
        colors: List<Color>,
        parts: List<Int>,
        params: MixingParameters,
        colorCache: MutableMap<Int, CachedSpectralColor>,
    ): Color? {
        require(colors.size == parts.size) { "colors and parts must have equal size" }

        val activeIndices = parts.indices.filter { parts[it] > 0 }
        if (activeIndices.isEmpty()) return null
        if (activeIndices.size == 1) return colors[activeIndices.first()]

        val preparedColors = Array(colors.size) { index ->
            prepareColor(colors[index], colorCache)
        }
        return SpectralData.mixPreparedToColor(
            mixSpaces = Array(colors.size) { index -> preparedColors[index].mixSpace },
            reflectances = Array(colors.size) { index -> preparedColors[index].reflectance },
            darkChromaticWeights = DoubleArray(colors.size) { index -> preparedColors[index].darkChromaticWeight },
            reflectanceLuminances = DoubleArray(colors.size) { index -> preparedColors[index].reflectanceLuminance },
            complementaryProfiles = Array(colors.size) { index -> preparedColors[index].complementaryProfile },
            parts = IntArray(parts.size) { index -> parts[index] },
        )
    }

    private fun mixColors(
        colors: List<Color>,
        params: MixingParameters,
        colorCache: MutableMap<Int, CachedSpectralColor>,
    ): Color? = mixColors(colors, List(colors.size) { 1 }, params, colorCache)

    private fun predictSample(
        sample: GroundTruthDataset.MixSample,
        params: MixingParameters,
        colorCache: MutableMap<Int, CachedSpectralColor>,
    ): Color =
        if (sample.inputs.size == 1) sample.inputs[0]
        else mixColors(sample.inputs, params, colorCache) ?: sample.target

    private fun evaluateLoss(profile: OptimizationProfile, params: MixingParameters): LossResult {
        if (params.pigmentStrengthMin > params.pigmentStrengthMax) return PENALTY
        if (params.scatteringMin > params.scatteringMax) return PENALTY

        SpectralData.params = params
        var weightedSum = 0.0
        var totalWeight = 0.0
        val deltas = ArrayList<Double>(profile.samples.size)
        var max = 0.0
        var worstLabel = ""
        val colorCache = mutableMapOf<Int, CachedSpectralColor>()

        for (sample in profile.samples) {
            val predicted = try {
                predictSample(sample, params, colorCache)
            } catch (_: Exception) {
                return PENALTY
            }
            val de = deltaE(predicted, sample.target)
            deltas += de
            val w = categoryWeight(sample.category)
            weightedSum += w * de
            totalWeight += w
            if (de > max) {
                max = de
                worstLabel = "${sample.palette}/${sample.label}"
            }
        }
        val mean = weightedSum / totalWeight
        val p95 = percentile(deltas, 0.95)
        val objective = mean + profile.objectivePercentileWeight * p95 + profile.objectiveMaxWeight * max
        return LossResult(objective, mean, p95, max, worstLabel)
    }

    // ── Golden section search on one parameter ────────────────────────────

    private val PHI = (sqrt(5.0) + 1.0) / 2.0

    private fun goldenSectionMin(
        profile: OptimizationProfile,
        base: MixingParameters,
        def: ParamDef,
        lo: Double,
        hi: Double,
        tol: Double = if (def.scale == SearchScale.LOG) 0.01 else 0.001,
    ): Pair<Double, Double> {
        var a = def.toSearchSpace(lo)
        var b = def.toSearchSpace(hi)
        var c = b - (b - a) / PHI
        var d = a + (b - a) / PHI

        var fc = evaluateLoss(profile, def.set(base, def.fromSearchSpace(c))).objective
        var fd = evaluateLoss(profile, def.set(base, def.fromSearchSpace(d))).objective
        var iter = 0

        println("    ${def.name} [${fmtParam(lo)}..${fmtParam(hi)}] searching...")

        while (abs(b - a) > tol * (abs(a) + abs(b) + 1e-10)) {
            iter++
            if (fc < fd) {
                b = d; d = c; fd = fc
                c = b - (b - a) / PHI
                fc = evaluateLoss(profile, def.set(base, def.fromSearchSpace(c))).objective
            } else {
                a = c; c = d; fc = fd
                d = a + (b - a) / PHI
                fd = evaluateLoss(profile, def.set(base, def.fromSearchSpace(d))).objective
            }
            println(
                "      iter $iter: range [${fmtParam(def.fromSearchSpace(a))}..${fmtParam(def.fromSearchSpace(b))}] " +
                    "best score=${fmt4(minOf(fc, fd))}",
            )
        }
        val best = def.fromSearchSpace((a + b) / 2.0)
        val bestLoss = evaluateLoss(profile, def.set(base, best)).objective
        println("    => ${def.name} = ${fmtParam(best)} (score=${fmt4(bestLoss)}, $iter iters)")
        return best to bestLoss
    }

    // ── Key mix comparison ────────────────────────────────────────────────

    private fun darkChromaticWeight(color: Color, params: MixingParameters): Double {
        val r = srgbToLinear(color.red)
        val g = srgbToLinear(color.green)
        val b = srgbToLinear(color.blue)
        val max = maxOf(r, g, b)
        if (max <= 1e-8) return 0.0

        val min = minOf(r, g, b)
        val chroma = ((max - min) / max).coerceIn(0.0, 1.0)
        val luminance = 0.21263900587151033 * r + 0.7151686787677553 * g + 0.07219231536073373 * b

        val chromaDenominator = (1.0 - params.darkChromaticChromaThreshold).coerceAtLeast(1e-8)
        val chromaWeight = ((chroma - params.darkChromaticChromaThreshold) / chromaDenominator).coerceIn(0.0, 1.0)
        val luminanceThreshold = params.darkChromaticLuminanceThreshold.coerceAtLeast(1e-8)
        val luminanceWeight = ((luminanceThreshold - luminance) / luminanceThreshold).coerceIn(0.0, 1.0)
        return chromaWeight * luminanceWeight
    }

    private fun sampleDarkChromaticWeight(
        sample: GroundTruthDataset.MixSample,
        params: MixingParameters,
    ): Double = sample.inputs.maxOf { darkChromaticWeight(it, params) }

    private fun printSubsetStats(
        label: String,
        samples: List<GroundTruthDataset.MixSample>,
        params: MixingParameters,
        colorCache: MutableMap<Int, CachedSpectralColor>,
    ) {
        if (samples.isEmpty()) return

        var sum = 0.0
        var max = 0.0
        var worst = ""
        for (sample in samples) {
            val predicted = predictSample(sample, params, colorCache)
            val de = deltaE(predicted, sample.target)
            sum += de
            if (de > max) {
                max = de
                worst = "${sample.palette}/${sample.label}"
            }
        }
        fun pad(s: String, w: Int) = s + " ".repeat((w - s.length).coerceAtLeast(0))
        println("  ${pad(label, 24)} n=${samples.size}  mean=${fmt4(sum / samples.size)}  max=${fmt4(max)}  worst=$worst")
    }

    private fun printKeyMixes(
        label: String,
        params: MixingParameters,
        colorCache: MutableMap<Int, CachedSpectralColor>,
    ) {
        data class KeyMix(val name: String, val colors: List<Color>)
        val mixes = listOf(
            KeyMix("Red+Blue (primary)", listOf(Color(0xFFE53935), Color(0xFF283593))),
            KeyMix("Red+Blue (pure)", listOf(Color(0xFFFF0000), Color(0xFF0000FF))),
            KeyMix("Red+Yellow", listOf(Color(0xFFE53935), Color(0xFFFDD835))),
            KeyMix("Blue+Yellow", listOf(Color(0xFF283593), Color(0xFFFDD835))),
            KeyMix("White+Black", listOf(Color(0xFFFFFFFF), Color(0xFF1A1A1A))),
            KeyMix("Blue+White", listOf(Color(0xFF283593), Color(0xFFFFFFFF))),
            KeyMix("Cyan+Magenta", listOf(Color(0xFF00AEEF), Color(0xFFEC008C))),
            KeyMix("Crimson+Phthalo", listOf(Color(0xFF8D0001), Color(0xFF000F89))),
            KeyMix("Red+Blue+White", listOf(Color(0xFFE53935), Color(0xFF283593), Color(0xFFFFFFFF))),
        )
        fun pad(s: String, w: Int) = s + " ".repeat((w - s.length).coerceAtLeast(0))
        println("  Key mixes ($label):")
        for (m in mixes) {
            val result = mixColors(m.colors, params, colorCache)
            println("    ${pad(m.name, 25)} ${result?.let { hex(it) } ?: "null"}")
        }
    }

    // ── Main optimizer ────────────────────────────────────────────────────

    @Test
    fun optimizePilot() {
        optimizeInternal(pilotProfile)
    }

    @Test
    fun optimize() {
        optimizeInternal(fullProfile)
    }

    private fun optimizeInternal(profile: OptimizationProfile) {
        val originalParams = MixingParameters()
        SpectralData.params = originalParams
        val baseline = evaluateLoss(profile, originalParams)
        val baselineCache = mutableMapOf<Int, CachedSpectralColor>()
        println("=== Baseline (${profile.name}) ===")
        println("Samples: ${profile.samples.size}")
        if (profile.usesTailObjective) {
            println(
                "Score : ${fmt4(baseline.objective)}  " +
                    "(mean + ${fmt4(profile.objectivePercentileWeight)}*p95 + ${fmt4(profile.objectiveMaxWeight)}*max)",
            )
        }
        println("Mean ΔE: ${fmt4(baseline.mean)}  P95 ΔE: ${fmt4(baseline.p95)}  Max ΔE: ${fmt4(baseline.max)}  Worst: ${baseline.worstLabel}")
        println()
        printKeyMixes("baseline", originalParams, baselineCache)
        println()

        var best = originalParams
        var bestLoss = baseline.objective

        for (pass in 1..profile.maxPasses) {
            println("--- Pass $pass / ${profile.maxPasses} ---")
            var improved = false

            for ((index, def) in searchParamDefs.withIndex()) {
                println("  [${index + 1}/${searchParamDefs.size}] Optimizing ${def.name}...")
                val currentVal = def.get(best)
                val (optVal, optLoss) = goldenSectionMin(profile, best, def, def.lo, def.hi)

                if (optLoss < bestLoss - 1e-6) {
                    println("  ** IMPROVED ${def.name}: ${fmtParam(currentVal)} -> ${fmtParam(optVal)}  (score ${fmt4(bestLoss)} -> ${fmt4(optLoss)})")
                    best = def.set(best, optVal)
                    bestLoss = optLoss
                    improved = true
                } else {
                    println("  -- ${def.name}: ${fmtParam(currentVal)} (unchanged)")
                }
                println()
            }

            SpectralData.params = best
            val passResult = evaluateLoss(profile, best)
            val passCache = mutableMapOf<Int, CachedSpectralColor>()
            println("========================================")
            if (profile.usesTailObjective) {
                println("After pass $pass: Score: ${fmt4(passResult.objective)}")
            }
            println("After pass $pass: Mean ΔE: ${fmt4(passResult.mean)}  P95 ΔE: ${fmt4(passResult.p95)}  Max ΔE: ${fmt4(passResult.max)}  Worst: ${passResult.worstLabel}")
            printKeyMixes("pass $pass", best, passCache)
            println("========================================")
            println()

            if (!improved) {
                println("No improvement in pass $pass — converged.")
                break
            }
        }

        // Print final results
        SpectralData.params = best
        val finalResult = evaluateLoss(profile, best)
        val finalCache = mutableMapOf<Int, CachedSpectralColor>()
        println()
        println("========================================")
        println("=== OPTIMIZED PARAMETERS ===")
        println("========================================")
        println()
        if (profile.usesTailObjective) {
            println("Score : ${fmt4(finalResult.objective)}  (was ${fmt4(baseline.objective)})")
        }
        println("Mean ΔE: ${fmt4(finalResult.mean)}  (was ${fmt4(baseline.mean)})")
        println("P95  ΔE: ${fmt4(finalResult.p95)}  (was ${fmt4(baseline.p95)})")
        println("Max  ΔE: ${fmt4(finalResult.max)}  (was ${fmt4(baseline.max)})")
        println("Worst  : ${finalResult.worstLabel}")
        println()
        printKeyMixes("final", best, finalCache)
        println()
        println("Copy this into MixingParameters default values${if (profile === pilotProfile) " if the pilot run looks promising" else ""}:")
        println("─────────────────────────────────────────────────")
        println("data class MixingParameters(")
        for (def in allParamDefs) {
            val v = def.get(best)
            println("    val ${def.name}: Double = ${fmtParam(v)},")
        }
        println(")")
        println("─────────────────────────────────────────────────")

        // Per-category breakdown
        println()
        println("=== PER-CATEGORY BREAKDOWN ===")
        val categories = profile.samples.map { it.category }.distinct()
        for (cat in categories) {
            val catSamples = profile.samples.filter { it.category == cat }
            var catSum = 0.0
            var catMax = 0.0
            var catWorst = ""
            for (sample in catSamples) {
                val predicted = predictSample(sample, best, finalCache)
                val de = deltaE(predicted, sample.target)
                catSum += de
                if (de > catMax) { catMax = de; catWorst = sample.label }
            }
            fun pad(s: String, w: Int) = s + " ".repeat((w - s.length).coerceAtLeast(0))
            println("  ${pad(cat, 16)} n=${catSamples.size}  mean=${fmt4(catSum / catSamples.size)}  max=${fmt4(catMax)}  worst=$catWorst")
        }

        println()
        println("=== EXPRESSIVENESS BREAKDOWN ===")
        printSubsetStats(
            "oils chromatic",
            GroundTruthDataset.samples.filter { it.palette == "oils" && it.category == "chromatic" },
            best,
            finalCache,
        )
        printSubsetStats(
            "oils white_tint",
            GroundTruthDataset.samples.filter { it.palette == "oils" && it.category == "white_tint" },
            best,
            finalCache,
        )
        printSubsetStats(
            "dark-chromatic inputs",
            GroundTruthDataset.samples.filter { sample ->
                sample.inputs.size > 1 && sampleDarkChromaticWeight(sample, best) > 0.0
            },
            best,
            finalCache,
        )

        // Top 20 worst samples
        println()
        println("=== TOP 20 WORST SAMPLES ===")
        data class SampleError(val label: String, val palette: String, val category: String, val de: Double, val predicted: String, val target: String)
        val errors = GroundTruthDataset.samples.map { sample ->
            val predicted = predictSample(sample, best, finalCache)
            val de = deltaE(predicted, sample.target)
            SampleError(sample.label, sample.palette, sample.category, de, hex(predicted), hex(sample.target))
        }.sortedByDescending { it.de }

        for (e in errors.take(20)) {
            fun pad(s: String, w: Int) = s + " ".repeat((w - s.length).coerceAtLeast(0))
            println("  ΔE=${pad(fmt4(e.de), 8)} ${pad(e.predicted, 8)} vs ${pad(e.target, 8)} ${pad(e.category, 14)} ${e.palette}/${e.label}")
        }

        // Restore original params
        SpectralData.params = originalParams
    }
}
