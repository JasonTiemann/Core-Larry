package com.corelarry.feature.trackers

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.corelarry.health.HcAvailability
import com.corelarry.health.HealthRecordType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DataScreen(viewModel: DataViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val enabled by viewModel.enabledTypes.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { viewModel.onPermissionsResult() }

    val exportJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val text = viewModel.exportJson()
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } }
            viewModel.showMessage("Backup saved")
        }
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) scope.launch {
            val text = viewModel.exportCsv()
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) } }
            viewModel.showMessage("CSV saved")
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val text = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            }
            if (text != null) viewModel.importJson(text) else viewModel.showMessage("Could not read file")
        }
    }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Data", style = MaterialTheme.typography.headlineMedium)

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Health Connect", style = MaterialTheme.typography.titleMedium)
                when (state.availability) {
                    HcAvailability.UNAVAILABLE -> Text("Health Connect is not available on this device.")
                    HcAvailability.UPDATE_REQUIRED -> Text("Install or update Health Connect from Google Play to import health data.")
                    HcAvailability.AVAILABLE -> {
                        Text("Choose which data to import. Each becomes a tracker that fills in automatically.", style = MaterialTheme.typography.bodySmall)
                        HealthRecordType.entries.forEach { type ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(type.label)
                                    if (type in enabled && type !in state.granted) {
                                        Text("Permission needed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Switch(checked = type in enabled, onCheckedChange = { viewModel.setEnabled(type, it) })
                            }
                        }
                        val missing = enabled.any { it !in state.granted }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (missing) {
                                Button(onClick = { permissionLauncher.launch(viewModel.permissionsToRequest()) }) { Text("Grant access") }
                            }
                            OutlinedButton(enabled = !state.syncing && enabled.isNotEmpty(), onClick = viewModel::syncNow) {
                                Text(if (state.syncing) "Syncing..." else "Sync now")
                            }
                        }
                    }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Backup", style = MaterialTheme.typography.titleMedium)
                Text("Your data lives only on this device. Export a backup to keep it safe or to move phones.", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { exportJsonLauncher.launch("core-larry-backup.json") }) { Text("Export backup") }
                    OutlinedButton(onClick = { exportCsvLauncher.launch("core-larry-entries.csv") }) { Text("Export CSV") }
                }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) }) {
                    Text("Restore from backup (replaces everything)")
                }
            }
        }

        state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }
}
