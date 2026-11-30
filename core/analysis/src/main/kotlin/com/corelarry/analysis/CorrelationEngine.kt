package com.corelarry.analysis

import com.corelarry.model.CorrelationMethod
import com.corelarry.model.CorrelationResult
import kotlinx.datetime.Instant
import org.hipparchus.distribution.continuous.NormalDistribution
import kotlin.math.abs
import kotlin.random.Random

data class AnalysisConfig(
    /** Lags 0..maxLag days are tested; lag > 0 is tested in both directions. */
    val maxLag: Int = 7,
    /** Minimum number of shared days before a pair is tested at all. */
    val minOverlap: Int = 14,
    /** Only results with a BH q-value below this are surfaced. */
    val qThreshold: Double = 0.1,
    /** Use first differences for numeric series so shared trends do not look like correlation. */
    val detrend: Boolean = false,
    /** Window (days after a trigger day) for the event-triggered test. 0 disables it. */
    val eventWindowDays: Int = 3,
    val permutations: Int = 500,
    /** When true, promising pairs are re-checked with a circular-shift permutation test. */
    val permutationRefine: Boolean = true,
    val seed: Long = 42L,
)

/** Day-aligned sample pairs: (a on day t, b on day t + lag). */
class Aligned(val days: LongArray, val x: DoubleArray, val y: DoubleArray) {
    val n: Int get() = days.size
}

class PairTest(
    val method: CorrelationMethod,
    val effect: Double,
    val secondary: Double?,
    val p: Double,
    val n: Int,
    val nEff: Double,
)

class CorrelationEngine(private val config: AnalysisConfig = AnalysisConfig()) {

    fun prepare(series: DailySeries): DailySeries = if (config.detrend) series.differenced() else series

    fun align(a: DailySeries, b: DailySeries, lag: Int): Aligned {
        val days = a.values.keys.filter { b.values.containsKey(it + lag) }.sorted()
        val x = DoubleArray(days.size) { a.values.getValue(days[it]) }
        val y = DoubleArray(days.size) { b.values.getValue(days[it] + lag) }
        return Aligned(days.toLongArray(), x, y)
    }

    /** Raw sample pairs, used by the scatter plot. */
    fun pairedPoints(a: DailySeries, b: DailySeries, lag: Int): List<Pair<Double, Double>> {
        val al = align(a, b, lag)
        return List(al.n) { al.x[it] to al.y[it] }
    }

    /** Step B + D for one pair at one lag. Returns null when the pair cannot be tested honestly. */
    fun testPair(a: DailySeries, b: DailySeries, lag: Int): PairTest? {
        val al = align(a, b, lag)
        if (al.n < config.minOverlap) return null
        if (Stats.isConstant(al.x) || Stats.isConstant(al.y)) return null
        if (a.kind == SeriesKind.BINARY && !hasBothGroups(al.x)) return null
        if (b.kind == SeriesKind.BINARY && !hasBothGroups(al.y)) return null

        val r1 = Stats.lag1Autocorrelation(al.days, al.x)
        val r2 = Stats.lag1Autocorrelation(al.days, al.y)
        val nEff = Stats.effectiveN(al.n, r1, r2)
        if (nEff < 4.0) return null

        val method: CorrelationMethod
        val effect: Double
        val secondary: Double?
        var p: Double
        val statistic: (DoubleArray, DoubleArray) -> Double

        when {
            a.kind == SeriesKind.NUMERIC && b.kind == SeriesKind.NUMERIC -> {
                method = CorrelationMethod.SPEARMAN
                effect = Stats.spearman(al.x, al.y)
                secondary = Stats.pearson(al.x, al.y)
                p = Stats.pValueForR(effect, nEff)
                statistic = Stats::spearman
            }
            a.kind == SeriesKind.BINARY && b.kind == SeriesKind.NUMERIC -> {
                method = CorrelationMethod.POINT_BISERIAL
                effect = Stats.pointBiserial(al.x, al.y)
                secondary = Stats.cohensD(al.x, al.y)
                p = Stats.pValueForR(effect, nEff)
                statistic = Stats::pearson
            }
            a.kind == SeriesKind.NUMERIC && b.kind == SeriesKind.BINARY -> {
                method = CorrelationMethod.POINT_BISERIAL
                effect = Stats.pointBiserial(al.y, al.x)
                secondary = Stats.cohensD(al.y, al.x)
                p = Stats.pValueForR(effect, nEff)
                statistic = Stats::pearson
            }
            else -> {
                method = CorrelationMethod.PHI
                effect = Stats.phi(al.x, al.y)
                secondary = null
                p = Stats.pValueForPhi(effect, nEff)
                statistic = Stats::pearson
            }
        }
        if (effect.isNaN()) return null

        if (config.permutationRefine && config.permutations > 0 && p < 0.05) {
            val rng = Random(config.seed + a.key.hashCode() * 31L + b.key.hashCode() + lag)
            val pPerm = Stats.circularShiftPermutationP(al.x, al.y, statistic, config.permutations, rng)
            // Veto only: the permutation p-value has a floor of 1/(iterations+1), which would make
            // strong effects unable to survive FDR correction. It can only downgrade a result.
            if (pPerm >= 0.05) p = maxOf(p, pPerm)
        }
        return PairTest(method, effect, secondary?.takeIf { !it.isNaN() }, p, al.n, nEff)
    }

