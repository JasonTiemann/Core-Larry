package com.corelarry.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.corelarry.feature.charts.ChartsScreen
import com.corelarry.feature.insights.InsightsRoute
import com.corelarry.feature.log.LogScreen
import com.corelarry.feature.trackers.DataScreen
import com.corelarry.feature.trackers.TrackersScreen

private enum class Tab(val label: String, val icon: ImageVector) {
    LOG("Log", Icons.Default.Add),
    TRACKERS("Trackers", Icons.AutoMirrored.Filled.List),
    CHARTS("Charts", Icons.Default.ShowChart),
    INSIGHTS("Insights", Icons.Default.Insights),
    DATA("Data", Icons.Default.Storage),
}

@Composable
fun CoreLarryRoot() {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val tab = Tab.entries[selected]

    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = i == selected,
                        onClick = { selected = i },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) },
                    )
                }
            }
        },
    ) { inner ->
        Box(Modifier.padding(inner)) {
            when (tab) {
                Tab.LOG -> LogScreen()
                Tab.TRACKERS -> TrackersScreen()
                Tab.CHARTS -> ChartsScreen()
                Tab.INSIGHTS -> InsightsRoute()
                Tab.DATA -> DataScreen()
            }
        }
    }
}
