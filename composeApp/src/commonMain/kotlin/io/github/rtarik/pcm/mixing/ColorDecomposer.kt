package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Decomposes a target colour into weighted palette components.
 *
 * Hybrid algorithm:
 *
 * **Phase 1 — NNLS continuous solve + ratio refinement:**
 * Solves for continuous weights in log-linear RGB space using NNLS, identifying
 * which palette colours contribute. Then searches integer ratios (total parts
 * 2…[MAX_RATIO_SEARCH]) using smart rounding of the continuous weights. This
 * handles high-ratio mixes like 98:1:1 effortlessly.
 *
 * **Phase 2 — Exhaustive subset fallback:**
 * If Phase 1 didn't find a perfect match, tries all pairs, triples, and quads
 * from the full palette, each with NNLS + ratio search. Sizes 5–6 are only
 * explored via NNLS-suggested candidates from Phase 1.
 *
 * Scoring uses Delta E (CIE76) in CIELAB. Early termination on perfect match
 * (Delta E < [PERFECT_MATCH_DELTA_E]).
 */
object ColorDecomposer {

    private const val MAX_RATIO_SEARCH = 200
    private const val MAX_COLORS_IN_MIX = 6
    private const val NNLS_TOP_K = 8
    private const val PERFECT_MATCH_DELTA_E = 0.5
    private const val EPSILON = 0.005

    // ── Public API ──────────────────────────────────────────────────────────

    fun decompose(target: Color, palette: Palette): DecompositionResult {
        val paletteColors = palette.colors
        if (paletteColors.isEmpty()) return emptyResult(target)

        val logLinears = paletteColors.map { precomputeLogLinear(it.color) }
        val targetLab = srgbToLab(target)
        val targetLL = precomputeLogLinear(target)

        var overallBest: ScoredSolution? = null
        val bestByCount = mutableMapOf<Int, ScoredSolution>()

        fun updateBest(scored: ScoredSolution) {
            val k = scored.colorCount
            if (overallBest == null || scored.deltaE < overallBest!!.deltaE) {
                overallBest = scored
            }
            val existing = bestByCount[k]
            if (existing == null || scored.deltaE < existing.deltaE) {
                bestByCount[k] = scored
            }
        }

        val targetArgb = target.toArgb()

        // Only stop globally on a verified exact ARGB match (deltaE == 0.0).
        fun isPerfect() = overallBest?.deltaE == 0.0

        fun trySubset(subset: IntArray) {
            if (isPerfect()) return
            val k = subset.size
            val subLL = Array(k) { logLinears[subset[it]] }

            // Solve continuous weights via NNLS for this subset.
            val weights = solveContinuousForSubset(targetLL, subLL) ?: return

            // Ratio search: for each total N, smart-round weights to integers.
            for (n in k..MAX_RATIO_SEARCH) {
                if (isPerfect()) return
                val parts = smartRound(weights, n, k)
                if (parts.any { it < 1 }) continue // totalN < k

                val mixed = mixInline(subLL, parts, n)
                var dE = deltaE(targetLab, srgbToLab(mixed))

                // For promising candidates, verify with SubtractiveMixer (cheap).
                if (dE < 2.0) {
                    val subsetColors = subset.map { paletteColors[it] }
                    val verified = SubtractiveMixer.mix(subsetColors, parts.toList())
                    if (verified != null && verified.toArgb() == targetArgb) {
                        dE = 0.0 // verified exact match
                    }
                }

                updateBest(
                    ScoredSolution(
                        parts = buildFullParts(paletteColors.size, subset, parts),
                        mixedColor = mixed,
                        colorCount = k,
                        deltaE = dE,
                    )
                )
                if (dE < PERFECT_MATCH_DELTA_E) return
            }
        }

        // ── Check single-colour matches ──────────────────────────────────────

        for (i in paletteColors.indices) {
            val parts = IntArray(paletteColors.size).also { it[i] = 1 }
            if (paletteColors[i].color.toArgb() == targetArgb) {
                // Exact ARGB → verified perfect, stop immediately.
                updateBest(ScoredSolution(parts, paletteColors[i].color, 1, 0.0))
                return buildResult(overallBest!!, bestByCount, paletteColors)
            }
            // Also register close single-colour matches (real Delta E, won't
            // trigger isPerfect) so they remain as fallback candidates.
            val dE = deltaE(targetLab, srgbToLab(paletteColors[i].color))
            if (dE < PERFECT_MATCH_DELTA_E) {
                updateBest(ScoredSolution(parts, paletteColors[i].color, 1, dE))
            }
        }
        if (isPerfect()) return buildResult(overallBest!!, bestByCount, paletteColors)

        // ── Phase 1: NNLS on full palette → subsets of top candidates ───────

        val fullWeights = solveNnlsFull(targetLL, logLinears)
        // For small palettes, include ALL colours as candidates because NNLS
        // may zero-out colours that are actually needed. Cost is negligible.
        val topCandidates = if (paletteColors.size <= NNLS_TOP_K) {
            paletteColors.indices.toList()
        } else {
            fullWeights.indices
                .filter { fullWeights[it] > 1e-6 }
                .sortedByDescending { fullWeights[it] }
                .take(NNLS_TOP_K)
        }

        for (k in 2..minOf(topCandidates.size, MAX_COLORS_IN_MIX)) {
            if (isPerfect()) break
            forEachCombination(topCandidates, k) { subset ->
                trySubset(subset)
            }
        }
        if (isPerfect()) return buildResult(overallBest!!, bestByCount, paletteColors)

        // ── Phase 2: Exhaustive pairs from full palette ─────────────────────

        val allIndices = paletteColors.indices.toList()

        forEachCombination(allIndices, 2) { subset ->
            trySubset(subset)
        }
        if (isPerfect()) return buildResult(overallBest!!, bestByCount, paletteColors)

        // ── Phase 3: Exhaustive triples ─────────────────────────────────────

        forEachCombination(allIndices, 3) { subset ->
            trySubset(subset)
        }
        if (isPerfect()) return buildResult(overallBest!!, bestByCount, paletteColors)

        // ── Phase 4: Exhaustive quads ───────────────────────────────────────

        forEachCombination(allIndices, 4) { subset ->
            trySubset(subset)
        }
        if (isPerfect()) return buildResult(overallBest!!, bestByCount, paletteColors)

        // ── Phase 5: Exhaustive quints ────────────────────────────────────

        forEachCombination(allIndices, 5) { subset ->
            trySubset(subset)
        }

        val best = overallBest ?: return emptyResult(target)
        return buildResult(best, bestByCount, paletteColors)
    }

