package com.corelarry.feature.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.corelarry.data.EntryLogger
import com.corelarry.data.repo.EntryRepository
import com.corelarry.data.repo.TrackerRepository
import com.corelarry.model.Entry
import com.corelarry.model.Tracker
import com.corelarry.model.TrackerSource
import com.corelarry.model.TrackerType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RecentItem(val entry: Entry, val trackerName: String, val unit: String?)

data class LogUiState(
    /** Manually-logged trackers (Health Connect trackers are filled automatically). */
    val trackers: List<Tracker> = emptyList(),
    val openIntervalTrackerIds: Set<Long> = emptySet(),
    val recent: List<RecentItem> = emptyList(),
)

@HiltViewModel
class LogViewModel @Inject constructor(
    private val trackerRepo: TrackerRepository,
    private val entryRepo: EntryRepository,
    private val logger: EntryLogger,
) : ViewModel() {

    val state: StateFlow<LogUiState> = combine(trackerRepo.observeAll(), entryRepo.observeRecent(100)) { trackers, recent ->
        val manual = trackers.filter { it.source == TrackerSource.MANUAL }
        val byId = trackers.associateBy { it.id }
        val intervalIds = manual.filter { it.type == TrackerType.DURATION || it.type == TrackerType.STATE }.map { it.id }.toSet()
        LogUiState(
            trackers = manual,
            openIntervalTrackerIds = recent.filter { it.end == null && it.trackerId in intervalIds }.map { it.trackerId }.toSet(),
            recent = recent.take(30).mapNotNull { e -> byId[e.trackerId]?.let { RecentItem(e, it.name, it.unit) } },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LogUiState())

    fun quickLog(tracker: Tracker) = viewModelScope.launch { logger.quickLog(tracker) }

    fun logValue(tracker: Tracker, value: Double) = viewModelScope.launch { logger.logValue(tracker, value) }

    fun logCategory(tracker: Tracker, category: String) = viewModelScope.launch { logger.logCategory(tracker, category) }

    fun deleteEntry(id: Long) = viewModelScope.launch { entryRepo.delete(id) }
}
