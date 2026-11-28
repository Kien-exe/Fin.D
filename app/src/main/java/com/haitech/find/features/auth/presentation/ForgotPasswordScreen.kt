package com.haitech.find.features.auth.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.theme.EmeraldPrimary
import com.haitech.find.core.designsystem.theme.ErrorRed

/**
 * ForgotPasswordScreen — gửi liên kết khôi phục mật khẩu.
 *
 * Chống dò email tồn tại bằng thông điệp chung và nút gửi lại có cooldown chống spam.
 */
@Composable
fun ForgotPasswordScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ForgotPasswordViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Quay lại đăng nhập",
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Quên mật khẩu",
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Nhập email đăng ký để nhận liên kết khôi phục mật khẩu.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        )

        Spacer(modifier = Modifier.height(24.dp))

        FinDTextField(
            value = uiState.email,
            onValueChange = viewModel::onEmailChange,
            label = "Email đăng ký",
            errorMessage = uiState.emailError,
        )

        uiState.feedback?.let { message ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = if (uiState.isSuccess) EmeraldPrimary else ErrorRed,
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        FinDButton(
            text =
                if (uiState.cooldownSeconds > 0) {
                    "Gửi lại sau ${uiState.cooldownSeconds}s"
                } else {
                    "Gửi liên kết khôi phục"
                },
            isLoading = uiState.isSubmitting,
            enabled = uiState.cooldownSeconds == 0,
            onClick = viewModel::submit,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