    // ── Result building ───────────────────────────────────────────────────────

    private fun buildResult(
        best: ScoredSolution,
        bestByCount: Map<Int, ScoredSolution>,
        paletteColors: List<PaletteColor>,
    ): DecompositionResult {
        val mostAccurate = best.toSolution(paletteColors)
        val mostAccuratePct = mostAccurate.matchPercentage

        val bestPractical = bestByCount.entries
            .sortedBy { it.key }
            .map { it.value.toSolution(paletteColors) }
            .firstOrNull { it.matchPercentage >= mostAccuratePct - 5.0 }
            ?: mostAccurate

        val showPractical = bestPractical.colorCount < mostAccurate.colorCount &&
            bestPractical.parts != mostAccurate.parts

        return DecompositionResult(
            mostAccurate = mostAccurate,
            bestPractical = if (showPractical) bestPractical else null,
        )
    }

    // ── Continuous NNLS solvers ────────────────────────────────────────────────

    /**
     * Solve NNLS on the full palette to identify candidate colours.
     * Returns normalised weights (sum to 1).
     */
    private fun solveNnlsFull(
        target: LogLinearColor,
        logLinears: List<LogLinearColor>,
    ): DoubleArray {
        val n = logLinears.size
        val constraintWeight = 50.0
        val a = Array(4) { DoubleArray(n) }
        for (j in 0 until n) {
            a[0][j] = logLinears[j].r
            a[1][j] = logLinears[j].g
            a[2][j] = logLinears[j].b
            a[3][j] = constraintWeight
        }
        val b = doubleArrayOf(target.r, target.g, target.b, constraintWeight)

        val result = NnlsSolver.solve(a, b)
        val sum = result.x.sum()
        return if (sum > 1e-12) DoubleArray(n) { result.x[it] / sum }
        else DoubleArray(n)
    }

    /**
     * Solve NNLS for a specific colour subset.
     * Returns normalised weights or null if no valid solution.
     */
    private fun solveContinuousForSubset(
        target: LogLinearColor,
        subsetLL: Array<LogLinearColor>,
    ): DoubleArray? {
        val k = subsetLL.size
        val constraintWeight = 50.0
        val a = Array(4) { DoubleArray(k) }
        for (j in 0 until k) {
            a[0][j] = subsetLL[j].r
            a[1][j] = subsetLL[j].g
            a[2][j] = subsetLL[j].b
            a[3][j] = constraintWeight
        }
        val b = doubleArrayOf(target.r, target.g, target.b, constraintWeight)

        val result = NnlsSolver.solve(a, b)
        val sum = result.x.sum()
        if (sum < 1e-12) return null

        return DoubleArray(k) { result.x[it] / sum }
    }

