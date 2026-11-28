package com.haitech.find.features.auth.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.theme.EmeraldPrimary
import com.haitech.find.core.designsystem.theme.NavyDark
import com.haitech.find.features.auth.domain.contract.UserRole

/**
 * LoginScreen — form đăng nhập gắn [LoginViewModel].
 *
 * Role điều hướng sau đăng nhập KHÔNG chọn thủ công mà lấy từ [UserProfile.role] do
 * [AuthRepository] trả về; tại đây chỉ hỗ trợ autofill tài khoản demo để test nhanh.
 */
@Composable
fun LoginScreen(
    onLoginSuccess: (UserRole) -> Unit,
    onNavigateForgotPassword: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.authenticatedRole) {
        uiState.authenticatedRole?.let(onLoginSuccess)
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(NavyDark)
                .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(EmeraldPrimary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.AccountBalance,
                        contentDescription = "Fin.D Logo",
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(36.dp),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Đăng nhập Fin.D",
                    style = MaterialTheme.typography.headlineMedium,
                )
                Text(
                    text = "Ngân hàng số thông minh & an toàn",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                )

                Spacer(modifier = Modifier.height(24.dp))

                FinDTextField(
                    value = uiState.email,
                    onValueChange = viewModel::onEmailChange,
                    label = "Email đăng nhập",
                    errorMessage = uiState.emailError,
                )

                Spacer(modifier = Modifier.height(16.dp))

                FinDTextField(
                    value = uiState.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = "Mật khẩu",
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = if (passwordVisible) "Ẩn mật khẩu" else "Hiện mật khẩu",
                            )
                        }
                    },
                    errorMessage = uiState.passwordError,
                )

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    TextButton(onClick = onNavigateForgotPassword) {
                        Text("Quên mật khẩu?", style = MaterialTheme.typography.labelSmall)
                    }
                }

                if (uiState.generalError != null) {
                    Text(
                        text = uiState.generalError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }

                FinDButton(
                    text = "Đăng nhập",
                    isLoading = uiState.isSubmitting,
                    onClick = viewModel::submitLogin,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Autofill tài khoản demo (role suy ra từ email, KHÔNG override role)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    TextButton(
                        onClick = {
                            viewModel.onEmailChange(DEMO_CUSTOMER_EMAIL)
                            viewModel.onPasswordChange(DEMO_PASSWORD)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Demo Customer", style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(
                        onClick = {
                            viewModel.onEmailChange(DEMO_OFFICER_EMAIL)
                            viewModel.onPasswordChange(DEMO_PASSWORD)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Demo Officer", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

private const val DEMO_CUSTOMER_EMAIL = "customer@find.vn"
private const val DEMO_OFFICER_EMAIL = "officer@find.vn"
private const val DEMO_PASSWORD = "123456"
