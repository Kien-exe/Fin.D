package com.haitech.find.features.auth.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors

/**
 * ForgotPasswordScreen — gửi liên kết khôi phục mật khẩu.
 *
 * Chống dò email tồn tại bằng thông điệp chung và nút gửi lại có cooldown chống spam.
 * Giao diện Neo-Brutalism (nền chấm bi + form card viền 2.dp + bóng cứng 4.dp).
 *
 * Signature được giữ nguyên để không phá vỡ luồng điều hướng hiện tại.
 */
@Composable
fun ForgotPasswordScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ForgotPasswordViewModel = hiltViewModel(),
) {
    val finD = LocalFinDColors.current
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = FinDIcons.ArrowLeft,
                contentDescription = "Quay lại đăng nhập",
                tint = finD.text,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Quên mật khẩu",
            style = MaterialTheme.typography.headlineMedium,
            color = finD.text,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Nhập email đăng ký để nhận liên kết khôi phục mật khẩu.",
            style = MaterialTheme.typography.bodySmall,
            color = finD.textMuted,
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Form Card — `.nb-card`
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .neoBrutalistSurface(
                        backgroundColor = finD.surface,
                        borderColor = finD.border,
                        shadowColor = finD.shadow,
                        cornerRadius = FinDRadii.Card,
                        borderWidth = FinDBrutal.BorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffset,
                    ),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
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
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.isSuccess) finD.successText else finD.error,
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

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
    }
}
