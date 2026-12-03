package com.haitech.find.features.profile.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.R
import com.haitech.find.core.designsystem.component.FinDAppSettingsCard
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.component.ToastType
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.core.settings.LocalAppSettings
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.profile.domain.contract.CustomerProfile
import com.haitech.find.features.transfer.presentation.TransactionPinBottomSheet

/**
 * CustomerProfileScreen — Hồ sơ cá nhân Customer (SCREEN 3 của `change ui.html`).
 *
 * Tách rõ 2 vùng nghiệp vụ:
 *  - **Thông tin liên hệ**: khách hàng gửi yêu cầu thay đổi, Email chỉ đọc.
 *  - **Thông tin định danh** (badge "Cần NV hỗ trợ"): chỉ hiển thị field có thật trong model
 *    (mã khách hàng, họ tên pháp lý, trạng thái eKYC) + ghi chú liên hệ nhân viên.
 *
 * Giữ nguyên signature + [FinDStateHandler] (Loading/Empty/Error) + [FinDToastHost] + logic `isEditing`.
 */
@Composable
fun CustomerProfileScreen(
    onLogout: () -> Unit,
    onNavigateEkyc: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CustomerProfileViewModel = hiltViewModel(),
) {
    val finD = LocalFinDColors.current
    val uiState by viewModel.uiState.collectAsState()
    val isEditing by viewModel.isEditing.collectAsState()
    val form by viewModel.form.collectAsState()
    val feedback by viewModel.feedback.collectAsState()
    val showPinSetupSheet by viewModel.showPinSetupSheet.collectAsState()
    val isPinSubmitting by viewModel.isPinSubmitting.collectAsState()
    val pinSetupError by viewModel.pinSetupError.collectAsState()
    val showPasswordChange by viewModel.showPasswordChange.collectAsState()
    val passwordChangeForm by viewModel.passwordChangeForm.collectAsState()
    val passwordChangeError by viewModel.passwordChangeError.collectAsState()
    val isPasswordChanging by viewModel.isPasswordChanging.collectAsState()

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(finD.bg),
    ) {
        FinDStateHandler(
            state = uiState,
            onRetry = { viewModel.loadProfile() },
            loadingContent = { ProfileShimmer() },
            successContent = { profile ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item { ProfileHeroCard(profile) }

                    item {
                        ContactSection(
                            profile = profile,
                            isEditing = isEditing,
                            form = form,
                            onFullNameChange = viewModel::onFullNameChange,
                            onPhoneChange = viewModel::onPhoneChange,
                            onAddressChange = viewModel::onAddressChange,
                            onDateOfBirthChange = viewModel::onDateOfBirthChange,
                            onNationalIdChange = viewModel::onNationalIdChange,
                            onEdit = viewModel::startEditing,
                            onSave = viewModel::save,
                            onCancel = viewModel::cancelEditing,
                        )
                    }

                    item { IdentityInfoCard(profile) }

                    item { EkycActionCard(status = profile.ekycStatus, onNavigateEkyc = onNavigateEkyc) }

                    item { FinDAppSettingsCard() }

                    item {
                        SecurityAccountCard(
                            onLogout = onLogout,
                            onChangePassword = viewModel::openPasswordChange,
                            onSetTransactionPin = viewModel::openPinSetup,
                        )
                    }
                }
            },
        )

        feedback?.let { fb ->
            FinDToastHost(
                toastData =
                    ToastData(
                        message = fb.message,
                        type = if (fb.isError) ToastType.ERROR else ToastType.SUCCESS,
                    ),
                onDismiss = viewModel::consumeFeedback,
            )
        }

        // Sheet cài/đổi mã PIN giao dịch — dùng lại cho cả flow transfer
        if (showPinSetupSheet) {
            TransactionPinBottomSheet(
                isSetup = true,
                pinError = pinSetupError,
                isSubmitting = isPinSubmitting,
                onSubmit = viewModel::submitTransactionPin,
                onDismiss = viewModel::dismissPinSetup,
            )
        }

        if (showPasswordChange) {
            PasswordChangeDialog(
                form = passwordChangeForm,
                error = passwordChangeError,
                isSubmitting = isPasswordChanging,
                onPinChange = viewModel::onPasswordPinChange,
                onNewPasswordChange = viewModel::onNewPasswordChange,
                onConfirmPasswordChange = viewModel::onConfirmNewPasswordChange,
                onSubmit = viewModel::submitPasswordChange,
                onDismiss = viewModel::dismissPasswordChange,
            )
        }
    }
}

