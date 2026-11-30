package com.corelarry.feature.insights

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.corelarry.data.AnalysisService
import com.corelarry.data.PairDetail
import com.corelarry.data.repo.CorrelationRepository
import com.corelarry.model.CorrelationResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class InsightsUiState(
    val results: List<CorrelationResult>? = null, // null while loading
    val running: Boolean = false,
    val lastRunCount: Int? = null,
    val error: String? = null,
)

@HiltViewModel
class InsightsViewModel @Inject constructor(
    private val repo: CorrelationRepository,
    private val analysis: AnalysisService,
) : ViewModel() {

    private val running = MutableStateFlow(false)
    private val info = MutableStateFlow<Pair<Int?, String?>>(null to null)

    val state: StateFlow<InsightsUiState> =
        kotlinx.coroutines.flow.combine(repo.observeAll(), running, info) { results, isRunning, (count, error) ->
            InsightsUiState(results = results, running = isRunning, lastRunCount = count, error = error)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())

    fun runAnalysis() {
        if (running.value) return
        viewModelScope.launch {
            running.value = true
            info.value = runCatching { analysis.run() }.fold(
                onSuccess = { it to null },
                onFailure = { null to (it.message ?: "Analysis failed") },
            )
            running.value = false
        }
    }
}

data class DetailUiState(
    val result: CorrelationResult? = null,
    val detail: PairDetail? = null,
    val loading: Boolean = true,
)

@HiltViewModel
class InsightDetailViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val repo: CorrelationRepository,
    private val analysis: AnalysisService,
) : ViewModel() {

    private val _state = MutableStateFlow(DetailUiState())
    val state: StateFlow<DetailUiState> = _state

    init {
        val id: Long = savedState["id"] ?: -1L
        viewModelScope.launch {
            val result = repo.getById(id)
            val detail = result?.let { runCatching { analysis.pairDetail(it) }.getOrNull() }
            _state.update { DetailUiState(result, detail, loading = false) }
        }
    }
}