    // ── Smart rounding ────────────────────────────────────────────────────────

    /**
     * Round continuous [weights] to integer parts summing to [totalN],
     * guaranteeing each part is at least 1.
     * Uses largest-deficit allocation after assigning the minimum.
     */
    private fun smartRound(weights: DoubleArray, totalN: Int, k: Int): IntArray {
        val parts = IntArray(k)
        if (totalN < k) return parts // impossible — caller will skip via any < 1

        val ideal = DoubleArray(k) { weights[it] * totalN }

        // Start each at max(1, floor(ideal)).
        var sum = 0
        for (i in 0 until k) {
            parts[i] = maxOf(1, ideal[i].toInt())
            sum += parts[i]
        }

        // Add parts to colours with the largest deficit (ideal − actual).
        while (sum < totalN) {
            var bestIdx = 0
            var bestDeficit = Double.NEGATIVE_INFINITY
            for (i in 0 until k) {
                val deficit = ideal[i] - parts[i]
                if (deficit > bestDeficit) {
                    bestDeficit = deficit
                    bestIdx = i
                }
            }
            parts[bestIdx]++
            sum++
        }

        // Remove parts from colours with the largest excess, keeping min 1.
        while (sum > totalN) {
            var bestIdx = -1
            var bestExcess = Double.NEGATIVE_INFINITY
            for (i in 0 until k) {
                if (parts[i] <= 1) continue
                val excess = parts[i] - ideal[i]
                if (excess > bestExcess) {
                    bestExcess = excess
                    bestIdx = i
                }
            }
            if (bestIdx == -1) break
            parts[bestIdx]--
            sum--
        }

        return parts
    }

    // ── Inline mixing (matches SubtractiveMixer exactly) ─────────────────────

    private data class LogLinearColor(val r: Double, val g: Double, val b: Double)

    private fun precomputeLogLinear(color: Color): LogLinearColor {
        val r = srgbChannelToLinear(color.red).coerceAtLeast(EPSILON)
        val g = srgbChannelToLinear(color.green).coerceAtLeast(EPSILON)
        val b = srgbChannelToLinear(color.blue).coerceAtLeast(EPSILON)
        return LogLinearColor(kotlin.math.ln(r), kotlin.math.ln(g), kotlin.math.ln(b))
    }

    /**
     * Mix colours using the same weighted-geometric-mean model as [SubtractiveMixer],
     * but operating on precomputed log-linear values for speed.
     */
    private fun mixInline(
        logLinears: Array<LogLinearColor>,
        parts: IntArray,
        totalParts: Int,
    ): Color {
        var rLog = 0.0
        var gLog = 0.0
        var bLog = 0.0
        for (i in logLinears.indices) {
            val w = parts[i].toDouble() / totalParts
            rLog += w * logLinears[i].r
            gLog += w * logLinears[i].g
            bLog += w * logLinears[i].b
        }
        val rLin = kotlin.math.exp(rLog).coerceIn(0.0, 1.0)
        val gLin = kotlin.math.exp(gLog).coerceIn(0.0, 1.0)
        val bLin = kotlin.math.exp(bLog).coerceIn(0.0, 1.0)
        return Color(
            red = linearChannelToSrgb(rLin).toFloat(),
            green = linearChannelToSrgb(gLin).toFloat(),
            blue = linearChannelToSrgb(bLin).toFloat(),
        )
    }

    // ── Combinatorics ────────────────────────────────────────────────────────

