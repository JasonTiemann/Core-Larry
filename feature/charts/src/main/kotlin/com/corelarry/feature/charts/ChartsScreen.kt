package com.corelarry.feature.charts

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.corelarry.analysis.DailySeries
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import java.time.LocalDate

@Composable
fun ChartsScreen(viewModel: ChartsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Trackers may have been added on another tab since this screen was created.
    DisposableEffect(Unit) { viewModel.reload(); onDispose { } }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Charts", style = MaterialTheme.typography.headlineMedium)
        if (state.trackers.isEmpty()) {
            Text(if (state.loading) "Loading..." else "Create a tracker and log some entries to see its timeline.")
            return@Column
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.trackers.forEach { t ->
                FilterChip(selected = t.id == state.selected?.id, onClick = { viewModel.select(t) }, label = { Text(t.name) })
            }
        }
        val nonEmpty = state.series.filter { it.values.isNotEmpty() }
        if (nonEmpty.isEmpty()) {
            Text("No data for this tracker yet.")
        } else {
            Timeline(nonEmpty, Modifier.fillMaxWidth().height(260.dp))
            val firstDay = nonEmpty.minOf { it.values.keys.min() }
            Text(
                "Day 0 is ${LocalDate.ofEpochDay(firstDay)}; the axis counts days from there. Gaps mean nothing was logged.",
                style = MaterialTheme.typography.bodySmall,
            )
            if (nonEmpty.size > 1) {
                Text("Lines: " + nonEmpty.joinToString { it.label }, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Timeline(lines: List<DailySeries>, modifier: Modifier) {
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(lines) {
        val first = lines.minOf { it.values.keys.min() }
        producer.runTransaction {
            lineSeries {
                for (s in lines) {
                    val days = s.values.keys.sorted()
                    series(x = days.map { (it - first).toDouble() }, y = days.map { s.values.getValue(it) })
                }
            }
        }
    }
    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberLineCartesianLayer(),
            startAxis = VerticalAxis.rememberStart(),
            bottomAxis = HorizontalAxis.rememberBottom(),
        ),
        modelProducer = producer,
        modifier = modifier,
    )
}
