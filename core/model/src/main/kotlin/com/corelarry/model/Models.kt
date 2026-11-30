package com.corelarry.model

import kotlinx.datetime.Instant
import kotlinx.serialization.Serializable

@Serializable
enum class TrackerType {
    /** Free numeric value: weight, mg of caffeine. */
    NUMBER,

    /** Occurrences: a headache, a coffee. Each entry counts 1 unless a value is given. */
    COUNT,

    /** Did X happen today. */
    BOOLEAN,

    /** Subjective rating, e.g. mood 1..10. */
    RATING,

    /** One of a fixed set of categories, e.g. weather. */
    CATEGORY,

    /** Interval with start and end, e.g. sleep. */
    DURATION,

    /** Interval state, e.g. "sick". Same storage as DURATION. */
    STATE,
}

/** How multiple entries within one day collapse into one value (NUMBER / RATING). */
@Serializable
enum class Aggregation { SUM, MEAN, LAST, MAX }

@Serializable
enum class TrackerSource { MANUAL, HEALTH_CONNECT }

@Serializable
data class Tracker(
    val id: Long = 0,
    val name: String,
    val type: TrackerType,
    val unit: String? = null,
    val aggregation: Aggregation = Aggregation.MEAN,
    val source: TrackerSource = TrackerSource.MANUAL,
    val hcRecordType: String? = null,
    val categories: List<String> = emptyList(),
)

@Serializable
data class Entry(
    val id: Long = 0,
    val trackerId: Long,
    val start: Instant,
    val end: Instant? = null,
    val value: Double? = null,
    val category: String? = null,
    val note: String? = null,
    /** Id of the source record (Health Connect) used for de-duplication. */
    val externalId: String? = null,
)

enum class CorrelationMethod {
    SPEARMAN,
    POINT_BISERIAL,
    PHI,
    EVENT_WINDOW,
}

/**
 * Cached result of one tested pair. [aKey] / [bKey] identify daily series
 * (see [SeriesKey]). For lag > 0, A on day t is compared with B on day t + lag.
 * For EVENT_WINDOW, A is the trigger, B the outcome and [lag] is the window length in days.
 */
data class CorrelationResult(
    val id: Long = 0,
    val aKey: String,
    val bKey: String,
    val aLabel: String,
    val bLabel: String,
    val lag: Int,
    val method: CorrelationMethod,
    val effect: Double,
    val secondaryEffect: Double? = null,
    val pValue: Double,
    val qValue: Double,
    val n: Int,
    val nEff: Double,
    val computedAt: Instant,
) {
    /** Ranking score: effect size times confidence. */
    val score: Double get() = kotlin.math.abs(effect) * (1.0 - qValue)
}

object SeriesKey {
    fun of(trackerId: Long, category: String? = null): String =
        if (category == null) trackerId.toString() else "$trackerId:$category"

    fun trackerId(key: String): Long = key.substringBefore(':').toLong()
}
