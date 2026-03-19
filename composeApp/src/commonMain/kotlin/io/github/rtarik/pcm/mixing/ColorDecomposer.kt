package io.github.rtarik.pcm.mixing

import androidx.compose.ui.graphics.Color
import io.github.rtarik.pcm.model.Palette
import io.github.rtarik.pcm.model.PaletteColor
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Decomposes a target colour into weighted palette components.
 *
 * Strategy:
 * - For palettes ≤ [BRUTE_FORCE_PALETTE_LIMIT] colours, every subset of
 *   2..min(n, [MAX_COLORS_IN_MIX]) colours is tried exhaustively.
 * - For larger palettes, NNLS pre-selects the top [BRUTE_FORCE_PALETTE_LIMIT]
 *   candidates, then the same exhaustive search runs on those.
 * - For each colour subset, every integer ratio with total parts in
 *   [k .. MAX_TOTAL_PARTS] is evaluated by mixing via the same model as
 *   [SubtractiveMixer] (weighted geometric mean in linear RGB) and scoring
 *   with Delta E in CIELAB.
 * - Computation stops early when a perfect match (Delta E < 0.5) is found.
 */
object ColorDecomposer {

    private const val MAX_TOTAL_PARTS = 20
    private const val MAX_COLORS_IN_MIX = 6
    private const val BRUTE_FORCE_PALETTE_LIMIT = 8
    private const val PERFECT_MATCH_DELTA_E = 0.5

    /** sRGB → linear, must match [SubtractiveMixer]. */
    private const val EPSILON = 0.005

    // ── Public API ──────────────────────────────────────────────────────────

    fun decompose(target: Color, palette: Palette): DecompositionResult {
        val paletteColors = palette.colors
        if (paletteColors.isEmpty()) {
            return emptyResult(target)
        }

        // Precompute log-linear values for fast inline mixing.
        val logLinears = paletteColors.map { precomputeLogLinear(it.color) }
        val targetLab = srgbToLab(target)

        // Choose candidate indices.
        val candidates = if (paletteColors.size <= BRUTE_FORCE_PALETTE_LIMIT) {
            paletteColors.indices.toList()
        } else {
            nnlsCandidates(target, paletteColors, logLinears)
        }

        // Track best solution per colour count.
        val bestByCount = mutableMapOf<Int, ScoredSolution>()
        var overallBest: ScoredSolution? = null
        var foundPerfect = false

        val maxK = minOf(candidates.size, MAX_COLORS_IN_MIX)

        for (k in 2..maxK) {
            if (foundPerfect) break

            forEachCombination(candidates, k) { subset ->
                if (foundPerfect) return@forEachCombination

                val subsetLogLinears = Array(k) { logLinears[subset[it]] }
                val currentParts = IntArray(k)

                for (totalParts in k..MAX_TOTAL_PARTS) {
                    if (foundPerfect) break

                    enumeratePartitions(currentParts, 0, totalParts, k) { parts ->
                        if (foundPerfect) return@enumeratePartitions

                        val mixed = mixInline(subsetLogLinears, parts, totalParts)
                        val mixedLab = srgbToLab(mixed)
                        val deltaE = deltaE(targetLab, mixedLab)

                        val current = overallBest
                        if (current == null || deltaE < current.deltaE) {
                            val solution = buildFullParts(paletteColors.size, subset, parts)
                            val scored = ScoredSolution(solution, mixed, k, deltaE)
                            overallBest = scored

                            val existing = bestByCount[k]
                            if (existing == null || deltaE < existing.deltaE) {
                                bestByCount[k] = scored
                            }

                            if (deltaE < PERFECT_MATCH_DELTA_E) {
                                foundPerfect = true
                            }
                        } else {
                            // Still track per-count best even if not overall best.
                            val existing = bestByCount[k]
                            if (existing == null || deltaE < existing.deltaE) {
                                val solution = buildFullParts(paletteColors.size, subset, parts)
                                bestByCount[k] = ScoredSolution(solution, mixed, k, deltaE)
                            }
                        }
                    }
                }
            }
        }

        val best = overallBest ?: return emptyResult(target)

        val mostAccurate = best.toSolution(paletteColors)

        // Best practical: fewest colours within 5 percentage points of most accurate.
        val mostAccuratePct = mostAccurate.matchPercentage
        val bestPractical = bestByCount.entries
            .sortedBy { it.key }
            .map { it.value.toSolution(paletteColors) }
            .firstOrNull { it.matchPercentage >= mostAccuratePct - 5.0 }
            ?: mostAccurate

        // Only show best practical if it differs from most accurate.
        val showPractical = bestPractical.colorCount < mostAccurate.colorCount &&
            bestPractical.parts != mostAccurate.parts

        return DecompositionResult(
            mostAccurate = mostAccurate,
            bestPractical = if (showPractical) bestPractical else null,
        )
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

    // ── NNLS candidate selection (for large palettes) ────────────────────────

    private fun nnlsCandidates(
        target: Color,
        paletteColors: List<PaletteColor>,
        logLinears: List<LogLinearColor>,
    ): List<Int> {
        val n = paletteColors.size
        val constraintWeight = 50.0
        val a = Array(4) { DoubleArray(n) }
        for (j in 0 until n) {
            a[0][j] = logLinears[j].r; a[1][j] = logLinears[j].g; a[2][j] = logLinears[j].b
            a[3][j] = constraintWeight
        }
        val tLL = precomputeLogLinear(target)
        val bVec = doubleArrayOf(tLL.r, tLL.g, tLL.b, constraintWeight)

        val result = NnlsSolver.solve(a, bVec)
        val sum = result.x.sum()
        val normalised = if (sum > 1e-12) DoubleArray(n) { result.x[it] / sum } else DoubleArray(n)

        val sorted = normalised.indices
            .sortedByDescending { normalised[it] }
            .take(BRUTE_FORCE_PALETTE_LIMIT)

        // Ensure we have at least 2 candidates.
        return if (sorted.size >= 2) sorted
        else paletteColors.indices.toList().take(BRUTE_FORCE_PALETTE_LIMIT)
    }

    // ── Combinatorics ────────────────────────────────────────────────────────

    private inline fun forEachCombination(
        items: List<Int>,
        k: Int,
        action: (IntArray) -> Unit,
    ) {
        val indices = IntArray(k) { it }
        val n = items.size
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

    private fun enumeratePartitions(
        parts: IntArray,
        index: Int,
        remaining: Int,
        slots: Int,
        action: (IntArray) -> Unit,
    ) {
        val slotsLeft = slots - index
        if (slotsLeft == 1) {
            parts[index] = remaining
            action(parts)
            return
        }
        val max = remaining - (slotsLeft - 1)
        for (v in 1..max) {
            parts[index] = v
            enumeratePartitions(parts, index + 1, remaining - v, slots, action)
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
