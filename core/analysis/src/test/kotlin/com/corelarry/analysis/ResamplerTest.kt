package com.corelarry.analysis

import com.corelarry.model.Aggregation
import com.corelarry.model.Entry
import com.corelarry.model.Tracker
import com.corelarry.model.TrackerType
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toInstant
import org.junit.jupiter.api.Test

class ResamplerTest {
    private val tz = TimeZone.UTC

    private fun at(day: Int, hour: Int = 12): Instant =
        LocalDateTime(2025, 1, day, hour, 0).toInstant(tz)

    private fun epochDay(day: Int): Long = LocalDate(2025, 1, day).toEpochDays().toLong()

    @Test
    fun `count is zero on active days without entries and missing on inactive days`() {
        val coffee = Tracker(id = 1, name = "Coffee", type = TrackerType.COUNT)
        val mood = Tracker(id = 2, name = "Mood", type = TrackerType.RATING)
        val entries = listOf(
            Entry(trackerId = 1, start = at(1)), Entry(trackerId = 1, start = at(1, 15)),
            Entry(trackerId = 2, start = at(2), value = 7.0),
        )
        val series = Resampler.resampleAll(listOf(coffee, mood), entries, tz)
        val c = series.first { it.trackerId == 1L }
        c.values[epochDay(1)] shouldBe 2.0
        c.values[epochDay(2)] shouldBe 0.0
        c.values[epochDay(3)] shouldBe null
        val m = series.first { it.trackerId == 2L }
        m.values[epochDay(1)] shouldBe null // missing, not zero
        m.values[epochDay(2)] shouldBe 7.0
    }

    @Test
    fun `numeric aggregation follows the tracker setting`() {
        val entries = listOf(
            Entry(trackerId = 1, start = at(1, 8), value = 2.0),
            Entry(trackerId = 1, start = at(1, 18), value = 6.0),
        )
        fun valueFor(a: Aggregation): Double {
            val t = Tracker(id = 1, name = "W", type = TrackerType.NUMBER, aggregation = a)
            return Resampler.resampleAll(listOf(t), entries, tz).single().values.getValue(epochDay(1))
        }
        valueFor(Aggregation.MEAN) shouldBe (4.0 plusOrMinus 1e-9)
        valueFor(Aggregation.SUM) shouldBe (8.0 plusOrMinus 1e-9)
        valueFor(Aggregation.LAST) shouldBe (6.0 plusOrMinus 1e-9)
        valueFor(Aggregation.MAX) shouldBe (6.0 plusOrMinus 1e-9)
    }

    @Test
    fun `a sleep interval is split across midnight`() {
        val sleep = Tracker(id = 1, name = "Sleep", type = TrackerType.DURATION)
        val entry = Entry(trackerId = 1, start = at(1, 22), end = at(2, 6))
        val s = Resampler.resampleAll(listOf(sleep), listOf(entry), tz).single()
        s.values.getValue(epochDay(1)) shouldBe (2.0 plusOrMinus 1e-9)
        s.values.getValue(epochDay(2)) shouldBe (6.0 plusOrMinus 1e-9)
    }

    @Test
    fun `category produces one binary series per category`() {
        val weather = Tracker(id = 1, name = "Weather", type = TrackerType.CATEGORY, categories = listOf("Rain", "Sun"))
        val entries = listOf(
            Entry(trackerId = 1, start = at(1), category = "Rain"),
            Entry(trackerId = 1, start = at(2), category = "Sun"),
        )
        val series = Resampler.resampleAll(listOf(weather), entries, tz)
        series.map { it.key }.toSet() shouldBe setOf("1:Rain", "1:Sun")
        series.first { it.key == "1:Rain" }.values.getValue(epochDay(1)) shouldBe 1.0
        series.first { it.key == "1:Rain" }.values.getValue(epochDay(2)) shouldBe 0.0
    }
}
