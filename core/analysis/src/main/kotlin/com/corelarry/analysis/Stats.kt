package com.corelarry.analysis

import org.hipparchus.distribution.continuous.ChiSquaredDistribution
import org.hipparchus.distribution.continuous.TDistribution
import org.hipparchus.stat.correlation.SpearmansCorrelation
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/** Small, dependency-light statistics toolbox. Distributions and Spearman come from Hipparchus. */
object Stats {

    fun mean(x: DoubleArray): Double = if (x.isEmpty()) Double.NaN else x.sum() / x.size

    fun variance(x: DoubleArray): Double {
        if (x.size < 2) return 0.0
        val m = mean(x)
        return x.sumOf { (it - m) * (it - m) } / (x.size - 1)
    }

    fun isConstant(x: DoubleArray): Boolean = x.isEmpty() || x.all { it == x[0] }

    fun pearson(x: DoubleArray, y: DoubleArray): Double {
        require(x.size == y.size)
        if (x.size < 2 || isConstant(x) || isConstant(y)) return Double.NaN
        val mx = mean(x)
        val my = mean(y)
        var sxy = 0.0
        var sxx = 0.0
        var syy = 0.0
        for (i in x.indices) {
            val dx = x[i] - mx
            val dy = y[i] - my
            sxy += dx * dy
            sxx += dx * dx
            syy += dy * dy
        }
        return (sxy / sqrt(sxx * syy)).coerceIn(-1.0, 1.0)
    }

    fun spearman(x: DoubleArray, y: DoubleArray): Double {
        require(x.size == y.size)
        if (x.size < 2 || isConstant(x) || isConstant(y)) return Double.NaN
        return SpearmansCorrelation().correlation(x, y).coerceIn(-1.0, 1.0)
    }

    /** Point-biserial correlation is Pearson's r with one 0/1 variable. */
    fun pointBiserial(binary: DoubleArray, numeric: DoubleArray): Double = pearson(binary, numeric)

    /** Phi coefficient of two 0/1 variables, which equals Pearson's r. */
    fun phi(a: DoubleArray, b: DoubleArray): Double = pearson(a, b)

    /** Standardized mean difference (group 1 minus group 0) using the pooled standard deviation. */
    fun cohensD(binary: DoubleArray, numeric: DoubleArray): Double {
        val g1 = ArrayList<Double>()
        val g0 = ArrayList<Double>()
        for (i in binary.indices) if (binary[i] >= 0.5) g1 += numeric[i] else g0 += numeric[i]
        if (g1.size < 2 || g0.size < 2) return Double.NaN
        val a = g1.toDoubleArray()
        val b = g0.toDoubleArray()
        val pooled = sqrt(((a.size - 1) * variance(a) + (b.size - 1) * variance(b)) / (a.size + b.size - 2))
        return if (pooled == 0.0) Double.NaN else (mean(a) - mean(b)) / pooled
    }

    fun meanDifference(binary: DoubleArray, numeric: DoubleArray): Double {
        var s1 = 0.0; var n1 = 0; var s0 = 0.0; var n0 = 0
        for (i in binary.indices) if (binary[i] >= 0.5) { s1 += numeric[i]; n1++ } else { s0 += numeric[i]; n0++ }
        return if (n1 == 0 || n0 == 0) Double.NaN else s1 / n1 - s0 / n0
    }

    /** Cramer's V for a contingency table (rows x cols of counts). */
    fun cramersV(table: Array<DoubleArray>): Double {
        val rows = table.size
        val cols = table.firstOrNull()?.size ?: return Double.NaN
        val total = table.sumOf { it.sum() }
        if (total == 0.0 || rows < 2 || cols < 2) return Double.NaN
        val rowSums = DoubleArray(rows) { table[it].sum() }
        val colSums = DoubleArray(cols) { c -> table.sumOf { it[c] } }
        var chi2 = 0.0
        for (r in 0 until rows) for (c in 0 until cols) {
            val expected = rowSums[r] * colSums[c] / total
            if (expected > 0) chi2 += (table[r][c] - expected).let { it * it } / expected
        }
        return sqrt(chi2 / (total * (min(rows, cols) - 1)))
    }