@Composable
private fun PasswordChangeDialog(
    form: PasswordChangeForm,
    error: String?,
    isSubmitting: Boolean,
    onPinChange: (String) -> Unit,
    onNewPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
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
                    )
                    .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Đổi mật khẩu bằng PIN",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = finD.text,
            )
            Text(
                text = "Nhập PIN giao dịch để xác nhận thay đổi mật khẩu.",
                style = MaterialTheme.typography.bodySmall,
                color = finD.textMuted,
            )
            FinDTextField(
                value = form.pin,
                onValueChange = onPinChange,
                label = "PIN giao dịch",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
            )
            FinDTextField(
                value = form.newPassword,
                onValueChange = onNewPasswordChange,
                label = "Mật khẩu mới (ít nhất 8 ký tự)",
                visualTransformation = PasswordVisualTransformation(),
            )
            FinDTextField(
                value = form.confirmPassword,
                onValueChange = onConfirmPasswordChange,
                label = "Nhập lại mật khẩu mới",
                visualTransformation = PasswordVisualTransformation(),
            )
            error?.let {
                Text(text = it, style = MaterialTheme.typography.labelMedium, color = finD.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FinDButton(
                    text = "Hủy",
                    onClick = onDismiss,
                    enabled = !isSubmitting,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = finD.surface, contentColor = finD.text),
                )
                FinDButton(
                    text = "Xác nhận",
                    onClick = onSubmit,
                    isLoading = isSubmitting,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ProfileHeroCard(profile: CustomerProfile) {
    val finD = LocalFinDColors.current
    Row(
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
                )
                .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .neoBrutalistSurface(
                        backgroundColor = finD.heroBg,
                        borderColor = finD.border,
                        shadowColor = finD.heroShadow,
                        cornerRadius = FinDRadii.CardSmall,
                        borderWidth = FinDBrutal.BorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffsetSmall,
                    )
                    .size(56.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = FinDIcons.User,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(28.dp),
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = profile.fullName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = finD.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(FinDRadii.Badge))
                        .background(profile.ekycStatus.badgeColor())
                        .border(FinDBrutal.BadgeBorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = if (profile.ekycStatus == EkycStatus.VERIFIED) FinDIcons.Check else FinDIcons.AlertCircle,
                    contentDescription = null,
                    tint = finD.text,
                    modifier = Modifier.size(12.dp),
                )
                Text(
                    text = "eKYC ${profile.ekycStatus.label()}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = finD.text,
                )
            }
        }
    }
}

@Composable
private fun EkycActionCard(
    status: EkycStatus,
    onNavigateEkyc: () -> Unit,
) {
    // Thẻ eKYC luôn hiển thị trạng thái; chỉ ẩn nút chụp khi đã VERIFIED
    // (khách đã xác thực không cần chụp lại).
    val finD = LocalFinDColors.current
    SectionCard(
        title = stringResource(R.string.profile_ekyc_verify),
        badgeText = status.label(),
        badgeColor = status.badgeColor(),
    ) {
        Text(
            text =
                if (status == EkycStatus.VERIFIED) {
                    stringResource(R.string.profile_ekyc_verified)
                } else {
                    stringResource(R.string.profile_ekyc_prompt)
                },
            style = MaterialTheme.typography.bodyMedium,
            color = finD.textMuted,
        )
        if (status != EkycStatus.VERIFIED) {
            FinDButton(
                text = stringResource(R.string.profile_ekyc_capture),
                onClick = onNavigateEkyc,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    badgeColor: Color = Color.Unspecified,
    action: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val finD = LocalFinDColors.current
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = finD.text,
                modifier = Modifier.weight(1f),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (badgeText != null) {
                    ProfileBadge(text = badgeText, color = badgeColor)
                }
                action?.invoke()
            }
        }
        content()
    }
}

