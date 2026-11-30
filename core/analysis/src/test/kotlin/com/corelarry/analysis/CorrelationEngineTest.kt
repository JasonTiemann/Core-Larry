package com.corelarry.analysis

import com.corelarry.model.CorrelationMethod
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.datetime.Instant
import org.junit.jupiter.api.Test
import kotlin.random.Random

class CorrelationEngineTest {

    private val now = Instant.fromEpochSeconds(0)
    private val days = 120

    private fun numeric(id: Long, name: String, f: (Int) -> Double) =
        DailySeries(id.toString(), id, name, SeriesKind.NUMERIC, (0 until days).associate { it.toLong() to f(it) })

    private fun binary(id: Long, name: String, f: (Int) -> Boolean) =
        DailySeries(id.toString(), id, name, SeriesKind.BINARY, (0 until days).associate { it.toLong() to if (f(it)) 1.0 else 0.0 })

    @Test
    fun `finds a same-day relation between two numeric series`() {
        val rng = Random(10)
        val a = DoubleArray(days) { rng.nextDouble() * 10 }
        val sa = numeric(1, "A") { a[it] }
        val sb = numeric(2, "B") { a[it] * 2 + rng.nextDouble() }
        val results = CorrelationEngine().analyze(listOf(sa, sb), now)
        results.shouldNotBeEmpty()
        val top = results.first()
        top.lag shouldBe 0
        top.method shouldBe CorrelationMethod.SPEARMAN
        (top.effect > 0.9) shouldBe true
    }

    @Test
    fun `detects the lag at which one series drives another`() {
        val rng = Random(11)
        val a = DoubleArray(days) { rng.nextDouble() * 10 }
        val sa = numeric(1, "A") { a[it] }
        val sb = numeric(2, "B") { if (it >= 2) a[it - 2] * 3 + rng.nextDouble() else rng.nextDouble() }
        val results = CorrelationEngine().analyze(listOf(sa, sb), now)
        val best = results.first()
        best.aKey shouldBe "1"
        best.bKey shouldBe "2"
        best.lag shouldBe 2
    }

    @Test
    fun `independent noise yields no surfaced results`() {
        val rng = Random(12)
        val series = (1L..6L).map { id -> numeric(id, "N$id") { rng.nextDouble() } }
        CorrelationEngine().analyze(series, now).shouldBeEmpty()
    }

    @Test
    fun `two series that merely share a trend are not related after detrending`() {
        val rng = Random(13)
        val a = numeric(1, "A") { it + rng.nextDouble() * 5 }
        val b = numeric(2, "B") { it * 2 + rng.nextDouble() * 5 }
        CorrelationEngine(AnalysisConfig(detrend = true)).analyze(listOf(a, b), now).shouldBeEmpty()
    }

    @Test
    fun `binary against numeric uses point biserial`() {
        val rng = Random(14)
        val flag = BooleanArray(days) { rng.nextBoolean() }
        val x = binary(1, "Coffee") { flag[it] }
        val y = numeric(2, "Sleep") { if (flag[it]) 5.0 + rng.nextDouble() else 8.0 + rng.nextDouble() }
        val r = CorrelationEngine().analyze(listOf(x, y), now).first { it.lag == 0 }
        r.method shouldBe CorrelationMethod.POINT_BISERIAL
        (r.effect < -0.9) shouldBe true
        (r.secondaryEffect!! < -3.0) shouldBe true
    }

    @Test
    fun `binary against binary uses phi`() {
        val rng = Random(15)
        val flag = BooleanArray(days) { rng.nextBoolean() }
        val x = binary(1, "Alcohol") { flag[it] }
        val y = binary(2, "Headache") { if (rng.nextDouble() < 0.1) !flag[it] else flag[it] }
        val r = CorrelationEngine().analyze(listOf(x, y), now).first { it.lag == 0 }
        r.method shouldBe CorrelationMethod.PHI
        (r.effect > 0.6) shouldBe true
    }

    @Test
    fun `pairs below the minimum overlap are not tested`() {
        val rng = Random(16)
        val short = DailySeries("1", 1, "A", SeriesKind.NUMERIC, (0 until 8).associate { it.toLong() to rng.nextDouble() })
        val other = DailySeries("2", 2, "B", SeriesKind.NUMERIC, (0 until 8).associate { it.toLong() to rng.nextDouble() })
        CorrelationEngine().testPair(short, other, 0) shouldBe null
    }

    @Test
    fun `event window test finds an outcome that dips after a trigger`() {
        val rng = Random(17)
        val trigger = BooleanArray(days) { it % 9 == 0 }
        val dayAfter = BooleanArray(days) { i -> (1..3).any { w -> i - w >= 0 && trigger[i - w] } }
        val outcome = numeric(2, "Mood") { if (dayAfter[it]) 3.0 + rng.nextDouble() else 7.0 + rng.nextDouble() }
        val t = binary(1, "Alcohol") { trigger[it] }
        val res = CorrelationEngine().testEvent(t, outcome, 3)!!
        res.method shouldBe CorrelationMethod.EVENT_WINDOW
        (res.effect < -2.0) shouldBe true
        (res.p < 0.01) shouldBe true
    }
}
