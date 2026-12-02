package com.haitech.find.features.auth.presentation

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.R
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.InterFontFamily
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.auth.domain.contract.UserRole

/**
 * LoginScreen — form đăng nhập gắn [LoginViewModel].
 *
 * Role điều hướng sau đăng nhập KHÔNG chọn thủ công mà lấy từ [UserProfile.role] do
 * [AuthRepository] trả về. Theo Design Spec (`change ui.html` — SCREEN 1) màn hình là
 * "clean login" không có demo switcher.
 *
 * Signature được giữ nguyên để không phá vỡ luồng điều hướng hiện tại.
 */
@Composable
fun LoginScreen(
    onLoginSuccess: (UserRole) -> Unit,
    onNavigateForgotPassword: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel(),
) {
    val finD = LocalFinDColors.current
    val uiState by viewModel.uiState.collectAsState()
    var passwordVisible by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.authenticatedRole) {
        uiState.authenticatedRole?.let(onLoginSuccess)
    }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
    ) {
        // Logo chip Navy + bóng Cobalt (theo Design Spec)
        Row(
            modifier =
                Modifier
                    .neoBrutalistSurface(
                        backgroundColor = finD.heroBg,
                        borderColor = finD.border,
                        shadowColor = finD.heroShadow,
                        cornerRadius = FinDRadii.CardSmall,
                        borderWidth = FinDBrutal.BorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffset,
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = FinDIcons.Bank,
                contentDescription = null,
                tint = finD.success,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Fin.D",
                color = Color.White,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 20.sp,
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = stringResource(R.string.auth_welcome_back),
            style = MaterialTheme.typography.headlineLarge,
            color = finD.text,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.auth_login_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = finD.textMuted,
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Login Form Card — `.nb-card`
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
            Column(modifier = Modifier.padding(22.dp)) {
                FinDTextField(
                    value = uiState.email,
                    onValueChange = viewModel::onEmailChange,
                    label = stringResource(R.string.auth_email_label),
                    errorMessage = uiState.emailError,
                )

                Spacer(modifier = Modifier.height(20.dp))

                FinDTextField(
                    value = uiState.password,
                    onValueChange = viewModel::onPasswordChange,
                    label = stringResource(R.string.auth_password_label),
                    visualTransformation =
                        if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) FinDIcons.EyeOff else FinDIcons.Eye,
                                contentDescription =
                                    if (passwordVisible) {
                                        stringResource(R.string.auth_hide_password)
                                    } else {
                                        stringResource(R.string.auth_show_password)
                                    },
                                tint = finD.textMuted,
                            )
                        }
                    },
                    errorMessage = uiState.passwordError,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onNavigateForgotPassword) {
                        Text(
                            text = stringResource(R.string.auth_forgot_password),
                            style = MaterialTheme.typography.labelMedium,
                            color = finD.primary,
                            fontWeight = FontWeight.ExtraBold,
                            textDecoration = TextDecoration.Underline,
                        )
                    }
                }

                if (uiState.generalError != null) {
                    Text(
                        text = uiState.generalError.orEmpty(),
                        color = finD.error,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }

                FinDButton(
                    text = stringResource(R.string.auth_login_action),
                    isLoading = uiState.isSubmitting,
                    onClick = viewModel::submitLogin,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = stringResource(R.string.auth_security_footer),
            style = MaterialTheme.typography.labelSmall,
            color = finD.textMuted,
            textAlign = TextAlign.Center,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
        )
    }
}