@Composable
private fun ProfileBadge(
    text: String,
    color: Color,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(FinDRadii.Badge))
                .background(color)
                .border(FinDBrutal.BadgeBorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge))
                .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = finD.text,
        )
    }
}

@Composable
private fun ContactSection(
    profile: CustomerProfile,
    isEditing: Boolean,
    form: ProfileForm,
    onFullNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onDateOfBirthChange: (String) -> Unit,
    onNationalIdChange: (String) -> Unit,
    onEdit: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    val finD = LocalFinDColors.current
    SectionCard(
        title = stringResource(R.string.profile_contact_info),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProfileBadge(
                text =
                    if (isEditing) {
                        stringResource(R.string.profile_badge_requesting)
                    } else {
                        stringResource(R.string.profile_badge_request_only)
                    },
                color = if (isEditing) finD.accentSoft else finD.accentBlue,
            )
            if (!isEditing) EditChip(onClick = onEdit)
        }
        if (isEditing) {
            FinDTextField(
                value = form.fullName,
                onValueChange = onFullNameChange,
                label = stringResource(R.string.profile_full_name),
            )
            FinDTextField(
                value = form.phone,
                onValueChange = onPhoneChange,
                label = stringResource(R.string.profile_phone),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
            // Email chỉ đọc — ProfileForm không hỗ trợ sửa email.
            ReadOnlyField(label = stringResource(R.string.profile_email), value = profile.email)
            FinDTextField(
                value = form.address,
                onValueChange = onAddressChange,
                label = stringResource(R.string.profile_address),
            )
            FinDTextField(
                value = form.dateOfBirth,
                onValueChange = onDateOfBirthChange,
                label = stringResource(R.string.profile_date_of_birth),
                placeholder = "yyyy-MM-dd",
            )
            FinDTextField(
                value = form.nationalId,
                onValueChange = onNationalIdChange,
                label = stringResource(R.string.profile_national_id),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FinDButton(
                    text = stringResource(R.string.common_cancel),
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = finD.surface, contentColor = finD.text),
                )
                FinDButton(
                    text = stringResource(R.string.profile_request_changes),
                    onClick = onSave,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            ReadOnlyField(label = stringResource(R.string.profile_full_name), value = profile.fullName)
            ReadOnlyField(label = stringResource(R.string.profile_phone), value = profile.phone, mono = true)
            ReadOnlyField(label = stringResource(R.string.profile_email), value = profile.email)
            ReadOnlyField(label = stringResource(R.string.profile_address), value = profile.address)
            ReadOnlyField(label = stringResource(R.string.profile_date_of_birth), value = profile.dateOfBirth)
            ReadOnlyField(label = stringResource(R.string.profile_national_id), value = profile.nationalId, mono = true)
        }
    }
}

@Composable
private fun EditChip(onClick: () -> Unit) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(FinDRadii.Button))
                .background(finD.primary)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Button))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.profile_request_start),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = finD.onPrimary,
        )
    }
}

@Composable
private fun ReadOnlyField(
    label: String,
    value: String,
    mono: Boolean = false,
) {
    val finD = LocalFinDColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = finD.textMuted,
        )
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FinDRadii.Input))
                    .background(finD.surfaceAlt)
                    .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Input))
                    .padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = value.ifBlank { "—" },
                style = if (mono) FinDNumericStyles.BodyNumber else MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = finD.text,
                modifier = Modifier.fillMaxWidth(),
                softWrap = true,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun IdentityInfoCard(profile: CustomerProfile) {
    val finD = LocalFinDColors.current
    SectionCard(
        title = stringResource(R.string.profile_identity_info),
        badgeText = stringResource(R.string.profile_badge_staff_support),
        badgeColor = finD.accentSoft,
    ) {
        IdentityRow(label = stringResource(R.string.profile_legal_name), value = profile.fullName)
        RowDivider()
        IdentityRow(label = stringResource(R.string.profile_date_of_birth), value = profile.dateOfBirth)
        RowDivider()
        IdentityRow(label = stringResource(R.string.profile_national_id), value = profile.nationalId, mono = true)
        RowDivider()
        IdentityRow(label = stringResource(R.string.profile_ekyc_status), value = profile.ekycStatus.label())
        InfoNote(
            text = stringResource(R.string.profile_identity_note),
        )
    }
}

