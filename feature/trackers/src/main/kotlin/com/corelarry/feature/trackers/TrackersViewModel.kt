package com.corelarry.feature.trackers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.corelarry.data.repo.TrackerRepository
import com.corelarry.model.Tracker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TrackersViewModel @Inject constructor(private val repo: TrackerRepository) : ViewModel() {

    val trackers: StateFlow<List<Tracker>> =
        repo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun save(tracker: Tracker) = viewModelScope.launch { repo.save(tracker) }

    fun delete(tracker: Tracker) = viewModelScope.launch { repo.delete(tracker.id) }
}