    /** Two-sided p-value for correlation [r] with an effective sample size [nEff] (t-test, df = nEff - 2). */
    fun pValueForR(r: Double, nEff: Double): Double {
        if (r.isNaN() || nEff <= 3.0) return 1.0
        val df = nEff - 2.0
        val ar = min(abs(r), 1.0)
        if (ar >= 1.0) return 0.0
        val t = ar * sqrt(df / (1.0 - ar * ar))
        return (2.0 * TDistribution(df).cumulativeProbability(-t)).coerceIn(0.0, 1.0)
    }

    /** p-value for a phi coefficient via chi-square with 1 degree of freedom: chi2 = nEff * phi^2. */
    fun pValueForPhi(phi: Double, nEff: Double): Double {
        if (phi.isNaN() || nEff <= 0) return 1.0
        val chi2 = nEff * phi * phi
        return (1.0 - ChiSquaredDistribution(1.0).cumulativeProbability(chi2)).coerceIn(0.0, 1.0)
    }

    /** Lag-1 autocorrelation of a sequence, using only consecutive-day pairs. */
    fun lag1Autocorrelation(days: LongArray, v: DoubleArray): Double {
        if (v.size < 3) return 0.0
        val byDay = HashMap<Long, Double>(v.size * 2)
        for (i in days.indices) byDay[days[i]] = v[i]
        val a = ArrayList<Double>()
        val b = ArrayList<Double>()
        for (i in days.indices) {
            val next = byDay[days[i] + 1] ?: continue
            a += v[i]; b += next
        }
        if (a.size < 3) return 0.0
        val r = pearson(a.toDoubleArray(), b.toDoubleArray())
        return if (r.isNaN()) 0.0 else r
    }

    /**
     * Effective sample size under autocorrelation:
     * n_eff = n (1 - r1 r2) / (1 + r1 r2). Negative products are clamped to 0 (never inflates n).
     */
    fun effectiveN(n: Int, r1: Double, r2: Double): Double {
        val prod = (r1 * r2).coerceIn(0.0, 0.99)
        val eff = n * (1.0 - prod) / (1.0 + prod)
        return max(3.0, min(n.toDouble(), eff))
    }

    /** Benjamini-Hochberg false discovery rate adjustment. Returns q-values in input order. */
    fun benjaminiHochberg(p: DoubleArray): DoubleArray {
        val m = p.size
        if (m == 0) return DoubleArray(0)
        val order = p.indices.sortedBy { p[it] }
        val q = DoubleArray(m)
        var running = 1.0
        for (rank in m downTo 1) {
            val idx = order[rank - 1]
            running = min(running, p[idx] * m / rank)
            q[idx] = running.coerceIn(0.0, 1.0)
        }
        return q
    }

    /**
     * Circular-shift permutation test. Shifting y relative to x keeps each series' own
     * autocorrelation intact, so it is a valid null for time series. Two-sided.
     */
    fun circularShiftPermutationP(
        x: DoubleArray,
        y: DoubleArray,
        statistic: (DoubleArray, DoubleArray) -> Double,
        iterations: Int,
        rng: Random,
    ): Double {
        val n = x.size
        if (n < 4 || iterations <= 0) return 1.0
        val observed = abs(statistic(x, y))
        if (observed.isNaN()) return 1.0
        var extreme = 0
        val shifted = DoubleArray(n)
        repeat(iterations) {
            val k = 1 + rng.nextInt(n - 1)
            for (i in 0 until n) shifted[i] = y[(i + k) % n]
            val s = abs(statistic(x, shifted))
            if (!s.isNaN() && s >= observed - 1e-12) extreme++
        }
        return (1.0 + extreme) / (1.0 + iterations)
    }
}