@Composable
private fun IdentityRow(
    label: String,
    value: String,
    mono: Boolean = false,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = finD.textMuted,
        )
        Text(
            text = value,
            style = if (mono) FinDNumericStyles.BodyNumber else MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.ExtraBold,
            color = finD.text,
        )
    }
}

@Composable
private fun RowDivider() {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(finD.border.copy(alpha = 0.2f)),
    )
}

@Composable
private fun InfoNote(text: String) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(FinDRadii.CardSmall))
                .background(finD.surfaceAlt)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.CardSmall))
                .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = FinDIcons.AlertCircle,
            contentDescription = null,
            tint = finD.textMuted,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Medium,
            color = finD.textMuted,
        )
    }
}

@Composable
private fun SecurityAccountCard(
    onLogout: () -> Unit,
    onChangePassword: () -> Unit,
    onSetTransactionPin: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val appSettings = LocalAppSettings.current

    SectionCard(title = stringResource(R.string.profile_security_account)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(FinDRadii.CardSmall))
                    .clickable { appSettings.onAppLockEnabledChange(!appSettings.appLockEnabled) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(FinDRadii.IconBox))
                            .background(finD.accentIndigo)
                            .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.IconBox)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = FinDIcons.Fingerprint,
                        contentDescription = null,
                        tint = finD.text,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.profile_biometric_login),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = finD.text,
                    )
                    Text(
                        text = stringResource(R.string.profile_biometric_method),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = finD.textMuted,
                    )
                }
            }
            NeoSwitch(checked = appSettings.appLockEnabled)
        }

        SurfaceActionButton(
            icon = FinDIcons.Lock,
            label = stringResource(R.string.profile_change_password_pin),
            onClick = onChangePassword,
        )

        SurfaceActionButton(
            icon = FinDIcons.Fingerprint,
            label = stringResource(R.string.profile_txn_pin),
            onClick = onSetTransactionPin,
        )

        FinDButton(
            text = stringResource(R.string.common_logout),
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = finD.errorBg, contentColor = finD.error),
        )
    }
}

@Composable
private fun NeoSwitch(checked: Boolean) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .width(44.dp)
                .height(26.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(if (checked) finD.success else finD.surfaceAlt)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(13.dp))
                .padding(3.dp),
        contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier =
                Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, finD.border, CircleShape),
        )
    }
}

@Composable
private fun SurfaceActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Button,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .clip(RoundedCornerShape(FinDRadii.Button))
                .clickable(onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = finD.text,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = finD.text,
            )
        }
        Icon(
            imageVector = FinDIcons.ArrowRight,
            contentDescription = null,
            tint = finD.text,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun ProfileShimmer() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ShimmerBox(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(96.dp),
        )
        ShimmerBox(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(220.dp),
        )
        ShimmerBox(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(160.dp),
        )
        ShimmerBox(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(140.dp),
        )
    }
}

@Composable
private fun EkycStatus.label(): String =
    when (this) {
        EkycStatus.UNVERIFIED -> stringResource(R.string.profile_ekyc_unverified)
        EkycStatus.PENDING -> stringResource(R.string.profile_ekyc_pending)
        EkycStatus.VERIFIED -> stringResource(R.string.profile_ekyc_verified)
    }

@Composable
private fun EkycStatus.badgeColor(): Color {
    val finD = LocalFinDColors.current
    return when (this) {
        EkycStatus.UNVERIFIED -> finD.accentCoral
        EkycStatus.PENDING -> finD.accentSoft
        EkycStatus.VERIFIED -> finD.accentMint
    }
}
