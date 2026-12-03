package com.haitech.find.features.auth.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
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
import com.haitech.find.core.designsystem.theme.JetBrainsMonoFamily
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.auth.domain.contract.UserRole

/**
 * LoginScreen — form đăng nhập gắn [LoginViewModel].
 *
 * Giao diện Neo-Brutalism: logo chip Navy/Cobalt, nền chấm bi, card trắng viền đen + bóng cứng,
 * input có icon đầu dòng và nút ĐĂNG NHẬP →.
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

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .padding(horizontal = 20.dp, vertical = 24.dp),
        ) {
            LoginHeaderSection()

            Spacer(
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = 24.dp),
            )

            LoginFormCard(
                uiState = uiState,
                passwordVisible = passwordVisible,
                onEmailChange = viewModel::onEmailChange,
                onPasswordChange = viewModel::onPasswordChange,
                onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                onNavigateForgotPassword = onNavigateForgotPassword,
                onSubmitLogin = viewModel::submitLogin,
            )

            Spacer(
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = 20.dp),
            )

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
}

@Composable
private fun LoginHeaderSection() {
    val finD = LocalFinDColors.current
    Column(modifier = Modifier.padding(top = 8.dp)) {
        // Logo chip Sapphire + bóng cứng (theo Design Spec)
        Row(
            modifier =
                Modifier
                    .neoBrutalistSurface(
                        backgroundColor = finD.assetCardBg,
                        borderColor = finD.border,
                        shadowColor = finD.assetCardShadow,
                        cornerRadius = FinDRadii.CardSmall,
                        borderWidth = FinDBrutal.BorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffset,
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Fin.D",
                color = Color.White,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 20.sp,
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.auth_welcome_back),
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 24.sp,
            lineHeight = 30.sp,
            letterSpacing = (-0.5).sp,
            color = finD.text,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.auth_login_subtitle),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = finD.textMuted,
        )
    }
}

@Composable
private fun LoginFormCard(
    uiState: LoginUiState,
    passwordVisible: Boolean,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePasswordVisibility: () -> Unit,
    onNavigateForgotPassword: () -> Unit,
    onSubmitLogin: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val fieldLabelStyle =
        MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp,
        )
    val passwordTextStyle =
        TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            color = finD.text,
        )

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
                onValueChange = onEmailChange,
                label = stringResource(R.string.auth_email_label).uppercase(),
                labelStyle = fieldLabelStyle,
                leadingIcon = {
                    Icon(
                        imageVector = FinDIcons.Mail,
                        contentDescription = null,
                        tint = finD.textMuted,
                        modifier = Modifier.size(18.dp),
                    )
                },
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                errorMessage = uiState.emailError,
            )

            Spacer(modifier = Modifier.height(16.dp))

            FinDTextField(
                value = uiState.password,
                onValueChange = onPasswordChange,
                label = stringResource(R.string.auth_password_label).uppercase(),
                labelStyle = fieldLabelStyle,
                leadingIcon = {
                    Icon(
                        imageVector = FinDIcons.Lock,
                        contentDescription = null,
                        tint = finD.textMuted,
                        modifier = Modifier.size(18.dp),
                    )
                },
                visualTransformation =
                    if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                textStyle = passwordTextStyle,
                keyboardOptions =
                    KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                keyboardActions = KeyboardActions(onDone = { onSubmitLogin() }),
                trailingIcon = {
                    val toggleDesc =
                        if (passwordVisible) {
                            stringResource(R.string.auth_hide_password)
                        } else {
                            stringResource(R.string.auth_show_password)
                        }
                    Box(
                        modifier =
                            Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = toggleDesc,
                                    onClick = onTogglePasswordVisibility,
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (passwordVisible) FinDIcons.EyeOff else FinDIcons.Eye,
                            contentDescription = toggleDesc,
                            tint = finD.text,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                errorMessage = uiState.passwordError,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = stringResource(R.string.auth_forgot_password),
                    style = MaterialTheme.typography.labelMedium,
                    color = finD.primary,
                    fontWeight = FontWeight.ExtraBold,
                    textDecoration = TextDecoration.Underline,
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onNavigateForgotPassword)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (uiState.generalError != null) {
                Text(
                    text = uiState.generalError,
                    color = finD.error,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
            }

            FinDButton(
                text = stringResource(R.string.auth_login_action).uppercase(),
                isLoading = uiState.isSubmitting,
                onClick = onSubmitLogin,
                trailingIcon = FinDIcons.ArrowRight,
                textStyle =
                    MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp,
                    ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
