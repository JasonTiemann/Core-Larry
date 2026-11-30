package com.corelarry.analysis

import com.corelarry.model.Aggregation
import com.corelarry.model.Entry
import com.corelarry.model.SeriesKey
import com.corelarry.model.Tracker
import com.corelarry.model.TrackerType
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * Step A: turn raw entries into aligned daily series.
 *
 * "Active days" are days on which the user logged anything at all. Event-style trackers
 * (COUNT, BOOLEAN, CATEGORY, DURATION, STATE) are 0 on an active day with no entries,
 * and missing on days nothing was logged. NUMBER / RATING are missing on days without a value.
 */
object Resampler {

    fun activeDays(entries: Collection<Entry>, tz: TimeZone): Set<Long> {
        val days = HashSet<Long>()
        for (e in entries) {
            days += e.start.epochDay(tz)
            val end = e.end
            if (end != null) {
                val last = end.epochDay(tz)
                var d = e.start.epochDay(tz)
                while (d < last) { d++; days += d }
            }
        }
        return days
    }

    fun resample(
        tracker: Tracker,
        entries: List<Entry>,
        activeDays: Set<Long>,
        tz: TimeZone,
    ): List<DailySeries> {
        val mine = entries.filter { it.trackerId == tracker.id }
        return when (tracker.type) {
            TrackerType.NUMBER, TrackerType.RATING -> listOf(numeric(tracker, mine, tz))
            TrackerType.COUNT -> listOf(count(tracker, mine, activeDays, tz))
            TrackerType.BOOLEAN -> listOf(boolean(tracker, mine, activeDays, tz))
            TrackerType.CATEGORY -> categories(tracker, mine, activeDays, tz)
            TrackerType.DURATION, TrackerType.STATE -> listOf(duration(tracker, mine, activeDays, tz))
        }
    }

    fun resampleAll(
        trackers: List<Tracker>,
        entries: List<Entry>,
        tz: TimeZone,
    ): List<DailySeries> {
        val active = activeDays(entries, tz)
        val byTracker = entries.groupBy { it.trackerId }
        return trackers.flatMap { t -> resample(t, byTracker[t.id].orEmpty(), active, tz) }
    }

    private fun numeric(t: Tracker, entries: List<Entry>, tz: TimeZone): DailySeries {
        val byDay = entries.filter { it.value != null }.groupBy { it.start.epochDay(tz) }
        val values = byDay.mapValues { (_, list) ->
            val sorted = list.sortedBy { it.start }
            val vs = sorted.map { it.value!! }
            when (t.aggregation) {
                Aggregation.SUM -> vs.sum()
                Aggregation.MEAN -> vs.average()
                Aggregation.LAST -> vs.last()
                Aggregation.MAX -> vs.max()
            }
        }
        return DailySeries(SeriesKey.of(t.id), t.id, t.name, SeriesKind.NUMERIC, values)
    }

    private fun count(t: Tracker, entries: List<Entry>, active: Set<Long>, tz: TimeZone): DailySeries {
        val sums = HashMap<Long, Double>()
        for (e in entries) sums.merge(e.start.epochDay(tz), e.value ?: 1.0, Double::plus)
        val values = HashMap<Long, Double>()
        for (d in active) values[d] = sums[d] ?: 0.0
        return DailySeries(SeriesKey.of(t.id), t.id, t.name, SeriesKind.NUMERIC, values)
    }

    private fun boolean(t: Tracker, entries: List<Entry>, active: Set<Long>, tz: TimeZone): DailySeries {
        val yes = entries.filter { it.value == null || it.value != 0.0 }.map { it.start.epochDay(tz) }.toSet()
        val values = HashMap<Long, Double>()
        for (d in active) values[d] = if (d in yes) 1.0 else 0.0
        return DailySeries(SeriesKey.of(t.id), t.id, t.name, SeriesKind.BINARY, values)
    }

    private fun categories(t: Tracker, entries: List<Entry>, active: Set<Long>, tz: TimeZone): List<DailySeries> {
        val names = (t.categories + entries.mapNotNull { it.category }).distinct()
        return names.map { cat ->
            val days = entries.filter { it.category == cat }.map { it.start.epochDay(tz) }.toSet()
            val values = HashMap<Long, Double>()
            for (d in active) values[d] = if (d in days) 1.0 else 0.0
            DailySeries(SeriesKey.of(t.id, cat), t.id, "${t.name}: $cat", SeriesKind.BINARY, values)
        }
    }

    private fun duration(t: Tracker, entries: List<Entry>, active: Set<Long>, tz: TimeZone): DailySeries {
        val hours = HashMap<Long, Double>()
        for (e in entries) {
            val end = e.end ?: continue
            var cursor = e.start
            while (cursor < end) {
                val day: LocalDate = cursor.toLocalDateTime(tz).date
                val nextMidnight = day.plus(1, DateTimeUnit.DAY).atStartOfDayIn(tz)
                val segEnd = if (end < nextMidnight) end else nextMidnight
                val h = (segEnd - cursor).inWholeMilliseconds / 3_600_000.0
                hours.merge(day.toEpochDays().toLong(), h, Double::plus)
                cursor = segEnd
            }
        }
        val values = HashMap<Long, Double>()
        for (d in active) values[d] = hours[d] ?: 0.0
        for ((d, h) in hours) values[d] = h
        return DailySeries(SeriesKey.of(t.id), t.id, t.name, SeriesKind.NUMERIC, values)
    }
}
