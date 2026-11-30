package com.corelarry.feature.insights

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.corelarry.model.CorrelationMethod
import com.corelarry.model.CorrelationResult
import java.util.Locale
import kotlin.math.abs

@Composable
fun InsightsScreen(onOpen: (Long) -> Unit, viewModel: InsightsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val results = state.results

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Insights", style = MaterialTheme.typography.headlineMedium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(enabled = !state.running, onClick = viewModel::runAnalysis) { Text("Run analysis now") }
                    if (state.running) CircularProgressIndicator(Modifier.padding(4.dp))
                }
                Text(
                    "Analysis also runs nightly. Only patterns that survive a correction for testing many pairs are shown.",
                    style = MaterialTheme.typography.bodySmall,
                )
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        }
        if (results != null && results.isEmpty()) {
            item {
                Text(
                    if (state.lastRunCount == 0) "Insufficient data: no pattern is strong enough yet. Keep logging for a few more weeks."
                    else "No insights yet. Log for at least two weeks, then run the analysis.",
                )
            }
        }
        items(results.orEmpty(), key = { it.id }) { r ->
            Card(Modifier.fillMaxWidth().clickable { onOpen(r.id) }) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(headline(r), style = MaterialTheme.typography.titleMedium)
                    Text(effectText(r), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${r.n} days, confidence ${percent(1.0 - r.qValue)}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
    }
}

private fun percent(x: Double) = String.format(Locale.US, "%.0f%%", x * 100)

/** Plain-language summary of one result. */
fun headline(r: CorrelationResult): String {
    val positive = r.effect > 0
    return when {
        r.method == CorrelationMethod.EVENT_WINDOW ->
            "After \"${r.aLabel}\", \"${r.bLabel}\" is ${if (positive) "higher" else "lower"} over the next ${r.lag} days"
        r.lag == 0 ->
            if (positive) "\"${r.aLabel}\" and \"${r.bLabel}\" rise and fall together"
            else "When \"${r.aLabel}\" is up, \"${r.bLabel}\" tends to be down"
        else ->
            "\"${r.aLabel}\" today and \"${r.bLabel}\" ${r.lag} day${if (r.lag == 1) "" else "s"} later " +
                if (positive) "move together" else "move in opposite directions"
    }
}

fun effectText(r: CorrelationResult): String {
    val e = String.format(Locale.US, "%.2f", r.effect)
    val strength = when {
        abs(r.effect) >= 0.7 -> "strong"
        abs(r.effect) >= 0.4 -> "moderate"
        else -> "weak"
    }
    val metric = when (r.method) {
        CorrelationMethod.SPEARMAN -> "Spearman rank correlation"
        CorrelationMethod.POINT_BISERIAL -> "Point-biserial correlation"
        CorrelationMethod.PHI -> "Phi coefficient"
        CorrelationMethod.EVENT_WINDOW -> "Cohen's d"
    }
    return "$metric $e ($strength)"
}
