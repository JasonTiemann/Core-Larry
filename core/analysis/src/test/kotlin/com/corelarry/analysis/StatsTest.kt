package com.corelarry.analysis

import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.random.Random

class StatsTest {

    @Test
    fun `pearson of a perfect line is 1`() {
        val x = doubleArrayOf(1.0, 2.0, 3.0, 4.0, 5.0)
        val y = doubleArrayOf(2.0, 4.0, 6.0, 8.0, 10.0)
        Stats.pearson(x, y) shouldBe (1.0 plusOrMinus 1e-9)
    }

    @Test
    fun `spearman is robust to a monotonic non-linear relation`() {
        val x = DoubleArray(20) { it.toDouble() }
        val y = DoubleArray(20) { Math.exp(it.toDouble()) }
        Stats.spearman(x, y) shouldBe (1.0 plusOrMinus 1e-9)
        Stats.pearson(x, y) shouldBeLessThan 0.99
    }

    @Test
    fun `constant series yields NaN rather than a fake correlation`() {
        Stats.pearson(doubleArrayOf(1.0, 1.0, 1.0), doubleArrayOf(1.0, 2.0, 3.0)).isNaN() shouldBe true
    }

    @Test
    fun `cohens d for clearly separated groups is large`() {
        val binary = doubleArrayOf(1.0, 1.0, 1.0, 0.0, 0.0, 0.0)
        val numeric = doubleArrayOf(10.0, 11.0, 12.0, 1.0, 2.0, 3.0)
        Stats.cohensD(binary, numeric) shouldBeGreaterThan 5.0
        Stats.meanDifference(binary, numeric) shouldBe (9.0 plusOrMinus 1e-9)
    }

    @Test
    fun `effective n shrinks with positive autocorrelation and never exceeds n`() {
        Stats.effectiveN(100, 0.0, 0.0) shouldBe (100.0 plusOrMinus 1e-9)
        Stats.effectiveN(100, 0.8, 0.8) shouldBeLessThan 100.0
        Stats.effectiveN(100, 0.8, 0.8) shouldBe (100.0 * (1 - 0.64) / (1 + 0.64) plusOrMinus 1e-9)
        Stats.effectiveN(100, -0.9, 0.9) shouldBe (100.0 plusOrMinus 1e-9)
    }

    @Test
    fun `p value shrinks as correlation grows and larger n_eff is more significant`() {
        Stats.pValueForR(0.6, 50.0) shouldBeLessThan Stats.pValueForR(0.3, 50.0)
        Stats.pValueForR(0.3, 200.0) shouldBeLessThan Stats.pValueForR(0.3, 20.0)
        Stats.pValueForR(0.0, 50.0) shouldBe (1.0 plusOrMinus 1e-9)
    }

    @Test
    fun `benjamini hochberg matches a hand computed example`() {
        // p sorted: 0.01, 0.02, 0.03, 0.5 with m = 4 -> raw 0.04, 0.04, 0.04, 0.5
        val q = Stats.benjaminiHochberg(doubleArrayOf(0.03, 0.01, 0.5, 0.02))
        q[0] shouldBe (0.04 plusOrMinus 1e-9)
        q[1] shouldBe (0.04 plusOrMinus 1e-9)
        q[2] shouldBe (0.5 plusOrMinus 1e-9)
        q[3] shouldBe (0.04 plusOrMinus 1e-9)
    }

    @Test
    fun `cramers v is 1 for a perfectly associated table and 0 for independence`() {
        Stats.cramersV(arrayOf(doubleArrayOf(10.0, 0.0), doubleArrayOf(0.0, 10.0))) shouldBe (1.0 plusOrMinus 1e-9)
        Stats.cramersV(arrayOf(doubleArrayOf(5.0, 5.0), doubleArrayOf(5.0, 5.0))) shouldBe (0.0 plusOrMinus 1e-9)
    }

    @Test
    fun `permutation test rejects a strong relation and keeps an unrelated one non-significant`() {
        val rng = Random(1)
        val x = DoubleArray(60) { rng.nextDouble() }
        val strong = DoubleArray(60) { x[it] * 2 + rng.nextDouble() * 0.05 }
        val noise = DoubleArray(60) { rng.nextDouble() }
        val pStrong = Stats.circularShiftPermutationP(x, strong, Stats::pearson, 300, Random(2))
        val pNoise = Stats.circularShiftPermutationP(x, noise, Stats::pearson, 300, Random(3))
        pStrong shouldBeLessThan 0.05
        pNoise shouldBeGreaterThan 0.05
    }
}
