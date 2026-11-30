package com.corelarry.feature.log

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.corelarry.model.Tracker
import com.corelarry.model.TrackerType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun LogScreen(viewModel: LogViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("Log", style = MaterialTheme.typography.headlineMedium) }

        if (state.trackers.isEmpty()) {
            item { Text("No trackers yet. Create one on the Trackers tab.") }
        }
        items(state.trackers, key = { "t${it.id}" }) { tracker ->
            TrackerLogCard(
                tracker = tracker,
                intervalOpen = tracker.id in state.openIntervalTrackerIds,
                onQuick = { viewModel.quickLog(tracker) },
                onValue = { viewModel.logValue(tracker, it) },
                onCategory = { viewModel.logCategory(tracker, it) },
            )
        }

        if (state.recent.isNotEmpty()) {
            item { Text("Recent", style = MaterialTheme.typography.titleMedium) }
            items(state.recent, key = { "e${it.entry.id}" }) { item ->
                ListItem(
                    headlineContent = { Text(describe(item)) },
                    supportingContent = { Text(formatTime(item.entry.start)) },
                    trailingContent = {
                        IconButton(onClick = { viewModel.deleteEntry(item.entry.id) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete entry")
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun TrackerLogCard(
    tracker: Tracker,
    intervalOpen: Boolean,
    onQuick: () -> Unit,
    onValue: (Double) -> Unit,
    onCategory: (String) -> Unit,
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tracker.name, style = MaterialTheme.typography.titleMedium)
            when (tracker.type) {
                TrackerType.BOOLEAN -> Button(onClick = onQuick) { Text("Yes, it happened") }
                TrackerType.COUNT -> FilledTonalButton(onClick = onQuick) { Text("+1") }
                TrackerType.DURATION, TrackerType.STATE ->
                    Button(onClick = onQuick) { Text(if (intervalOpen) "End" else "Start") }
                TrackerType.NUMBER, TrackerType.RATING -> ValueEntry(tracker, onValue)
                TrackerType.CATEGORY -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    tracker.categories.forEach { c -> AssistChip(onClick = { onCategory(c) }, label = { Text(c) }) }
                }
            }
        }
    }
}

@Composable
private fun ValueEntry(tracker: Tracker, onValue: (Double) -> Unit) {
    var text by rememberSaveable(tracker.id) { mutableStateOf("") }
    val parsed = text.replace(',', '.').toDoubleOrNull()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(tracker.unit ?: if (tracker.type == TrackerType.RATING) "Rating" else "Value") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.weight(1f),
        )
        Button(enabled = parsed != null, onClick = { parsed?.let { onValue(it); text = "" } }) { Text("Add") }
    }
}

private val timeFormat: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withZone(ZoneId.systemDefault())

private fun formatTime(i: kotlinx.datetime.Instant): String =
    timeFormat.format(Instant.ofEpochMilli(i.toEpochMilliseconds()))

private fun describe(item: RecentItem): String {
    val e = item.entry
    val detail = when {
        e.category != null -> e.category
        e.value != null && e.value != 1.0 -> "${e.value}${item.unit?.let { " $it" } ?: ""}"
        e.end == null && e.value == null -> "started"
        else -> null
    }
    return if (detail != null) "${item.trackerName}: $detail" else item.trackerName
}
