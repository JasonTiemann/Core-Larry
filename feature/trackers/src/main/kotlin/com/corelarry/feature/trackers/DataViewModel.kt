package com.corelarry.feature.trackers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.corelarry.data.backup.BackupManager
import com.corelarry.data.settings.SettingsRepository
import com.corelarry.health.HcAvailability
import com.corelarry.health.HealthConnectManager
import com.corelarry.health.HealthRecordType
import com.corelarry.health.HealthSyncRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DataUiState(
    val availability: HcAvailability = HcAvailability.UNAVAILABLE,
    val granted: Set<HealthRecordType> = emptySet(),
    val syncing: Boolean = false,
    val message: String? = null,
)

@HiltViewModel
class DataViewModel @Inject constructor(
    private val hc: HealthConnectManager,
    private val settings: SettingsRepository,
    private val sync: HealthSyncRepository,
    private val backup: BackupManager,
) : ViewModel() {

    private val _state = MutableStateFlow(DataUiState())
    val state: StateFlow<DataUiState> = _state

    val enabledTypes: StateFlow<Set<HealthRecordType>> = kotlinx.coroutines.flow.flow {
        settings.enabledHealthTypes.collect { names -> emit(names.mapNotNull(HealthRecordType::fromName).toSet()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val availability = hc.availability()
            val granted = if (availability == HcAvailability.AVAILABLE) {
                runCatching { hc.grantedPermissions() }.getOrDefault(emptySet())
            } else emptySet()
            _state.update {
                it.copy(availability = availability, granted = HealthRecordType.entries.filter { t -> t.readPermission in granted }.toSet())
            }
        }
    }

    fun setEnabled(type: HealthRecordType, on: Boolean) {
        viewModelScope.launch {
            val current = enabledTypes.value.map { it.name }.toMutableSet()
            if (on) current += type.name else current -= type.name
            settings.setEnabledHealthTypes(current)
        }
    }

    fun permissionsToRequest(): Set<String> = hc.permissionsFor(enabledTypes.value)

    fun onPermissionsResult() {
        refresh()
        syncNow()
    }

    fun syncNow() {
        viewModelScope.launch {
            _state.update { it.copy(syncing = true, message = null) }
            val result = runCatching { sync.sync() }
            val msg = result.fold(
                onSuccess = { r -> r.error ?: "Synced: ${r.imported} imported, ${r.deleted} removed" },
                onFailure = { "Sync failed: ${it.message}" },
            )
            _state.update { it.copy(syncing = false, message = msg) }
        }
    }

    suspend fun exportJson(): String = backup.exportJson()
    suspend fun exportCsv(): String = backup.exportCsv()

    fun importJson(text: String) {
        viewModelScope.launch {
            val msg = runCatching { backup.importJson(text) }.fold(
                onSuccess = { "Imported ${it.trackers} trackers and ${it.entries} entries" },
                onFailure = { "Import failed: ${it.message}" },
            )
            _state.update { it.copy(message = msg) }
        }
    }

    fun showMessage(message: String) = _state.update { it.copy(message = message) }
}
