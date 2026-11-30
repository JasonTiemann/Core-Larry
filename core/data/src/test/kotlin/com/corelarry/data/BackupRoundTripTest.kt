package com.corelarry.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.corelarry.data.backup.BackupManager
import com.corelarry.data.db.CoreLarryDatabase
import com.corelarry.data.repo.EntryRepository
import com.corelarry.data.repo.TrackerRepository
import com.corelarry.model.Entry
import com.corelarry.model.Tracker
import com.corelarry.model.TrackerType
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Instant
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupRoundTripTest {
    private lateinit var db: CoreLarryDatabase
    private lateinit var trackers: TrackerRepository
    private lateinit var entries: EntryRepository
    private lateinit var backup: BackupManager

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, CoreLarryDatabase::class.java).allowMainThreadQueries().build()
        trackers = TrackerRepository(db)
        entries = EntryRepository(db)
        backup = BackupManager(db)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun exportThenImportRestoresEverything() = runBlocking {
        val id = trackers.save(Tracker(name = "Coffee", type = TrackerType.COUNT, categories = listOf("a", "b")))
        entries.add(Entry(trackerId = id, start = Instant.fromEpochSeconds(1000), value = 2.0, note = "with, comma"))
        val json = backup.exportJson()

        trackers.delete(id) // cascades to entries
        entries.getAll().size shouldBe 0

        val summary = backup.importJson(json)
        summary.trackers shouldBe 1
        summary.entries shouldBe 1
        trackers.getAll().single().categories shouldBe listOf("a", "b")
        entries.getAll().single().note shouldBe "with, comma"
    }

    @Test
    fun healthConnectEntriesAreDeduplicatedByExternalId() = runBlocking {
        val id = trackers.save(Tracker(name = "Steps", type = TrackerType.COUNT))
        val e = Entry(trackerId = id, start = Instant.fromEpochSeconds(1), value = 10.0, externalId = "r1")
        entries.add(e)
        entries.add(e.copy(value = 20.0))
        entries.getAll().single().value shouldBe 20.0
        entries.deleteByExternalId("r1")
        entries.getAll().size shouldBe 0
    }
}
