package com.corelarry.feature.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.corelarry.model.CorrelationMethod
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import java.util.Locale

@Composable
fun InsightDetailScreen(viewModel: InsightDetailViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val result = state.result

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (result == null) {
            Text(if (state.loading) "Loading..." else "This insight is no longer available. Run the analysis again.")
            return@Column
        }
        Text(headline(result), style = MaterialTheme.typography.titleLarge)
        Text(effectText(result), style = MaterialTheme.typography.bodyLarge)
        result.secondaryEffect?.let {
            val label = when (result.method) {
                CorrelationMethod.SPEARMAN -> "Pearson r"
                CorrelationMethod.POINT_BISERIAL -> "Cohen's d"
                CorrelationMethod.EVENT_WINDOW -> "Mean difference"
                CorrelationMethod.PHI -> "Secondary"
            }
            Text("$label: ${String.format(Locale.US, "%.2f", it)}")
        }
        Text(
            "Based on ${result.n} days (effective sample size ${String.format(Locale.US, "%.1f", result.nEff)} after allowing for day-to-day similarity). " +
                "p = ${String.format(Locale.US, "%.4f", result.pValue)}, adjusted q = ${String.format(Locale.US, "%.4f", result.qValue)}.",
            style = MaterialTheme.typography.bodySmall,
        )

        val detail = state.detail
        if (detail != null && detail.points.isNotEmpty()) {
            Text("Each dot is one day", style = MaterialTheme.typography.titleMedium)
            Text("${result.aLabel} (across) vs ${result.bLabel} (up)", style = MaterialTheme.typography.bodySmall)
            ScatterPlot(detail.points, Modifier.fillMaxWidth().height(240.dp))

            Text("Strength at each lag", style = MaterialTheme.typography.titleMedium)
            Text(
                "Left to right: -7 to +7 days. Positive lags mean ${result.aLabel} comes first; negative lags mean ${result.bLabel} comes first. Empty bars mean too little data.",
                style = MaterialTheme.typography.bodySmall,
            )
            LagChart(detail.lagProfile.map { it.second ?: 0.0 }, Modifier.fillMaxWidth().height(200.dp))
        }
        Text(
            "Correlation is not causation. Treat this as a lead worth testing, not a conclusion.",
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ScatterPlot(points: List<Pair<Double, Double>>, modifier: Modifier) {
    val dot = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
    val axis = MaterialTheme.colorScheme.outline
    Canvas(modifier) {
        val pad = 12.dp.toPx()
        val xs = points.map { it.first }
        val ys = points.map { it.second }
        val minX = xs.min(); val maxX = xs.max(); val minY = ys.min(); val maxY = ys.max()
        val w = size.width - 2 * pad
        val h = size.height - 2 * pad
        fun px(x: Double) = pad + if (maxX == minX) w / 2 else ((x - minX) / (maxX - minX) * w).toFloat()
        fun py(y: Double) = size.height - pad - if (maxY == minY) h / 2 else ((y - minY) / (maxY - minY) * h).toFloat()
        drawLine(axis, Offset(pad, size.height - pad), Offset(size.width - pad, size.height - pad), 2f)
        drawLine(axis, Offset(pad, pad), Offset(pad, size.height - pad), 2f)
        for ((x, y) in points) drawCircle(dot, 4.dp.toPx(), Offset(px(x), py(y)))
    }
}

@Composable
private fun LagChart(values: List<Double>, modifier: Modifier) {
    val producer = remember { CartesianChartModelProducer() }
    LaunchedEffect(values) {
        producer.runTransaction { columnSeries { series(values) } }
    }
    CartesianChartHost(
        chart = rememberCartesianChart(
            rememberColumnCartesianLayer(),
            startAxis = VerticalAxis.rememberStart(),
            bottomAxis = HorizontalAxis.rememberBottom(),
        ),
        modelProducer = producer,
        modifier = modifier,
    )
}
