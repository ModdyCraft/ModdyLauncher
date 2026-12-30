package com.moddy.moddylauncher.presentation.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.moddy.moddylauncher.presentation.auth.AuthScreen
import com.moddy.moddylauncher.presentation.home.HomeScreen
import com.moddy.moddylauncher.presentation.splash.SplashScreen

@Composable
fun NavGraph(
    onExitApp: () -> Unit,
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Route.Splash,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None },
    ) {
        composable<Route.Splash> {
            SplashScreen(
                onNavigate = { destination ->
                    navController.navigate(destination) {
                        popUpTo<Route.Splash> { inclusive = true }
                    }
                },
                onExitForUpdate = onExitApp,
            )
        }

        composable<Route.Auth> {
            AuthScreen(
                onAuthenticated = {
                    navController.navigate(Route.Home) {
                        popUpTo<Route.Auth> { inclusive = true }
                    }
                },
            )
        }

        composable<Route.Home> {
            HomeScreen(
                onExitApp = onExitApp,
                onLauncherReset = {
                    navController.navigate(Route.Splash) {
                        popUpTo<Route.Home> { inclusive = true }
                    }
                },
            )
        }
    }
}
