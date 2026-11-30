package com.corelarry.health

import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.corelarry.data.repo.EntryRepository
import com.corelarry.data.repo.TrackerRepository
import com.corelarry.data.settings.SettingsRepository
import com.corelarry.model.Entry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.reflect.KClass

data class SyncResult(
    val imported: Int = 0,
    val deleted: Int = 0,
    val syncedTypes: Set<HealthRecordType> = emptySet(),
    val error: String? = null,
)

/**
 * Imports Health Connect data into Entries.
 * First run (or when the set of enabled types changes): read the last [INITIAL_DAYS] days.
 * Afterwards: use the changes token so only upserts and deletions since the last sync are processed.
 */
@Singleton
class HealthSyncRepository @Inject constructor(
    private val hc: HealthConnectManager,
    private val trackers: TrackerRepository,
    private val entries: EntryRepository,
    private val settings: SettingsRepository,
) {
    private val syncLock = Mutex()

    suspend fun sync(): SyncResult = syncLock.withLock {
        if (hc.availability() != HcAvailability.AVAILABLE) {
            return@withLock SyncResult(error = "Health Connect is not available on this device")
        }
        val enabled = settings.enabledHealthTypes.first().mapNotNull(HealthRecordType::fromName)
        if (enabled.isEmpty()) return@withLock SyncResult()

        try {
            val granted = hc.grantedPermissions()
            val active = enabled.filter { it.readPermission in granted }
            if (active.isEmpty()) return@withLock SyncResult(error = "Permission not granted")

            val trackerIds = active.associateWith { ensureTracker(it) }
            val typesKey = active.map { it.name }.sorted().joinToString(",")
            val stored = settings.healthToken()

            if (stored == null || stored.second != typesKey) {
                val n = fullResync(active, trackerIds, typesKey)
                return@withLock SyncResult(imported = n, syncedTypes = active.toSet())
            }

            var token = stored.first
            var imported = 0
            var deleted = 0
            do {
                val response = hc.client.getChanges(token)
                if (response.changesTokenExpired) {
                    val n = fullResync(active, trackerIds, typesKey)
                    return@withLock SyncResult(imported = n, syncedTypes = active.toSet())
                }
                for (change in response.changes) {
                    when (change) {
                        is UpsertionChange -> {
                            val (type, draft) = HealthRecordMapper.map(change.record) ?: continue
                            val trackerId = trackerIds[type] ?: continue
                            entries.add(draft.copy(trackerId = trackerId))
                            imported++
                        }
                        is DeletionChange -> {
                            entries.deleteByExternalId(change.recordId)
                            deleted++
                        }
                    }
                }
                token = response.nextChangesToken
            } while (response.hasMore)
            settings.saveHealthToken(token, typesKey)
            SyncResult(imported = imported, deleted = deleted, syncedTypes = active.toSet())
        } catch (e: SecurityException) {
            // E.g. background read permission missing while the app is not in the foreground.
            SyncResult(error = "Health Connect denied access: ${e.message}")
        }
    }

    private suspend fun ensureTracker(type: HealthRecordType): Long {
        val existing = trackers.findByHcType(type.name)
        return existing?.id ?: trackers.save(type.newTracker())
    }

    /** Take the token first so changes made during the import are not lost, then read history. */
    private suspend fun fullResync(
        active: List<HealthRecordType>,
        trackerIds: Map<HealthRecordType, Long>,
        typesKey: String,
    ): Int {
        val token = hc.client.getChangesToken(ChangesTokenRequest(active.map { it.recordClass }.toSet()))
        val to = Instant.now()
        val from = to.minus(Duration.ofDays(INITIAL_DAYS))
        var count = 0
        for (type in active) {
            val drafts = readAll(type.recordClass, from, to).mapNotNull { HealthRecordMapper.map(it) }
            val trackerId = trackerIds.getValue(type)
            entries.addAll(drafts.map { (_, e) -> e.copy(trackerId = trackerId) })
            count += drafts.size
        }
        settings.saveHealthToken(token, typesKey)
        return count
    }

    @Suppress("UNCHECKED_CAST")
    private suspend fun readAll(type: KClass<out Record>, from: Instant, to: Instant): List<Record> {
        val out = ArrayList<Record>()
        var page: String? = null
        do {
            val response = hc.client.readRecords(
                ReadRecordsRequest(
                    recordType = type as KClass<Record>,
                    timeRangeFilter = TimeRangeFilter.between(from, to),
                    pageSize = 1000,
                    pageToken = page,
                ),
            )
            out += response.records
            page = response.pageToken
        } while (!page.isNullOrEmpty())
        return out
    }

    private companion object {
        const val INITIAL_DAYS = 90L
    }
}