package com.haitech.find.features.auth.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDLogo
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.auth.domain.contract.UserRole

/**
 * SplashScreen — kiểm tra session hiện tại và điều hướng theo [UserRole]
 * sau khi hiển thị logo Fin.D trong thời gian tối thiểu.
 *
 * Giao diện Neo-Brutalism: nền Navy [LocalFinDColors.heroBg] + logo + chỉ báo tải.
 * Signature được giữ nguyên để không phá vỡ luồng điều hướng hiện tại.
 */
@Composable
fun SplashScreen(
    onAuthenticated: (UserRole) -> Unit,
    onUnauthenticated: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SplashViewModel = hiltViewModel(),
) {
    val finD = LocalFinDColors.current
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
                .background(finD.heroBg),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FinDLogo(
                iconSize = 56.dp,
                isDarkSurface = true,
            )

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Ngân hàng số thông minh & an toàn",
                style = MaterialTheme.typography.bodySmall,
                color = finD.heroMuted,
            )

            Spacer(modifier = Modifier.height(32.dp))

            LinearProgressIndicator(
                modifier =
                    Modifier
                        .width(140.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp)),
                color = finD.heroShadow,
                trackColor = finD.heroMuted.copy(alpha = 0.25f),
            )
        }
    }
}
