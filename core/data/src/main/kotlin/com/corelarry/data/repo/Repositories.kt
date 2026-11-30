package com.corelarry.data.repo

import androidx.room.withTransaction
import com.corelarry.data.db.CoreLarryDatabase
import com.corelarry.data.db.toEntity
import com.corelarry.data.db.toModel
import com.corelarry.model.CorrelationResult
import com.corelarry.model.Entry
import com.corelarry.model.Tracker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrackerRepository @Inject constructor(private val db: CoreLarryDatabase) {
    private val dao get() = db.trackerDao()

    fun observeAll(): Flow<List<Tracker>> = dao.observeAll().map { list -> list.map { it.toModel() } }
    suspend fun getAll(): List<Tracker> = dao.getAll().map { it.toModel() }
    suspend fun getById(id: Long): Tracker? = dao.getById(id)?.toModel()
    suspend fun findByHcType(type: String): Tracker? = dao.findByHcType(type)?.toModel()

    /** Inserts (id == 0) or updates. Returns the id. */
    suspend fun save(tracker: Tracker): Long =
        if (tracker.id == 0L) {
            dao.insert(tracker.toEntity())
        } else {
            dao.update(tracker.toEntity())
            tracker.id
        }

    suspend fun delete(id: Long) = dao.delete(id)
}

@Singleton
class EntryRepository @Inject constructor(private val db: CoreLarryDatabase) {
    private val dao get() = db.entryDao()

    fun observeRecent(limit: Int = 50): Flow<List<Entry>> =
        dao.observeRecent(limit).map { list -> list.map { it.toModel() } }

    fun observeForTracker(trackerId: Long, limit: Int = 200): Flow<List<Entry>> =
        dao.observeForTracker(trackerId, limit).map { list -> list.map { it.toModel() } }

    suspend fun getAll(): List<Entry> = dao.getAll().map { it.toModel() }
    suspend fun getForTracker(trackerId: Long): List<Entry> = dao.getForTracker(trackerId).map { it.toModel() }
    suspend fun getOpenInterval(trackerId: Long): Entry? = dao.getOpenInterval(trackerId)?.toModel()

    suspend fun add(entry: Entry): Long = dao.insert(entry.toEntity())
    suspend fun addAll(entries: List<Entry>) = dao.insertAll(entries.map { it.toEntity() })
    suspend fun update(entry: Entry) = dao.update(entry.toEntity())
    suspend fun delete(id: Long) = dao.deleteById(id)
    suspend fun deleteByExternalId(externalId: String) = dao.deleteByExternalId(externalId)
}

@Singleton
class CorrelationRepository @Inject constructor(private val db: CoreLarryDatabase) {
    private val dao get() = db.correlationDao()

    fun observeAll(): Flow<List<CorrelationResult>> = dao.observeAll().map { list -> list.map { it.toModel() } }
    suspend fun getById(id: Long): CorrelationResult? = dao.getById(id)?.toModel()

    suspend fun replaceAll(results: List<CorrelationResult>) {
        db.withTransaction {
            dao.deleteAll()
            dao.insertAll(results.map { it.toEntity() })
        }
    }
}
