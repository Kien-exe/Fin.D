package com.haitech.find.features.auth.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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

@Composable
fun ForgotPasswordScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ForgotPasswordViewModel = hiltViewModel(),
) {
    val finD = LocalFinDColors.current
    val uiState by viewModel.uiState.collectAsState()
    val isActivation = uiState.mode == AccountAccessMode.ACTIVATE

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconButton(onClick = onBack) {
            Icon(FinDIcons.ArrowLeft, contentDescription = "Quay lại đăng nhập", tint = finD.text)
        }
        Text(
            text = if (isActivation) "Kích hoạt tài khoản" else "Đặt lại mật khẩu bằng PIN",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
        Text(
            text =
                if (isActivation) {
                    "Nhập email và mật khẩu khởi tạo officer đã cấp, sau đó đặt mật khẩu riêng của bạn."
                } else {
                    "Dùng mã PIN giao dịch đã cài để xác thực và tạo mật khẩu mới."
                },
            style = MaterialTheme.typography.bodySmall,
            color = finD.textMuted,
        )

        Spacer(Modifier.height(8.dp))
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
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FinDTextField(
                    value = uiState.email,
                    onValueChange = viewModel::onEmailChange,
                    label = "Email tài khoản",
                    errorMessage = uiState.emailError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                if (isActivation) {
                    FinDTextField(
                        value = uiState.temporaryPassword,
                        onValueChange = viewModel::onTemporaryPasswordChange,
                        label = "Mật khẩu khởi tạo",
                        errorMessage = uiState.credentialError,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                } else {
                    FinDTextField(
                        value = uiState.pin,
                        onValueChange = viewModel::onPinChange,
                        label = "Mã PIN giao dịch",
                        errorMessage = uiState.credentialError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
                FinDTextField(
                    value = uiState.newPassword,
                    onValueChange = viewModel::onNewPasswordChange,
                    label = "Mật khẩu mới (ít nhất 8 ký tự)",
                    errorMessage = uiState.passwordError,
                    visualTransformation = PasswordVisualTransformation(),
                )
                FinDTextField(
                    value = uiState.confirmPassword,
                    onValueChange = viewModel::onConfirmPasswordChange,
                    label = "Nhập lại mật khẩu mới",
                    errorMessage = uiState.confirmPasswordError,
                    visualTransformation = PasswordVisualTransformation(),
                )

                uiState.feedback?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.isSuccess) finD.successText else finD.error,
                    )
                }

                FinDButton(
                    text = if (isActivation) "Kích hoạt tài khoản" else "Xác thực PIN và đặt lại",
                    isLoading = uiState.isSubmitting,
                    onClick = viewModel::submit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = viewModel::toggleMode).padding(12.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = if (isActivation) "Đã cài PIN giao dịch? Đặt lại bằng PIN" else "Có mật khẩu khởi tạo? Kích hoạt tài khoản",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = finD.primary,
            )
        }
    }
}
