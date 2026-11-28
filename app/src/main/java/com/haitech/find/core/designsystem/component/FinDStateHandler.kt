package com.haitech.find.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haitech.find.core.common.UiState
import com.haitech.find.core.designsystem.theme.ErrorRed
import com.haitech.find.core.designsystem.theme.TextSecondary

@Composable
fun <T> FinDStateHandler(
    state: UiState<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onEmptyAction: (() -> Unit)? = null,
    loadingContent: @Composable () -> Unit,
    successContent: @Composable (T) -> Unit,
) {
    when (state) {
        is UiState.Loading -> loadingContent()
        is UiState.Empty ->
            Column(
                modifier =
                    modifier
                        .fillMaxSize()
                        .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Inbox,
                    contentDescription = "Trống",
                    tint = TextSecondary,
                    modifier = Modifier.size(64.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                )
                if (state.ctaLabel != null && onEmptyAction != null) {
                    Spacer(Modifier.height(20.dp))
                    FinDButton(text = state.ctaLabel, onClick = onEmptyAction)
                }
            }
        is UiState.Error ->
            Column(
                modifier =
                    modifier
                        .fillMaxSize()
                        .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = "Lỗi",
                    tint = ErrorRed,
                    modifier = Modifier.size(64.dp),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(20.dp))
                FinDButton(text = "Thử lại", onClick = onRetry)
            }
        is UiState.Success -> successContent(state.data)
    }
}
