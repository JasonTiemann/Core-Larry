package com.corelarry.data

import com.corelarry.data.repo.EntryRepository
import com.corelarry.model.Entry
import com.corelarry.model.Tracker
import com.corelarry.model.TrackerType
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import javax.inject.Inject
import javax.inject.Singleton

/** One-tap logging shared by the quick-log screen and the home-screen widget. */
@Singleton
class EntryLogger @Inject constructor(private val entries: EntryRepository) {

    /**
     * BOOLEAN / COUNT: add an entry now. DURATION / STATE: start an interval, or end the open one.
     * NUMBER / RATING / CATEGORY need input, so use [logValue] / [logCategory] for those.
     * Returns true if something was written.
     */
    suspend fun quickLog(tracker: Tracker, now: Instant = Clock.System.now()): Boolean = when (tracker.type) {
        TrackerType.BOOLEAN, TrackerType.COUNT -> {
            entries.add(Entry(trackerId = tracker.id, start = now, value = 1.0)); true
        }
        TrackerType.DURATION, TrackerType.STATE -> { toggleInterval(tracker, now); true }
        else -> false
    }

    suspend fun toggleInterval(tracker: Tracker, now: Instant = Clock.System.now()) {
        val open = entries.getOpenInterval(tracker.id)
        if (open != null) entries.update(open.copy(end = now))
        else entries.add(Entry(trackerId = tracker.id, start = now))
    }

    suspend fun logValue(tracker: Tracker, value: Double, note: String? = null, now: Instant = Clock.System.now()) {
        entries.add(Entry(trackerId = tracker.id, start = now, value = value, note = note?.takeIf { it.isNotBlank() }))
    }

    suspend fun logCategory(tracker: Tracker, category: String, note: String? = null, now: Instant = Clock.System.now()) {
        entries.add(Entry(trackerId = tracker.id, start = now, category = category, note = note?.takeIf { it.isNotBlank() }))
    }
}
