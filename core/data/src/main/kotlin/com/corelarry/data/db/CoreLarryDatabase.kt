package com.corelarry.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [TrackerEntity::class, EntryEntity::class, CorrelationEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class CoreLarryDatabase : RoomDatabase() {
    abstract fun trackerDao(): TrackerDao
    abstract fun entryDao(): EntryDao
    abstract fun correlationDao(): CorrelationDao
}
