package com.practicum.golddigger.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.practicum.golddigger.presentation.screen.DashboardScreen
import com.practicum.golddigger.presentation.screen.PortfolioRoute

@Composable
fun GoldDiggerNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Dashboard) {
        composable<Dashboard> {
            DashboardScreen(onOpenMetal = { navController.navigate(Metals(it)) })
        }
        composable<Metals> {
            PortfolioRoute(viewModel = hiltViewModel())
        }
    }
}
