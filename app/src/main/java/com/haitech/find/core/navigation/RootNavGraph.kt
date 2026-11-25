package com.haitech.find.core.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.haitech.find.features.auth.presentation.LoginScreen

@Composable
fun RootNavGraph(
    navController: NavHostController,
    startDestination: String = FinDRoutes.LOGIN
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn(animationSpec = tween(200)) },
        exitTransition = { fadeOut(animationSpec = tween(200)) }
    ) {
        composable(FinDRoutes.LOGIN) {
            LoginScreen(
                onLoginSuccess = { role ->
                    val target = if (role == UserRole.CUSTOMER) {
                        FinDRoutes.CUSTOMER_ROOT
                    } else {
                        FinDRoutes.OFFICER_ROOT
                    }
                    navController.navigate(target) {
                        popUpTo(FinDRoutes.LOGIN) { inclusive = true }
                    }
                }
            )
        }

        composable(FinDRoutes.CUSTOMER_ROOT) {
            CustomerScaffold(
                onLogout = {
                    navController.navigate(FinDRoutes.LOGIN) {
                        popUpTo(FinDRoutes.CUSTOMER_ROOT) { inclusive = true }
                    }
                }
            )
        }

        composable(FinDRoutes.OFFICER_ROOT) {
            OfficerScaffold(
                onLogout = {
                    navController.navigate(FinDRoutes.LOGIN) {
                        popUpTo(FinDRoutes.OFFICER_ROOT) { inclusive = true }
                    }
                }
            )
        }
    }
}
