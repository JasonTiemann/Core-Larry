package com.corelarry.feature.insights

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

/** Insights tab: ranked list, with a detail screen for each result. */
@Composable
fun InsightsRoute() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "list") {
        composable("list") { InsightsScreen(onOpen = { nav.navigate("detail/$it") }) }
        composable(
            route = "detail/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { InsightDetailScreen() }
    }
}
