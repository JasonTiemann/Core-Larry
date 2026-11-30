package com.corelarry.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.corelarry.model.Aggregation
import com.corelarry.model.CorrelationMethod
import com.corelarry.model.CorrelationResult
import com.corelarry.model.Entry
import com.corelarry.model.Tracker
import com.corelarry.model.TrackerSource
import com.corelarry.model.TrackerType
import kotlinx.datetime.Instant
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

@Entity(tableName = "trackers")
data class TrackerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val unit: String?,
    val aggregation: String,
    val source: String,
    val hcRecordType: String?,
    val categoriesJson: String,
)

@Entity(
    tableName = "entries",
    foreignKeys = [
        ForeignKey(
            entity = TrackerEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackerId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("trackerId"),
        Index("start"),
        Index(value = ["trackerId", "externalId"], unique = true),
    ],
)
data class EntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackerId: Long,
    val start: Long,
    @ColumnInfo(name = "end") val end: Long?,
    val value: Double?,
    val category: String?,
    val note: String?,
    val externalId: String?,
)

@Entity(tableName = "correlation_results")
data class CorrelationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val aKey: String,
    val bKey: String,
    val aLabel: String,
    val bLabel: String,
    val lag: Int,
    val method: String,
    val effect: Double,
    val secondaryEffect: Double?,
    val pValue: Double,
    val qValue: Double,
    val n: Int,
    val nEff: Double,
    val computedAt: Long,
    val score: Double,
)

private val json = Json
private val stringList = ListSerializer(String.serializer())

fun Tracker.toEntity() = TrackerEntity(
    id = id, name = name, type = type.name, unit = unit, aggregation = aggregation.name,
    source = source.name, hcRecordType = hcRecordType,
    categoriesJson = json.encodeToString(stringList, categories),
)

fun TrackerEntity.toModel() = Tracker(
    id = id, name = name, type = TrackerType.valueOf(type), unit = unit,
    aggregation = Aggregation.valueOf(aggregation), source = TrackerSource.valueOf(source),
    hcRecordType = hcRecordType, categories = json.decodeFromString(stringList, categoriesJson),
)

fun Entry.toEntity() = EntryEntity(
    id = id, trackerId = trackerId, start = start.toEpochMilliseconds(), end = end?.toEpochMilliseconds(),
    value = value, category = category, note = note, externalId = externalId,
)

fun EntryEntity.toModel() = Entry(
    id = id, trackerId = trackerId, start = Instant.fromEpochMilliseconds(start),
    end = end?.let { Instant.fromEpochMilliseconds(it) },
    value = value, category = category, note = note, externalId = externalId,
)

fun CorrelationResult.toEntity() = CorrelationEntity(
    id = 0, aKey = aKey, bKey = bKey, aLabel = aLabel, bLabel = bLabel, lag = lag, method = method.name,
    effect = effect, secondaryEffect = secondaryEffect, pValue = pValue, qValue = qValue, n = n, nEff = nEff,
    computedAt = computedAt.toEpochMilliseconds(), score = score,
)

fun CorrelationEntity.toModel() = CorrelationResult(
    id = id, aKey = aKey, bKey = bKey, aLabel = aLabel, bLabel = bLabel, lag = lag,
    method = CorrelationMethod.valueOf(method), effect = effect, secondaryEffect = secondaryEffect,
    pValue = pValue, qValue = qValue, n = n, nEff = nEff, computedAt = Instant.fromEpochMilliseconds(computedAt),
)