    /**
     * Event-triggered test: is [outcome] different on the 1..W days after a [trigger] day
     * than on baseline days? Effect is Cohen's d; the p-value comes from a circular-shift
     * permutation of the trigger days.
     */
    fun testEvent(trigger: DailySeries, outcome: DailySeries, window: Int): PairTest? {
        if (trigger.kind != SeriesKind.BINARY || outcome.kind != SeriesKind.NUMERIC || window < 1) return null
        val outDays = outcome.values.keys.sorted()
        if (outDays.size < config.minOverlap) return null
        val lo = outDays.first()
        val hi = outDays.last()
        val span = (hi - lo + 1).toInt()
        val trig = trigger.values.filter { it.value >= 0.5 && it.key in lo..hi }.keys.sorted().toLongArray()
        if (trig.size < 3) return null
        val idx = IntArray(outDays.size) { (outDays[it] - lo).toInt() }
        val vals = DoubleArray(outDays.size) { outcome.values.getValue(outDays[it]) }

        fun groups(shift: Int, wrap: Boolean): Pair<DoubleArray, DoubleArray> {
            val win = BooleanArray(span)
            val trg = BooleanArray(span)
            for (t in trig) {
                val base = ((t - lo).toInt() + shift) % span
                trg[base] = true
                for (w in 1..window) {
                    var i = base + w
                    if (i >= span) { if (!wrap) break; i %= span }
                    win[i] = true
                }
            }
            val g1 = ArrayList<Double>()
            val g0 = ArrayList<Double>()
            for (k in idx.indices) {
                val i = idx[k]
                if (trg[i]) continue
                if (win[i]) g1 += vals[k] else g0 += vals[k]
            }
            return g1.toDoubleArray() to g0.toDoubleArray()
        }

        val (obs1, obs0) = groups(0, wrap = false)
        if (obs1.size < 3 || obs0.size < 3) return null
        val observedDiff = Stats.mean(obs1) - Stats.mean(obs0)
        val flag = DoubleArray(obs1.size + obs0.size) { if (it < obs1.size) 1.0 else 0.0 }
        val d = Stats.cohensD(flag, obs1 + obs0)
        if (d.isNaN()) return null

        val rng = Random(config.seed + trigger.key.hashCode() * 31L + outcome.key.hashCode())
        var extreme = 0
        val iterations = config.permutations.coerceAtLeast(100)
        val nullDiffs = ArrayList<Double>(iterations)
        repeat(iterations) {
            val k = if (span > 1) 1 + rng.nextInt(span - 1) else 0
            val (g1, g0) = groups(k, wrap = true)
            if (g1.size >= 2 && g0.size >= 2) {
                val diff = Stats.mean(g1) - Stats.mean(g0)
                nullDiffs += diff
                if (abs(diff) >= abs(observedDiff) - 1e-12) extreme++
            }
        }
        var p = (1.0 + extreme) / (1.0 + iterations)
        // Sparse tail: the empirical p-value has little resolution, so use a normal
        // approximation of the permutation null instead.
        if (extreme < 5 && nullDiffs.size >= 50) {
            val arr = nullDiffs.toDoubleArray()
            val sd = kotlin.math.sqrt(Stats.variance(arr))
            if (sd > 0.0) {
                val z = (observedDiff - Stats.mean(arr)) / sd
                p = (2.0 * NormalDistribution(0.0, 1.0).cumulativeProbability(-abs(z))).coerceIn(0.0, 1.0)
            }
        }
        return PairTest(CorrelationMethod.EVENT_WINDOW, d, observedDiff, p, obs1.size + obs0.size, (obs1.size + obs0.size).toDouble())
    }

    /** Effect size for lags -maxLag..maxLag (negative lag means B leads A). Null = not testable. */
    fun lagProfile(a: DailySeries, b: DailySeries, maxLag: Int = config.maxLag): List<Pair<Int, Double?>> =
        (-maxLag..maxLag).map { lag -> lag to testPair(a, b, lag)?.effect }

    private class Candidate(val a: DailySeries, val b: DailySeries, val lag: Int, val test: PairTest)

    /** Runs every test, applies Benjamini-Hochberg across all of them, and ranks survivors. */
    fun analyze(series: List<DailySeries>, now: Instant): List<CorrelationResult> {
        val prepared = series.map(::prepare)
        val candidates = ArrayList<Candidate>()

        for (a in prepared) for (b in prepared) {
            if (a.trackerId == b.trackerId) continue
            for (lag in 0..config.maxLag) {
                if (lag == 0 && a.key >= b.key) continue // lag 0 is symmetric: test each pair once
                val t = testPair(a, b, lag) ?: continue
                candidates += Candidate(a, b, lag, t)
            }
        }

        if (config.eventWindowDays > 0) {
            for (trigger in prepared) {
                if (trigger.kind != SeriesKind.BINARY) continue
                for (outcome in prepared) {
                    if (outcome.trackerId == trigger.trackerId) continue
                    val t = testEvent(trigger, outcome, config.eventWindowDays) ?: continue
                    candidates += Candidate(trigger, outcome, config.eventWindowDays, t)
                }
            }
        }

        if (candidates.isEmpty()) return emptyList()
        val q = Stats.benjaminiHochberg(DoubleArray(candidates.size) { candidates[it].test.p })

        return candidates.indices
            .filter { q[it] < config.qThreshold }
            .map { i ->
                val c = candidates[i]
                CorrelationResult(
                    aKey = c.a.key,
                    bKey = c.b.key,
                    aLabel = c.a.label,
                    bLabel = c.b.label,
                    lag = c.lag,
                    method = c.test.method,
                    effect = c.test.effect,
                    secondaryEffect = c.test.secondary,
                    pValue = c.test.p,
                    qValue = q[i],
                    n = c.test.n,
                    nEff = c.test.nEff,
                    computedAt = now,
                )
            }
            .sortedByDescending { it.score }
    }

    private fun hasBothGroups(x: DoubleArray): Boolean {
        val ones = x.count { it >= 0.5 }
        return ones >= 3 && x.size - ones >= 3
    }
}
