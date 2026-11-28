package com.haitech.find.core.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.haitech.find.features.auth.domain.contract.UserRole
import com.haitech.find.features.auth.presentation.ForgotPasswordScreen
import com.haitech.find.features.auth.presentation.LoginScreen
import com.haitech.find.features.auth.presentation.SplashScreen

@Composable
fun RootNavGraph(
    navController: NavHostController,
    startDestination: String = FinDRoutes.SPLASH,
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn(animationSpec = tween(200)) },
        exitTransition = { fadeOut(animationSpec = tween(200)) },
    ) {
        composable(FinDRoutes.SPLASH) {
            SplashScreen(
                onAuthenticated = { role -> navigateByRole(navController, role) },
                onUnauthenticated = {
                    navController.navigate(FinDRoutes.LOGIN) {
                        popUpTo(FinDRoutes.SPLASH) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(FinDRoutes.LOGIN) {
            LoginScreen(
                onLoginSuccess = { role -> navigateByRole(navController, role) },
                onNavigateForgotPassword = { navController.navigate(FinDRoutes.FORGOT_PASSWORD) },
            )
        }

        composable(FinDRoutes.FORGOT_PASSWORD) {
            ForgotPasswordScreen(onBack = { navController.popBackStack() })
        }

        composable(FinDRoutes.CUSTOMER_ROOT) {
            CustomerScaffold(onLogout = { navigateToLogin(navController) })
        }

        composable(FinDRoutes.OFFICER_ROOT) {
            OfficerScaffold(onLogout = { navigateToLogin(navController) })
        }
    }
}

/** Điều hướng vào Home theo [UserRole], xóa toàn bộ backstack Auth/Splash. */
private fun navigateByRole(
    navController: NavHostController,
    role: UserRole,
) {
    val target =
        if (role == UserRole.CUSTOMER) {
            FinDRoutes.CUSTOMER_ROOT
        } else {
            FinDRoutes.OFFICER_ROOT
        }
    navController.navigate(target) {
        popUpTo(0) { inclusive = true }
        launchSingleTop = true
    }
}

/** Đăng xuất: quay về Login và xóa sạch backstack. */
private fun navigateToLogin(navController: NavHostController) {
    navController.navigate(FinDRoutes.LOGIN) {
        popUpTo(0) { inclusive = true }
        launchSingleTop = true
    }
}
