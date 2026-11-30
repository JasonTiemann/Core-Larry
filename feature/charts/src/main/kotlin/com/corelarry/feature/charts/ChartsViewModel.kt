package com.corelarry.feature.charts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.corelarry.analysis.DailySeries
import com.corelarry.data.AnalysisService
import com.corelarry.data.repo.TrackerRepository
import com.corelarry.model.Tracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChartsUiState(
    val trackers: List<Tracker> = emptyList(),
    val selected: Tracker? = null,
    val series: List<DailySeries> = emptyList(),
    val loading: Boolean = true,
)

@HiltViewModel
class ChartsViewModel @Inject constructor(
    private val trackerRepo: TrackerRepository,
    private val analysis: AnalysisService,
) : ViewModel() {

    private val _state = MutableStateFlow(ChartsUiState())
    val state: StateFlow<ChartsUiState> = _state

    init { reload() }

    /** Reloads trackers; keeps the current selection if it still exists. */
    fun reload() {
        viewModelScope.launch {
            val trackers = trackerRepo.getAll()
            val selected = trackers.firstOrNull { it.id == _state.value.selected?.id } ?: trackers.firstOrNull()
            _state.update { it.copy(trackers = trackers, loading = false) }
            select(selected)
        }
    }

    fun select(tracker: Tracker?) {
        viewModelScope.launch {
            val series = tracker?.let { analysis.seriesForTracker(it.id) }.orEmpty()
            _state.update { it.copy(selected = tracker, series = series) }
        }
    }
}
