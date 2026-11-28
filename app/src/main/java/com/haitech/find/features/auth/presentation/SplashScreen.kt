package com.haitech.find.features.auth.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDLogo
import com.haitech.find.core.designsystem.theme.NavyDark
import com.haitech.find.features.auth.domain.contract.UserRole

/**
 * SplashScreen — kiểm tra session hiện tại và điều hướng theo [UserRole]
 * sau khi hiển thị logo Fin.D trong thời gian tối thiểu.
 */
@Composable
fun SplashScreen(
    onAuthenticated: (UserRole) -> Unit,
    onUnauthenticated: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val destination by viewModel.destination.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.resolveSession()
    }

    LaunchedEffect(destination) {
        when (val current = destination) {
            is SplashDestination.Authenticated -> onAuthenticated(current.role)
            SplashDestination.Unauthenticated -> onUnauthenticated()
            SplashDestination.Loading -> Unit
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(NavyDark),
        contentAlignment = Alignment.Center,
    ) {
        FinDLogo(
            iconSize = 56.dp,
            isDarkSurface = true,
        )
    }
}
