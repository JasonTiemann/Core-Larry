package com.corelarry.data.backup

import androidx.room.withTransaction
import com.corelarry.data.db.CoreLarryDatabase
import com.corelarry.data.db.toEntity
import com.corelarry.data.db.toModel
import com.corelarry.model.Entry
import com.corelarry.model.Tracker
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupFile(
    val version: Int = CURRENT_VERSION,
    val trackers: List<Tracker>,
    val entries: List<Entry>,
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

/** JSON backup / restore and CSV export. Everything stays on the device until the user shares a file. */
@Singleton
class BackupManager @Inject constructor(private val db: CoreLarryDatabase) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportJson(): String {
        val trackers = db.trackerDao().getAll().map { it.toModel() }
        val entries = db.entryDao().getAll().map { it.toModel() }
        return json.encodeToString(BackupFile.serializer(), BackupFile(trackers = trackers, entries = entries))
    }

    /** Replaces ALL data with the backup. Throws if the file is invalid; nothing changes in that case. */
    suspend fun importJson(text: String): ImportSummary {
        val file = json.decodeFromString(BackupFile.serializer(), text)
        require(file.version <= BackupFile.CURRENT_VERSION) { "Backup was made by a newer app version" }
        val trackerIds = file.trackers.map { it.id }.toSet()
        require(file.entries.all { it.trackerId in trackerIds }) { "Backup has entries for unknown trackers" }
        db.withTransaction {
            db.correlationDao().deleteAll()
            db.entryDao().deleteAll()
            db.trackerDao().deleteAll()
            db.trackerDao().insertAll(file.trackers.map { it.toEntity() })
            db.entryDao().insertAll(file.entries.map { it.toEntity() })
        }
        return ImportSummary(file.trackers.size, file.entries.size)
    }

    suspend fun exportCsv(): String {
        val names = db.trackerDao().getAll().associate { it.id to it }
        val sb = StringBuilder("tracker,type,start,end,value,category,note\n")
        for (e in db.entryDao().getAll()) {
            val t = names[e.trackerId] ?: continue
            sb.append(
                listOf(
                    t.name, t.type,
                    kotlinx.datetime.Instant.fromEpochMilliseconds(e.start).toString(),
                    e.end?.let { kotlinx.datetime.Instant.fromEpochMilliseconds(it).toString() }.orEmpty(),
                    e.value?.toString().orEmpty(), e.category.orEmpty(), e.note.orEmpty(),
                ).joinToString(",") { csvEscape(it) },
            ).append('\n')
        }
        return sb.toString()
    }

    private fun csvEscape(s: String): String =
        if (s.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    data class ImportSummary(val trackers: Int, val entries: Int)
}
