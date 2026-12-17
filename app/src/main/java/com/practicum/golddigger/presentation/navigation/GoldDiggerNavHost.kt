package com.practicum.golddigger.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.practicum.golddigger.presentation.screen.CurrencyRoute
import com.practicum.golddigger.presentation.screen.DashboardRoute
import com.practicum.golddigger.presentation.screen.PortfolioRoute

@Composable
fun GoldDiggerNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = Dashboard) {
        composable<Dashboard> { entry ->
            DashboardRoute(
                viewModel = hiltViewModel(),
                onOpenMetal = { metal -> entry.ifResumed { navController.navigate(Metals(metal)) } },
                onOpenCurrency = { currency -> entry.ifResumed { navController.navigate(Currency(currency)) } },
            )
        }
        composable<Metals> {
            PortfolioRoute(
                viewModel = hiltViewModel(),
                onBack = dropUnlessResumed { navController.popBackStack() },
            )
        }
        composable<Currency> {
            CurrencyRoute(
                viewModel = hiltViewModel(),
                onBack = dropUnlessResumed { navController.popBackStack() },
            )
        }
    }
}

// A second tap while a transition is running would open the screen twice or pop the start screen.
private inline fun NavBackStackEntry.ifResumed(action: () -> Unit) {
    if (lifecycle.currentState == Lifecycle.State.RESUMED) action()
}
