package com.corelarry.feature.trackers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.corelarry.model.Aggregation
import com.corelarry.model.Tracker
import com.corelarry.model.TrackerSource
import com.corelarry.model.TrackerType

@Composable
fun TrackersScreen(viewModel: TrackersViewModel = hiltViewModel()) {
    val trackers by viewModel.trackers.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Tracker?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Tracker?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(contentPadding = PaddingValues(bottom = 88.dp)) {
            item {
                Text(
                    "Trackers",
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
            if (trackers.isEmpty()) {
                item { Text("Nothing is being tracked yet. Tap + to add anything you want to measure.", Modifier.padding(16.dp)) }
            }
            items(trackers, key = { it.id }) { t ->
                ListItem(
                    modifier = Modifier.clickable { editing = t },
                    headlineContent = { Text(t.name) },
                    supportingContent = {
                        Text(
                            buildString {
                                append(t.type.name.lowercase().replaceFirstChar { it.uppercase() })
                                t.unit?.let { append(" - $it") }
                                if (t.source == TrackerSource.HEALTH_CONNECT) append(" - Health Connect")
                            },
                        )
                    },
                    trailingContent = {
                        IconButton(onClick = { deleting = t }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete ${t.name}")
                        }
                    },
                )
            }
        }
        FloatingActionButton(
            onClick = { creating = true },
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        ) { Icon(Icons.Default.Add, contentDescription = "Add tracker") }
    }

    if (creating || editing != null) {
        TrackerDialog(
            initial = editing,
            onDismiss = { creating = false; editing = null },
            onSave = { viewModel.save(it); creating = false; editing = null },
        )
    }
    deleting?.let { t ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${t.name}?") },
            text = { Text("All of its entries will be deleted too. This cannot be undone.") },
            confirmButton = { TextButton(onClick = { viewModel.delete(t); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

private val TYPE_HELP = mapOf(
    TrackerType.NUMBER to "A number, like weight or mg of caffeine",
    TrackerType.COUNT to "Occurrences, like headaches or coffees",
    TrackerType.BOOLEAN to "Did it happen today? yes / no",
    TrackerType.RATING to "A rating, like mood from 1 to 10",
    TrackerType.CATEGORY to "One of a set of choices, like weather",
    TrackerType.DURATION to "Has a start and end, like a workout",
    TrackerType.STATE to "On / off over time, like being sick",
)

@Composable
private fun TrackerDialog(initial: Tracker?, onDismiss: () -> Unit, onSave: (Tracker) -> Unit) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var type by remember { mutableStateOf(initial?.type ?: TrackerType.COUNT) }
    var unit by remember { mutableStateOf(initial?.unit.orEmpty()) }
    var aggregation by remember { mutableStateOf(initial?.aggregation ?: Aggregation.MEAN) }
    var categories by remember { mutableStateOf(initial?.categories?.joinToString(", ").orEmpty()) }

    val parsedCategories = categories.split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val valid = name.isNotBlank() && (type != TrackerType.CATEGORY || parsedCategories.size >= 2)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New tracker" else "Edit tracker") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TrackerType.entries.forEach { t ->
                        FilterChip(
                            selected = type == t,
                            enabled = initial == null, // changing the type would invalidate existing entries
                            onClick = { type = t },
                            label = { Text(t.name.lowercase().replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }
                Text(TYPE_HELP.getValue(type), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(unit, { unit = it }, label = { Text("Unit (optional)") }, singleLine = true)
                if (type == TrackerType.NUMBER || type == TrackerType.RATING) {
                    Text("Several entries in one day are combined by:", style = MaterialTheme.typography.bodySmall)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Aggregation.entries.forEach { a ->
                            FilterChip(selected = aggregation == a, onClick = { aggregation = a }, label = { Text(a.name.lowercase()) })
                        }
                    }
                }
                if (type == TrackerType.CATEGORY) {
                    OutlinedTextField(
                        categories, { categories = it },
                        label = { Text("Categories, comma separated (at least 2)") },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onSave(
                        (initial ?: Tracker(name = "", type = type)).copy(
                            name = name.trim(),
                            type = type,
                            unit = unit.trim().ifEmpty { null },
                            aggregation = aggregation,
                            categories = if (type == TrackerType.CATEGORY) parsedCategories else emptyList(),
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
