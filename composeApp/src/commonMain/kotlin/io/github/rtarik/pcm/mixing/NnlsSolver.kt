package io.github.rtarik.pcm.mixing

/**
 * Non-Negative Least Squares (NNLS) solver — Lawson & Hanson algorithm.
 *
 * Given matrix **A** (m × n) and vector **b** (m), finds **x** ≥ 0 that
 * minimises ‖Ax − b‖².
 *
 * The implementation is intentionally self-contained (no linear-algebra
 * library) because the matrices are tiny: m = 3 (RGB channels), n = palette
 * size (typically 5–20).
 */
object NnlsSolver {

    data class Result(
        /** Solution vector of length n. All elements ≥ 0. */
        val x: DoubleArray,
        /** ‖Ax − b‖₂ */
        val residualNorm: Double,
    )

    private const val MAX_ITER = 500
    private const val TOL = 1e-12

    /**
     * Solve min ‖Ax − b‖² subject to x ≥ 0.
     *
     * @param a  matrix stored row-major: `a[row][col]`, dimensions m × n.
     * @param b  vector of length m.
     * @return   [Result] with the non-negative solution and the residual norm.
     */
    fun solve(a: Array<DoubleArray>, b: DoubleArray): Result {
        val m = a.size
        val n = if (m > 0) a[0].size else 0

        // x starts at zero; all indices in the "zero set" Z.
        val x = DoubleArray(n)
        val passive = BooleanArray(n) // true = in passive set P

        // Precompute A^T·A and A^T·b for the gradient.
        val atb = DoubleArray(n)
        for (j in 0 until n) {
            var s = 0.0
            for (i in 0 until m) s += a[i][j] * b[i]
            atb[j] = s
        }

        var iter = 0
        while (iter < MAX_ITER) {
            // Gradient w = A^T (b − Ax).
            val w = gradient(a, b, x, n, m)

            // Find max w_t among indices in Z (passive[t] == false).
            var maxW = -Double.MAX_VALUE
            var t = -1
            for (j in 0 until n) {
                if (!passive[j] && w[j] > maxW) {
                    maxW = w[j]
                    t = j
                }
            }

            // If no improving variable or improvement is negligible, we're done.
            if (t == -1 || maxW <= TOL) break

            // Move t from Z to P.
            passive[t] = true

            // Inner loop: solve unconstrained LS on passive columns, fix negatives.
            var innerIter = 0
            while (innerIter < MAX_ITER) {
                // Solve least squares on passive set.
                val s = solvePassive(a, b, passive, n, m)

                // Check if all passive components are positive.
                var allPositive = true
                for (j in 0 until n) {
                    if (passive[j] && s[j] <= TOL) {
                        allPositive = false
                        break
                    }
                }
                if (allPositive) {
                    for (j in 0 until n) x[j] = s[j]
                    break
                }

                // Find alpha = min over { j in P : s[j] <= 0 } of x[j] / (x[j] - s[j]).
                var alpha = Double.MAX_VALUE
                for (j in 0 until n) {
                    if (passive[j] && s[j] <= TOL) {
                        val a2 = x[j] / (x[j] - s[j])
                        if (a2 < alpha) alpha = a2
                    }
                }

                // Update x ← x + alpha * (s − x), move zero'd entries back to Z.
                for (j in 0 until n) {
                    x[j] += alpha * (s[j] - x[j])
                    if (passive[j] && x[j] <= TOL) {
                        x[j] = 0.0
                        passive[j] = false
                    }
                }
                innerIter++
            }
            iter++
        }

        // Clamp any tiny negatives.
        for (j in 0 until n) if (x[j] < 0.0) x[j] = 0.0

        return Result(x, residualNorm(a, b, x, m, n))
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    /** w = A^T (b − Ax) */
    private fun gradient(
        a: Array<DoubleArray>,
        b: DoubleArray,
        x: DoubleArray,
        n: Int,
        m: Int,
    ): DoubleArray {
        // r = b − Ax
        val r = DoubleArray(m)
        for (i in 0 until m) {
            var ax = 0.0
            for (j in 0 until n) ax += a[i][j] * x[j]
            r[i] = b[i] - ax
        }
        // w = A^T r
        val w = DoubleArray(n)
        for (j in 0 until n) {
            var s = 0.0
            for (i in 0 until m) s += a[i][j] * r[i]
            w[j] = s
        }
        return w
    }

    /** ‖Ax − b‖₂ */
    private fun residualNorm(
        a: Array<DoubleArray>,
        b: DoubleArray,
        x: DoubleArray,
        m: Int,
        n: Int,
    ): Double {
        var norm = 0.0
        for (i in 0 until m) {
            var ax = 0.0
            for (j in 0 until n) ax += a[i][j] * x[j]
            val d = ax - b[i]
            norm += d * d
        }
        return kotlin.math.sqrt(norm)
    }

    /**
     * Solve the unconstrained least-squares sub-problem on the passive set
     * using the normal equations solved via Gaussian elimination.
     *
     * Returns a full-length vector with zeros for non-passive entries.
     */
    private fun solvePassive(
        a: Array<DoubleArray>,
        b: DoubleArray,
        passive: BooleanArray,
        n: Int,
        m: Int,
    ): DoubleArray {
        val result = DoubleArray(n)

        // Gather passive column indices.
        val pIdx = mutableListOf<Int>()
        for (j in 0 until n) if (passive[j]) pIdx.add(j)
        val p = pIdx.size
        if (p == 0) return result

        // Build A_P (m × p) and compute A_P^T A_P (p × p) and A_P^T b (p).
        val ata = Array(p) { DoubleArray(p) }
        val atb2 = DoubleArray(p)
        for (pi in 0 until p) {
            val ji = pIdx[pi]
            for (pj in pi until p) {
                val jj = pIdx[pj]
                var s = 0.0
                for (i in 0 until m) s += a[i][ji] * a[i][jj]
                ata[pi][pj] = s
                ata[pj][pi] = s
            }
            var s = 0.0
            for (i in 0 until m) s += a[i][ji] * b[i]
            atb2[pi] = s
        }

        // Gaussian elimination with partial pivoting on [ata | atb2].
        val aug = Array(p) { r -> DoubleArray(p + 1).also { row ->
            for (c in 0 until p) row[c] = ata[r][c]
            row[p] = atb2[r]
        } }

        for (col in 0 until p) {
            // Pivot.
            var maxVal = kotlin.math.abs(aug[col][col])
            var maxRow = col
            for (row in col + 1 until p) {
                val v = kotlin.math.abs(aug[row][col])
                if (v > maxVal) { maxVal = v; maxRow = row }
            }
            if (maxRow != col) {
                val tmp = aug[col]; aug[col] = aug[maxRow]; aug[maxRow] = tmp
            }
            val pivot = aug[col][col]
            if (kotlin.math.abs(pivot) < 1e-14) continue // singular

            for (row in col + 1 until p) {
                val factor = aug[row][col] / pivot
                for (c in col until p + 1) aug[row][c] -= factor * aug[col][c]
            }
        }

        // Back substitution.
        val sol = DoubleArray(p)
        for (row in p - 1 downTo 0) {
            var s = aug[row][p]
            for (c in row + 1 until p) s -= aug[row][c] * sol[c]
            val d = aug[row][row]
            sol[row] = if (kotlin.math.abs(d) < 1e-14) 0.0 else s / d
        }

        for (pi in 0 until p) result[pIdx[pi]] = sol[pi]
        return result
    }
}
