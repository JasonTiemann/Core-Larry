package com.corelarry.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackerDao {
    @Query("SELECT * FROM trackers ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<TrackerEntity>>

    @Query("SELECT * FROM trackers ORDER BY name COLLATE NOCASE")
    suspend fun getAll(): List<TrackerEntity>

    @Query("SELECT * FROM trackers WHERE id = :id")
    suspend fun getById(id: Long): TrackerEntity?

    @Query("SELECT * FROM trackers WHERE hcRecordType = :type LIMIT 1")
    suspend fun findByHcType(type: String): TrackerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tracker: TrackerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(trackers: List<TrackerEntity>)

    @Update
    suspend fun update(tracker: TrackerEntity)

    @Query("DELETE FROM trackers WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM trackers")
    suspend fun deleteAll()
}

@Dao
interface EntryDao {
    @Query("SELECT * FROM entries ORDER BY start DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE trackerId = :trackerId ORDER BY start DESC LIMIT :limit")
    fun observeForTracker(trackerId: Long, limit: Int): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries ORDER BY start")
    suspend fun getAll(): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE trackerId = :trackerId ORDER BY start")
    suspend fun getForTracker(trackerId: Long): List<EntryEntity>

    /** The most recent interval entry that has not been ended yet. */
    @Query("SELECT * FROM entries WHERE trackerId = :trackerId AND `end` IS NULL ORDER BY start DESC LIMIT 1")
    suspend fun getOpenInterval(trackerId: Long): EntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: EntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<EntryEntity>)

    @Update
    suspend fun update(entry: EntryEntity)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM entries WHERE externalId = :externalId")
    suspend fun deleteByExternalId(externalId: String)

    @Query("DELETE FROM entries")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM entries")
    suspend fun count(): Int
}

@Dao
interface CorrelationDao {
    @Query("SELECT * FROM correlation_results ORDER BY score DESC")
    fun observeAll(): Flow<List<CorrelationEntity>>

    @Query("SELECT * FROM correlation_results WHERE id = :id")
    suspend fun getById(id: Long): CorrelationEntity?

    @Insert
    suspend fun insertAll(results: List<CorrelationEntity>)

    @Query("DELETE FROM correlation_results")
    suspend fun deleteAll()
}
