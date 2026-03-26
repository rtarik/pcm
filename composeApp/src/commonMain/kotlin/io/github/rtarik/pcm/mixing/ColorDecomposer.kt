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
 * Solves for continuous weights in spectral mixing space using NNLS, identifying
 * which palette colours contribute. Then searches integer ratios (total parts
 * 2…[adaptiveRatioCeiling]) using smart rounding of the continuous weights. The
 * ceiling is computed from the NNLS weights: for near-white tints where one
 * component has a tiny weight the ceiling is raised automatically (up to
 * [MAX_RATIO_SEARCH]) so pale tints are discovered that would otherwise be missed.
 * For balanced mixes the ceiling stays small, keeping performance fast.
 *
 * **Phase 2 — Exhaustive subset fallback:**
 * If Phase 1 didn't find a perfect match, tries all pairs, triples, and quads
 * from the full palette, each with NNLS + adaptive ratio search. Sizes 5–6 are
 * only explored via NNLS-suggested candidates from Phase 1.
 *
 * Scoring uses Delta E (CIE76) in CIELAB. Early termination on perfect match
 * (Delta E < [PERFECT_MATCH_DELTA_E]).
 */
object ColorDecomposer {

    // Hard ceiling for ratio search — adaptive ceiling derived from NNLS weights
    // will often be much lower, keeping performance fast for balanced mixes.
    private const val MAX_RATIO_SEARCH = 1000
    private const val MAX_COLORS_IN_MIX = 6
    private const val NNLS_TOP_K = 8
    private const val HILL_CLIMB_STRIDE = 15
    private const val LARGE_PALETTE_SIZE = 10
    private const val BEAM_WIDTH = 20
    private const val BEAM_MAX_DEPTH = 3
    private const val BEAM_POOL_SIZE = 15
    private const val BEAM_COARSE_MAX_TOTAL = 20
    private const val BEAM_FINE_CANDIDATES = 5
    private const val PERFECT_MATCH_DELTA_E = 0.5

    // Plateau detection constants removed — deduplication is used instead.

    // ── Public API ──────────────────────────────────────────────────────────

