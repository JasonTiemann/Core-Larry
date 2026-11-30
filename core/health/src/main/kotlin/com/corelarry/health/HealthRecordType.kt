package com.corelarry.health

import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import com.corelarry.model.Aggregation
import com.corelarry.model.Tracker
import com.corelarry.model.TrackerSource
import com.corelarry.model.TrackerType
import kotlin.reflect.KClass

/** The Health Connect record types Core Larry can import, and the tracker each one becomes. */
enum class HealthRecordType(
    val label: String,
    val recordClass: KClass<out Record>,
    val trackerType: TrackerType,
    val unit: String?,
    val aggregation: Aggregation,
) {
    STEPS("Steps", StepsRecord::class, TrackerType.COUNT, "steps", Aggregation.SUM),
    SLEEP("Sleep", SleepSessionRecord::class, TrackerType.DURATION, "h", Aggregation.SUM),
    HEART_RATE("Heart rate", HeartRateRecord::class, TrackerType.NUMBER, "bpm", Aggregation.MEAN),
    RESTING_HEART_RATE("Resting heart rate", RestingHeartRateRecord::class, TrackerType.NUMBER, "bpm", Aggregation.MEAN),
    WEIGHT("Weight", WeightRecord::class, TrackerType.NUMBER, "kg", Aggregation.LAST),
    EXERCISE("Exercise", ExerciseSessionRecord::class, TrackerType.DURATION, "h", Aggregation.SUM),
    HYDRATION("Hydration", HydrationRecord::class, TrackerType.NUMBER, "L", Aggregation.SUM);

    val readPermission: String get() = HealthPermission.getReadPermission(recordClass)

    fun newTracker(): Tracker = Tracker(
        name = label,
        type = trackerType,
        unit = unit,
        aggregation = aggregation,
        source = TrackerSource.HEALTH_CONNECT,
        hcRecordType = name,
    )

    companion object {
        fun fromName(name: String): HealthRecordType? = entries.firstOrNull { it.name == name }
    }
}