    private inline fun forEachCombination(
        items: List<Int>,
        k: Int,
        action: (IntArray) -> Unit,
    ) {
        val n = items.size
        if (k > n) return
        val indices = IntArray(k) { it }
        while (true) {
            action(IntArray(k) { items[indices[it]] })

            // Advance to next combination.
            var i = k - 1
            while (i >= 0 && indices[i] == n - k + i) i--
            if (i < 0) break
            indices[i]++
            for (j in i + 1 until k) indices[j] = indices[j - 1] + 1
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private fun buildFullParts(
        paletteSize: Int,
        subsetIndices: IntArray,
        subsetParts: IntArray,
    ): IntArray {
        val full = IntArray(paletteSize)
        for (i in subsetIndices.indices) {
            full[subsetIndices[i]] = subsetParts[i]
        }
        return full
    }

    private class ScoredSolution(
        val parts: IntArray,
        val mixedColor: Color,
        val colorCount: Int,
        val deltaE: Double,
    ) {
        fun toSolution(paletteColors: List<PaletteColor>): DecompositionSolution {
            val totalParts = parts.sum().toDouble()
            val weights = if (totalParts > 0) DoubleArray(parts.size) { parts[it] / totalParts }
            else DoubleArray(parts.size)
            return DecompositionSolution(
                parts = parts.toList(),
                weights = weights.toList(),
                mixedColor = mixedColor,
                colorCount = colorCount,
                matchPercentage = deltaEToPercentage(deltaE),
            )
        }
    }

    /**
     * Map Delta E to a 0–100 percentage.
     * Delta E 0 → 100%, Delta E ≥ 100 → 0%.
     */
    private fun deltaEToPercentage(deltaE: Double): Double =
        ((1.0 - deltaE / 100.0) * 100).coerceIn(0.0, 100.0)

    // ── Colour-space conversions ─────────────────────────────────────────────

    private fun srgbChannelToLinear(v: Float): Double =
        if (v <= 0.04045f) (v / 12.92f).toDouble()
        else ((v + 0.055f) / 1.055f).toDouble().pow(2.4)

    private fun linearChannelToSrgb(v: Double): Double =
        if (v <= 0.0031308) (v * 12.92).coerceIn(0.0, 1.0)
        else ((1.055 * v.pow(1.0 / 2.4)) - 0.055).coerceIn(0.0, 1.0)

    // -- sRGB → CIELAB --

    private const val XN = 0.95047
    private const val YN = 1.00000
    private const val ZN = 1.08883

    private data class Lab(val l: Double, val a: Double, val b: Double)

    private fun srgbToLab(color: Color): Lab {
        val rLin = srgbChannelToLinear(color.red)
        val gLin = srgbChannelToLinear(color.green)
        val bLin = srgbChannelToLinear(color.blue)

        val x = 0.4124564 * rLin + 0.3575761 * gLin + 0.1804375 * bLin
        val y = 0.2126729 * rLin + 0.7151522 * gLin + 0.0721750 * bLin
        val z = 0.0193339 * rLin + 0.1191920 * gLin + 0.9503041 * bLin

        val fx = labF(x / XN)
        val fy = labF(y / YN)
        val fz = labF(z / ZN)

        return Lab(
            l = 116.0 * fy - 16.0,
            a = 500.0 * (fx - fy),
            b = 200.0 * (fy - fz),
        )
    }

    private fun labF(t: Double): Double {
        val threshold = (6.0 / 29.0).pow(3)
        return if (t > threshold) t.pow(1.0 / 3.0)
        else t / (3.0 * (6.0 / 29.0).pow(2)) + 4.0 / 29.0
    }

    private fun deltaE(a: Lab, b: Lab): Double {
        val dl = a.l - b.l
        val da = a.a - b.a
        val db = a.b - b.b
        return sqrt(dl * dl + da * da + db * db)
    }

    private fun emptyResult(target: Color) = DecompositionResult(
        mostAccurate = DecompositionSolution(
            parts = emptyList(),
            weights = emptyList(),
            mixedColor = Color.Black,
            colorCount = 0,
            matchPercentage = 0.0,
        ),
        bestPractical = null,
    )
}

/**
 * A single decomposition solution.
 *
 * @property parts integer ratios, one per palette colour (most are 0).
 * @property weights continuous weights (sum to 1), one per palette colour.
 * @property mixedColor the colour obtained by mixing these parts.
 * @property colorCount number of palette colours with non-zero parts.
 * @property matchPercentage 0–100 indicating how close [mixedColor] is to the target.
 */
data class DecompositionSolution(
    val parts: List<Int>,
    val weights: List<Double>,
    val mixedColor: Color,
    val colorCount: Int,
    val matchPercentage: Double,
)

/**
 * Full decomposition result.
 *
 * @property mostAccurate the best possible match.
 * @property bestPractical fewer colours, within 5% of [mostAccurate]. Null if same as most accurate.
 */
data class DecompositionResult(
    val mostAccurate: DecompositionSolution,
    val bestPractical: DecompositionSolution?,
)