    fun decompose(target: Color, palette: Palette): DecompositionResult {
        val paletteColors = palette.colors
        if (paletteColors.isEmpty()) return emptyResult(target)

        val specColors = paletteColors.map { SpectralData.colorToMixSpace(it.color) }
        val reflectances = paletteColors.map { SpectralData.colorToReflectance(it.color) }
        val reflectanceLuminances = reflectances.map { SpectralData.reflectanceLuminance(it) }
        val darkChromaticWeights = paletteColors.map { SpectralData.colorDarkChromaticWeight(it.color) }
        val complementaryProfiles = paletteColors.map { SpectralData.colorComplementaryProfile(it.color) }
        val targetLab = srgbToLab(target)
        val targetSpec = SpectralData.colorToMixSpace(target)

        var overallBest: ScoredSolution? = null
        val bestByCount = mutableMapOf<Int, ScoredSolution>()

        fun isBetter(new: ScoredSolution, old: ScoredSolution): Boolean {
            if (new.deltaE < old.deltaE) return true
            if (new.deltaE == old.deltaE) return new.parts.sum() < old.parts.sum()
            return false
        }

        fun updateBest(scored: ScoredSolution) {
            val k = scored.colorCount
            if (overallBest == null || isBetter(scored, overallBest!!)) {
                overallBest = scored
            }
            val existing = bestByCount[k]
            if (existing == null || isBetter(scored, existing)) {
                bestByCount[k] = scored
            }
        }

        val targetArgb = target.toArgb()

        val singleColorScores = mutableListOf<Pair<Int, Double>>()

        // Only stop globally on a verified exact ARGB match (deltaE == 0.0).
        fun isPerfect() = overallBest?.deltaE == 0.0

        /**
         * After finding an exact ARGB match for a subset, scan all totalN values
         * with hill-climbing to find the lowest-total exact match. This yields
         * the simplest ratio (e.g. 11:2:3 instead of 130:24:35).
         */
        fun findMinimalExactMatch(
            subSpec: Array<DoubleArray>,
            subReflectances: Array<DoubleArray>,
            subDarkChromaticWeights: DoubleArray,
            subReflectanceLuminances: DoubleArray,
            subComplementaryProfiles: Array<SpectralData.ComplementaryMixProfile>,
            weights: DoubleArray,
            k: Int,
            subset: IntArray,
        ) {
            var prevParts: IntArray? = null
            for (n in k..MAX_RATIO_SEARCH) {
                val parts = smartRound(weights, n, k)
                if (parts.any { it < 1 }) continue
                if (prevParts != null && parts.contentEquals(prevParts)) continue
                prevParts = parts
                val eval = evaluateCandidate(
                    targetArgb,
                    targetLab,
                    subSpec,
                    subReflectances,
                    subDarkChromaticWeights,
                    subReflectanceLuminances,
                    subComplementaryProfiles,
                    parts,
                )
                val candidate = if (eval.deltaE == 0.0) eval
                else improvePartsLocally(
                    targetArgb,
                    targetLab,
                    subSpec,
                    subReflectances,
                    subDarkChromaticWeights,
                    subReflectanceLuminances,
                    subComplementaryProfiles,
                    eval,
                )
                if (candidate.deltaE == 0.0) {
                    updateBest(
                        ScoredSolution(
                            parts = buildFullParts(paletteColors.size, subset, candidate.parts),
                            mixedColor = candidate.mixedColor,
                            colorCount = k,
                            deltaE = 0.0,
                        )
                    )
                    return
                }
            }
        }

        fun trySubset(subset: IntArray) {
            if (isPerfect()) return
            val k = subset.size
            val subSpec = Array(k) { specColors[subset[it]] }
            val subReflectances = Array(k) { reflectances[subset[it]] }
            val subDarkChromaticWeights = DoubleArray(k) { darkChromaticWeights[subset[it]] }
            val subReflectanceLuminances = DoubleArray(k) { reflectanceLuminances[subset[it]] }
            val subComplementaryProfiles = Array(k) { complementaryProfiles[subset[it]] }

            val weights = solveContinuousForSubset(targetSpec, subSpec) ?: return

            // Pass 1: scan all ratios cheaply. Keep the best seed per stride
            // so hill-climbing starts from diverse totalN values.
            val numStrides = (MAX_RATIO_SEARCH - k) / HILL_CLIMB_STRIDE + 1
            val strideBest = arrayOfNulls<CandidateEvaluation>(numStrides)
            var prevParts: IntArray? = null
            for (n in k..MAX_RATIO_SEARCH) {
                val parts = smartRound(weights, n, k)
                if (parts.any { it < 1 }) continue
                if (prevParts != null && parts.contentEquals(prevParts)) continue
                prevParts = parts

                val eval = evaluateCandidate(
                    targetArgb,
                    targetLab,
                    subSpec,
                    subReflectances,
                    subDarkChromaticWeights,
                    subReflectanceLuminances,
                    subComplementaryProfiles,
                    parts,
                )
                if (eval.deltaE == 0.0) {
                    updateBest(
                        ScoredSolution(
                            parts = buildFullParts(paletteColors.size, subset, eval.parts),
                            mixedColor = eval.mixedColor,
                            colorCount = k,
                            deltaE = 0.0,
                        )
                    )
                    return
                }
                val strideIdx = ((n - k) / HILL_CLIMB_STRIDE).coerceIn(0, numStrides - 1)
                val cur = strideBest[strideIdx]
                if (cur == null || eval.deltaE < cur.deltaE) {
                    strideBest[strideIdx] = eval
                }
            }

            // Pass 2: hill-climb the best seed from each stride.
            for (seed in strideBest) {
                if (seed == null || isPerfect()) continue
                val candidate = improvePartsLocally(
                    targetArgb = targetArgb,
                    targetLab = targetLab,
                    subsetSpec = subSpec,
                    subsetReflectances = subReflectances,
                    subsetDarkChromaticWeights = subDarkChromaticWeights,
                    subsetReflectanceLuminances = subReflectanceLuminances,
                    subsetComplementaryProfiles = subComplementaryProfiles,
                    seedCandidate = seed,
                )
                if (candidate.deltaE == 0.0) {
                    // Found an exact match — scan for the minimal-total equivalent.
                    findMinimalExactMatch(
                        subSpec,
                        subReflectances,
                        subDarkChromaticWeights,
                        subReflectanceLuminances,
                        subComplementaryProfiles,
                        weights,
                        k,
                        subset,
                    )
                    return
                }
                updateBest(
                    ScoredSolution(
                        parts = buildFullParts(paletteColors.size, subset, candidate.parts),
                        mixedColor = candidate.mixedColor,
                        colorCount = k,
                        deltaE = candidate.deltaE,
                    )
                )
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
            singleColorScores += i to dE
            if (dE < PERFECT_MATCH_DELTA_E) {
                updateBest(ScoredSolution(parts, paletteColors[i].color, 1, dE))
            }
        }
        if (isPerfect()) return buildResult(overallBest!!, bestByCount, paletteColors)

        // ── Phase 1: NNLS on full palette → subsets of top candidates ───────

        val fullWeights = solveNnlsFull(targetSpec, specColors)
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

        // ── Phase 2: Exhaustive fallback for small palettes, beam search
        //    for larger ones. Skip when Phase 1 already covered all colours.

        val phase1CoveredAll = paletteColors.size <= NNLS_TOP_K
        val allIndices = paletteColors.indices.toList()
        if (paletteColors.size <= LARGE_PALETTE_SIZE && !phase1CoveredAll) {
            for (k in 2..minOf(allIndices.size, MAX_COLORS_IN_MIX)) {
                if (isPerfect()) break
                forEachCombination(allIndices, k) { subset ->
                    trySubset(subset)
                }
            }
        } else if (paletteColors.size > LARGE_PALETTE_SIZE) {
            // Beam search for large palettes: builds subsets incrementally,
            // evaluating with the actual non-linear mixing model.
            val beamPool = buildBeamPool(
                topCandidates = topCandidates,
                singleColorScores = singleColorScores,
                specColors = specColors,
                targetSpec = targetSpec,
                paletteSize = paletteColors.size,
            )
            beamSearchDecompose(
                targetArgb = targetArgb,
                targetLab = targetLab,
                targetSpec = targetSpec,
                specColors = specColors,
                reflectances = reflectances,
                darkChromaticWeights = darkChromaticWeights,
                reflectanceLuminances = reflectanceLuminances,
                complementaryProfiles = complementaryProfiles,
                pool = beamPool,
                paletteSize = paletteColors.size,
            ) { scored -> updateBest(scored) }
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

    // ── Adaptive ratio ceiling ─────────────────────────────────────────────────

    /**
     * Derive how high the ratio scan needs to go for a given set of NNLS weights.
     *
     * NNLS returns effective-concentration weights (normalised). `smartRound` converts
     * these back to part domain via [SpectralData.effectiveWeightToPartDomain].
     * The needed total parts for a component with part-domain weight `p` is `ceil(1/p)`.
     *
     * Example: 100:1 white:yellow — the ceiling adapts automatically to the
     * current [SpectralData.MIX_CONCENTRATION_EXPONENT].
     *
     * For balanced mixes (e.g. 50/50) this yields a ceiling of ~5.
     * For a 1% tint this yields ~300+. Capped at [MAX_RATIO_SEARCH].
     */
    private fun adaptiveRatioCeiling(weights: DoubleArray): Int {
        val k = weights.size
        val minWeight = weights.filter { it > 1e-9 }.minOrNull() ?: return k
        // Convert from NNLS effective-concentration space back to part domain.
        val minPartDomainWeight = SpectralData.effectiveWeightToPartDomain(minWeight)
        if (minPartDomainWeight < 1e-9) return MAX_RATIO_SEARCH
        // The dominant colour needs at most 1/minPartDomainWeight total parts.
        val estimated = (1.0 / minPartDomainWeight)
        // Add a 25% margin for rounding room and floor at k.
        val ceiling = (estimated * 1.25).toInt().coerceAtLeast(k)
        return ceiling.coerceAtMost(MAX_RATIO_SEARCH)
    }

    // ── Continuous NNLS solvers ────────────────────────────────────────────────

    /**
     * Solve NNLS on the full palette to identify candidate colours.
     * Operates in spectral mixing space (N wavelengths + 1 constraint row).
     * Returns normalised weights (sum to 1).
     */
    private fun solveNnlsFull(
        target: DoubleArray,
        specColors: List<DoubleArray>,
    ): DoubleArray {
        val n = specColors.size
        val sN = SpectralData.N
        val constraintWeight = 50.0
        val m = sN + 1
        val a = Array(m) { DoubleArray(n) }
        for (j in 0 until n) {
            for (lam in 0 until sN) a[lam][j] = specColors[j][lam]
            a[sN][j] = constraintWeight
        }
        val b = DoubleArray(m).also {
            for (lam in 0 until sN) it[lam] = target[lam]
            it[sN] = constraintWeight
        }

        val result = NnlsSolver.solve(a, b)
        val sum = result.x.sum()
        return if (sum > 1e-12) DoubleArray(n) { result.x[it] / sum }
        else DoubleArray(n)
    }

    /**
     * Solve NNLS for a specific colour subset in spectral mixing space.
     * Returns normalised weights or null if no valid solution.
     */
    private fun solveContinuousForSubset(
        target: DoubleArray,
        subsetSpec: Array<DoubleArray>,
    ): DoubleArray? {
        val k = subsetSpec.size
        val sN = SpectralData.N
        val constraintWeight = 50.0
        val m = sN + 1
        val a = Array(m) { DoubleArray(k) }
        for (j in 0 until k) {
            for (lam in 0 until sN) a[lam][j] = subsetSpec[j][lam]
            a[sN][j] = constraintWeight
        }
        val b = DoubleArray(m).also {
            for (lam in 0 until sN) it[lam] = target[lam]
            it[sN] = constraintWeight
        }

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

        val partDomainWeights = DoubleArray(k) {
            SpectralData.effectiveWeightToPartDomain(weights[it])
        }
        val partDomainSum = partDomainWeights.sum()
        if (partDomainSum <= 1e-12) return parts

        val ideal = DoubleArray(k) { partDomainWeights[it] / partDomainSum * totalN }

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

    /**
     * Mix colours using the same spectral model as [SubtractiveMixer],
     * operating on precomputed spectral mixing arrays for speed.
     */
    private fun mixInline(
        specColors: Array<DoubleArray>,
        reflectances: Array<DoubleArray>,
        darkChromaticWeights: DoubleArray,
        reflectanceLuminances: DoubleArray,
        complementaryProfiles: Array<SpectralData.ComplementaryMixProfile>,
        parts: IntArray,
    ): Color =
        SpectralData.mixPreparedToColor(
            mixSpaces = specColors,
            reflectances = reflectances,
            darkChromaticWeights = darkChromaticWeights,
            reflectanceLuminances = reflectanceLuminances,
            complementaryProfiles = complementaryProfiles,
            parts = parts,
        ) ?: SpectralData.reflectanceToColor(reflectances.first())

    /**
     * Like [mixInline] but returns Lab directly, avoiding a sRGB round-trip.
     * Used in [evaluateCandidate] so every candidate evaluation is cheaper.
     */
    private fun mixInlineToLab(
        specColors: Array<DoubleArray>,
        reflectances: Array<DoubleArray>,
        darkChromaticWeights: DoubleArray,
        reflectanceLuminances: DoubleArray,
        complementaryProfiles: Array<SpectralData.ComplementaryMixProfile>,
        parts: IntArray,
    ): Pair<Color, Lab> {
        val color = mixInline(
            specColors,
            reflectances,
            darkChromaticWeights,
            reflectanceLuminances,
            complementaryProfiles,
            parts,
        )
        return color to srgbToLab(color)
    }

    /**
     * Starting from a rounded candidate, hill-climb in integer part space by
     * moving one part at a time between colours (±1, ±2, ±5 steps for coarse
     * phases). This lets decomposition recover exact reproducible mixes that sit
     * near the continuous optimum instead of trusting a single rounded ratio per
     * total.
     */
    private fun improvePartsLocally(
        targetArgb: Int,
        targetLab: Lab,
        subsetSpec: Array<DoubleArray>,
        subsetReflectances: Array<DoubleArray>,
        subsetDarkChromaticWeights: DoubleArray,
        subsetReflectanceLuminances: DoubleArray,
        subsetComplementaryProfiles: Array<SpectralData.ComplementaryMixProfile>,
        seedCandidate: CandidateEvaluation,
    ): CandidateEvaluation {
        var best = seedCandidate
        if (best.deltaE == 0.0) return best

        // Use multi-step moves: larger steps first when far from target, ±1 only
        // when already close. This covers the neighbourhood faster for high ratios.
        val stepSizes = when {
            best.deltaE > 10.0 -> intArrayOf(5, 2, 1)
            best.deltaE > 3.0 -> intArrayOf(2, 1)
            else -> intArrayOf(1)
        }

        val maxIterations = maxOf(16, best.parts.size * 10)

        repeat(maxIterations) {
            var nextBest: CandidateEvaluation? = null

            for (step in stepSizes) {
                for (from in best.parts.indices) {
                    if (best.parts[from] <= step) continue
                    for (to in best.parts.indices) {
                        if (to == from) continue

                        val neighborParts = best.parts.copyOf()
                        neighborParts[from] -= step
                        neighborParts[to] += step

                        val neighbor = evaluateCandidate(
                            targetArgb,
                            targetLab,
                            subsetSpec,
                            subsetReflectances,
                            subsetDarkChromaticWeights,
                            subsetReflectanceLuminances,
                            subsetComplementaryProfiles,
                            neighborParts,
                        )
                        if (neighbor.deltaE == 0.0) return neighbor
                        if (nextBest == null || neighbor.deltaE < nextBest.deltaE) {
                            nextBest = neighbor
                        }
                    }
                }
                // If a larger step already improved, no need to try smaller steps.
                if (nextBest != null && nextBest.deltaE + 1e-9 < best.deltaE) break
            }

            val candidate = nextBest ?: return best
            val improved = candidate.deltaE + 1e-9 < best.deltaE
            if (!improved) return best
            best = candidate
        }

        return best
    }

    private fun evaluateCandidate(
        targetArgb: Int,
        targetLab: Lab,
        subsetSpec: Array<DoubleArray>,
        subsetReflectances: Array<DoubleArray>,
        subsetDarkChromaticWeights: DoubleArray,
        subsetReflectanceLuminances: DoubleArray,
        subsetComplementaryProfiles: Array<SpectralData.ComplementaryMixProfile>,
        parts: IntArray,
    ): CandidateEvaluation {
        val mixedColor = mixInline(
            subsetSpec,
            subsetReflectances,
            subsetDarkChromaticWeights,
            subsetReflectanceLuminances,
            subsetComplementaryProfiles,
            parts,
        )
        val exact = mixedColor.toArgb() == targetArgb
        return CandidateEvaluation(
            parts = parts.copyOf(),
            mixedColor = mixedColor,
            deltaE = if (exact) 0.0 else deltaE(targetLab, srgbToLab(mixedColor)),
        )
    }

    // ── Beam search for large palettes ─────────────────────────────────────

    private fun buildBeamPool(
        topCandidates: List<Int>,
        singleColorScores: List<Pair<Int, Double>>,
        specColors: List<DoubleArray>,
        targetSpec: DoubleArray,
        paletteSize: Int,
    ): List<Int> {
        val pool = linkedSetOf<Int>()
        // 1. NNLS top-K candidates.
        topCandidates.forEach { pool += it }
        // 2. Top single-color matches by Delta E.
        singleColorScores
            .sortedBy { it.second }
            .map { it.first }
            .take(4)
            .forEach { pool += it }
        // 3. Spectral-residual colours: find the best NNLS approximation's
        //    residual and add palette colours that best cover uncovered bands.
        if (pool.size < minOf(BEAM_POOL_SIZE, paletteSize)) {
            val sN = SpectralData.N
            // Approximate target with equal weight of current pool colours.
            val approx = DoubleArray(sN)
            val poolList = pool.toList()
            for (idx in poolList) {
                for (lam in 0 until sN) approx[lam] += specColors[idx][lam]
            }
            for (lam in 0 until sN) approx[lam] /= poolList.size
            // Residual = difference in mix space.
            val residual = DoubleArray(sN) { targetSpec[it] - approx[it] }
            val residualNorm = residual.sumOf { it * it }
            if (residualNorm > 1e-12) {
                // Score each non-pool colour by how well it aligns with the residual.
                val candidates = (0 until paletteSize)
                    .filter { it !in pool }
                    .map { idx ->
                        var dot = 0.0
                        for (lam in 0 until sN) dot += specColors[idx][lam] * residual[lam]
                        idx to dot
                    }
                    .sortedByDescending { it.second }
                    .take(3)
                candidates.forEach { pool += it.first }
            }
        }
        return pool.toList().take(minOf(BEAM_POOL_SIZE, paletteSize))
    }

    /**
     * Beam search over colour subsets for large palettes.
     *
     * Seeds from all pairs in the pool, then iteratively expands the best
     * candidates by one colour at a time. Evaluates using the actual non-linear
     * mixing model ([mixInline]) so scoring is exact.
     */
    private fun beamSearchDecompose(
        targetArgb: Int,
        targetLab: Lab,
        targetSpec: DoubleArray,
        specColors: List<DoubleArray>,
        reflectances: List<DoubleArray>,
        darkChromaticWeights: List<Double>,
        reflectanceLuminances: List<Double>,
        complementaryProfiles: List<SpectralData.ComplementaryMixProfile>,
        pool: List<Int>,
        paletteSize: Int,
        onResult: (ScoredSolution) -> Unit,
    ): Boolean {

        fun bestRatioForSubset(
            subsetIndices: IntArray,
            subsetSpec: Array<DoubleArray>,
            subsetReflectances: Array<DoubleArray>,
            subsetDarkChromaticWeights: DoubleArray,
            subsetReflectanceLuminances: DoubleArray,
            subsetComplementaryProfiles: Array<SpectralData.ComplementaryMixProfile>,
            maxTotal: Int,
            refine: Boolean = false,
        ): BeamEntry? {
            val k = subsetIndices.size
            val weights = solveContinuousForSubset(targetSpec, subsetSpec) ?: return null

            if (!refine) {
                // Coarse: just find the globally best ratio (no hill-climb).
                var bestEval: CandidateEvaluation? = null
                var prevParts: IntArray? = null
                for (n in k..maxTotal) {
                    val parts = smartRound(weights, n, k)
                    if (parts.any { it < 1 }) continue
                    if (prevParts != null && parts.contentEquals(prevParts)) continue
                    prevParts = parts
                    val eval = evaluateCandidate(
                        targetArgb,
                        targetLab,
                        subsetSpec,
                        subsetReflectances,
                        subsetDarkChromaticWeights,
                        subsetReflectanceLuminances,
                        subsetComplementaryProfiles,
                        parts,
                    )
                    if (eval.deltaE == 0.0) {
                        return BeamEntry(
                            subsetIndices,
                            subsetSpec,
                            subsetReflectances,
                            subsetDarkChromaticWeights,
                            subsetReflectanceLuminances,
                            subsetComplementaryProfiles,
                            eval.parts,
                            eval.mixedColor,
                            0.0,
                        )
                    }
                    if (bestEval == null || eval.deltaE < bestEval.deltaE) {
                        bestEval = eval
                    }
                }
                val best = bestEval ?: return null
                return BeamEntry(
                    subsetIndices,
                    subsetSpec,
                    subsetReflectances,
                    subsetDarkChromaticWeights,
                    subsetReflectanceLuminances,
                    subsetComplementaryProfiles,
                    best.parts,
                    best.mixedColor,
                    best.deltaE,
                )
            }

            // Refine: stratified sampling + hill-climb (same approach as trySubset).
            val numStrides = (maxTotal - k) / HILL_CLIMB_STRIDE + 1
            val strideBest = arrayOfNulls<CandidateEvaluation>(numStrides)
            var prevParts: IntArray? = null
            for (n in k..maxTotal) {
                val parts = smartRound(weights, n, k)
                if (parts.any { it < 1 }) continue
                if (prevParts != null && parts.contentEquals(prevParts)) continue
                prevParts = parts
                val eval = evaluateCandidate(
                    targetArgb,
                    targetLab,
                    subsetSpec,
                    subsetReflectances,
                    subsetDarkChromaticWeights,
                    subsetReflectanceLuminances,
                    subsetComplementaryProfiles,
                    parts,
                )
                if (eval.deltaE == 0.0) {
                    return BeamEntry(
                        subsetIndices,
                        subsetSpec,
                        subsetReflectances,
                        subsetDarkChromaticWeights,
                        subsetReflectanceLuminances,
                        subsetComplementaryProfiles,
                        eval.parts,
                        eval.mixedColor,
                        0.0,
                    )
                }
                val strideIdx = ((n - k) / HILL_CLIMB_STRIDE).coerceIn(0, numStrides - 1)
                val cur = strideBest[strideIdx]
                if (cur == null || eval.deltaE < cur.deltaE) {
                    strideBest[strideIdx] = eval
                }
            }
            var bestResult: BeamEntry? = null
            for (seed in strideBest) {
                if (seed == null) continue
                val refined = improvePartsLocally(
                    targetArgb,
                    targetLab,
                    subsetSpec,
                    subsetReflectances,
                    subsetDarkChromaticWeights,
                    subsetReflectanceLuminances,
                    subsetComplementaryProfiles,
                    seed,
                )
                if (refined.deltaE == 0.0) {
                    return BeamEntry(
                        subsetIndices,
                        subsetSpec,
                        subsetReflectances,
                        subsetDarkChromaticWeights,
                        subsetReflectanceLuminances,
                        subsetComplementaryProfiles,
                        refined.parts,
                        refined.mixedColor,
                        0.0,
                    )
                }
                if (bestResult == null || refined.deltaE < bestResult.deltaE) {
                    bestResult = BeamEntry(
                        subsetIndices,
                        subsetSpec,
                        subsetReflectances,
                        subsetDarkChromaticWeights,
                        subsetReflectanceLuminances,
                        subsetComplementaryProfiles,
                        refined.parts,
                        refined.mixedColor,
                        refined.deltaE,
                    )
                }
            }
            return bestResult
        }

        fun emitEntry(entry: BeamEntry) {
            onResult(
                ScoredSolution(
                    parts = buildFullParts(paletteSize, entry.subsetIndices, entry.bestParts),
                    mixedColor = entry.mixedColor,
                    colorCount = entry.subsetIndices.size,
                    deltaE = entry.deltaE,
                )
            )
        }

        fun refineBeam(beam: MutableList<BeamEntry>): Boolean {
            for (i in beam.indices) {
                val e = beam[i]
                if (e.deltaE == 0.0 || e.deltaE < PERFECT_MATCH_DELTA_E) continue
                val refined = improvePartsLocally(
                    targetArgb,
                    targetLab,
                    e.subsetSpec,
                    e.subsetReflectances,
                    e.subsetDarkChromaticWeights,
                    e.subsetReflectanceLuminances,
                    e.subsetComplementaryProfiles,
                    CandidateEvaluation(e.bestParts, e.mixedColor, e.deltaE),
                )
                if (refined.deltaE < e.deltaE) {
                    beam[i] = BeamEntry(
                        e.subsetIndices,
                        e.subsetSpec,
                        e.subsetReflectances,
                        e.subsetDarkChromaticWeights,
                        e.subsetReflectanceLuminances,
                        e.subsetComplementaryProfiles,
                        refined.parts,
                        refined.mixedColor,
                        refined.deltaE,
                    )
                }
                if (refined.deltaE == 0.0) return true
            }
            return false
        }

        // ── Seed generation: all pairs and triples ─────────────────────────

        val beam = mutableListOf<BeamEntry>()

        for (seedK in 2..minOf(3, pool.size)) {
            forEachCombination(pool, seedK) { subset ->
                val subSpec = Array(subset.size) { specColors[subset[it]] }
                val subReflectances = Array(subset.size) { reflectances[subset[it]] }
                val subDarkChromaticWeights = DoubleArray(subset.size) { darkChromaticWeights[subset[it]] }
                val subReflectanceLuminances = DoubleArray(subset.size) { reflectanceLuminances[subset[it]] }
                val subComplementaryProfiles = Array(subset.size) { complementaryProfiles[subset[it]] }
                val entry = bestRatioForSubset(
                    subset,
                    subSpec,
                    subReflectances,
                    subDarkChromaticWeights,
                    subReflectanceLuminances,
                    subComplementaryProfiles,
                    BEAM_COARSE_MAX_TOTAL,
                )
                if (entry != null) {
                    beam += entry
                    if (entry.deltaE == 0.0) {
                        emitEntry(entry)
                        return true
                    }
                }
            }
        }

        beam.sortBy { it.deltaE }
        while (beam.size > BEAM_WIDTH) beam.removeAt(beam.lastIndex)
        if (refineBeam(beam)) {
            beam.firstOrNull { it.deltaE == 0.0 }?.let { emitEntry(it); return true }
        }

        // ── Beam expansion ──────────────────────────────────────────────────

        for (depth in 1..BEAM_MAX_DEPTH) {
            val expansions = mutableListOf<BeamEntry>()

            for (entry in beam) {
                if (entry.deltaE < PERFECT_MATCH_DELTA_E) {
                    expansions += entry
                    continue
                }
                val existing = entry.subsetIndices.toSet()
                for (c in pool) {
                    if (c in existing) continue
                    val newSubset = entry.subsetIndices + c
                    val newSubSpec = Array(newSubset.size) { specColors[newSubset[it]] }
                    val newSubReflectances = Array(newSubset.size) { reflectances[newSubset[it]] }
                    val newSubDarkChromaticWeights = DoubleArray(newSubset.size) { darkChromaticWeights[newSubset[it]] }
                    val newSubReflectanceLuminances = DoubleArray(newSubset.size) { reflectanceLuminances[newSubset[it]] }
                    val newSubComplementaryProfiles = Array(newSubset.size) { complementaryProfiles[newSubset[it]] }
                    val expanded = bestRatioForSubset(
                        newSubset,
                        newSubSpec,
                        newSubReflectances,
                        newSubDarkChromaticWeights,
                        newSubReflectanceLuminances,
                        newSubComplementaryProfiles,
                        BEAM_COARSE_MAX_TOTAL,
                    )
                    if (expanded != null) {
                        expansions += expanded
                        if (expanded.deltaE == 0.0) {
                            emitEntry(expanded)
                            return true
                        }
                    }
                }
            }

            // Deduplicate, prune, and refine survivors.
            beam.clear()
            val bestBySubset = linkedMapOf<List<Int>, BeamEntry>()
            for (e in expansions) {
                val key = e.subsetIndices.sorted()
                val prev = bestBySubset[key]
                if (prev == null || e.deltaE < prev.deltaE) {
                    bestBySubset[key] = e
                }
            }
            beam.addAll(bestBySubset.values)
            beam.sortBy { it.deltaE }
            while (beam.size > BEAM_WIDTH) beam.removeAt(beam.lastIndex)
            if (refineBeam(beam)) {
                beam.firstOrNull { it.deltaE == 0.0 }?.let { emitEntry(it); return true }
            }
        }

        // ── Final refinement: full ratio search on top candidates ───────────

        var foundPerfect = false
        for (entry in beam.take(BEAM_FINE_CANDIDATES)) {
            val fullEntry = bestRatioForSubset(
                entry.subsetIndices,
                entry.subsetSpec,
                entry.subsetReflectances,
                entry.subsetDarkChromaticWeights,
                entry.subsetReflectanceLuminances,
                entry.subsetComplementaryProfiles,
                MAX_RATIO_SEARCH,
                refine = true,
            )
            if (fullEntry != null) {
                emitEntry(fullEntry)
                if (fullEntry.deltaE == 0.0) {
                    foundPerfect = true
                    break
                }
            }
            emitEntry(entry)
        }

        if (!foundPerfect) {
            for (entry in beam) {
                emitEntry(entry)
            }
        }

        return foundPerfect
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

    private data class CandidateEvaluation(
        val parts: IntArray,
        val mixedColor: Color,
        val deltaE: Double,
    )

    private class BeamEntry(
        val subsetIndices: IntArray,
        val subsetSpec: Array<DoubleArray>,
        val subsetReflectances: Array<DoubleArray>,
        val subsetDarkChromaticWeights: DoubleArray,
        val subsetReflectanceLuminances: DoubleArray,
        val subsetComplementaryProfiles: Array<SpectralData.ComplementaryMixProfile>,
        val bestParts: IntArray,
        val mixedColor: Color,
        val deltaE: Double,
    )

    /**
     * Map Delta E to a 0–100 percentage.
     * Delta E 0 → 100%, Delta E ≥ 100 → 0%.
     */
    private fun deltaEToPercentage(deltaE: Double): Double =
        ((1.0 - deltaE / 100.0) * 100).coerceIn(0.0, 100.0)

    // ── Colour-space conversions ─────────────────────────────────────────────

    private fun srgbChannelToLinear(v: Float): Double =
        SpectralData.srgbChannelToLinear(v.toDouble())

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
