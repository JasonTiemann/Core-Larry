package com.corelarry.analysis

import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

enum class SeriesKind { NUMERIC, BINARY }

/**
 * One value per calendar day. Days are keyed by epoch day.
 * A day that is absent from [values] is MISSING, which is different from a true 0.
 */
class DailySeries(
    val key: String,
    val trackerId: Long,
    val label: String,
    val kind: SeriesKind,
    val values: Map<Long, Double>,
) {
    /** First differences (v[t] - v[t-1]) for detrending. Binary series are returned unchanged. */
    fun differenced(): DailySeries {
        if (kind == SeriesKind.BINARY) return this
        val out = HashMap<Long, Double>()
        for ((day, v) in values) {
            val prev = values[day - 1] ?: continue
            out[day] = v - prev
        }
        return DailySeries(key, trackerId, label, kind, out)
    }
}

fun Instant.epochDay(tz: TimeZone): Long = toLocalDateTime(tz).date.toEpochDays().toLong()
