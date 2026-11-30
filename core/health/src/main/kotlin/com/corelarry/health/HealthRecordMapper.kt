package com.corelarry.health

import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import com.corelarry.model.Entry
import kotlinx.datetime.toKotlinInstant

/** Maps a Health Connect record to an [Entry] draft (trackerId is filled in by the caller). */
object HealthRecordMapper {

    fun map(record: Record): Pair<HealthRecordType, Entry>? = when (record) {
        is StepsRecord -> HealthRecordType.STEPS to Entry(
            trackerId = 0,
            start = record.startTime.toKotlinInstant(),
            value = record.count.toDouble(),
            externalId = record.metadata.id,
        )
        is SleepSessionRecord -> HealthRecordType.SLEEP to Entry(
            trackerId = 0,
            start = record.startTime.toKotlinInstant(),
            end = record.endTime.toKotlinInstant(),
            externalId = record.metadata.id,
        )
        is ExerciseSessionRecord -> HealthRecordType.EXERCISE to Entry(
            trackerId = 0,
            start = record.startTime.toKotlinInstant(),
            end = record.endTime.toKotlinInstant(),
            externalId = record.metadata.id,
        )
        is HeartRateRecord ->
            if (record.samples.isEmpty()) null
            else HealthRecordType.HEART_RATE to Entry(
                trackerId = 0,
                start = record.startTime.toKotlinInstant(),
                value = record.samples.map { it.beatsPerMinute.toDouble() }.average(),
                externalId = record.metadata.id,
            )
        is RestingHeartRateRecord -> HealthRecordType.RESTING_HEART_RATE to Entry(
            trackerId = 0,
            start = record.time.toKotlinInstant(),
            value = record.beatsPerMinute.toDouble(),
            externalId = record.metadata.id,
        )
        is WeightRecord -> HealthRecordType.WEIGHT to Entry(
            trackerId = 0,
            start = record.time.toKotlinInstant(),
            value = record.weight.inKilograms,
            externalId = record.metadata.id,
        )
        is HydrationRecord -> HealthRecordType.HYDRATION to Entry(
            trackerId = 0,
            start = record.startTime.toKotlinInstant(),
            value = record.volume.inLiters,
            externalId = record.metadata.id,
        )
        else -> null
    }
}
