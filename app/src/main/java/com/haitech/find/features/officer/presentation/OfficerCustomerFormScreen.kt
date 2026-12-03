package com.haitech.find.features.officer.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.component.ToastType
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.auth.domain.contract.EkycStatus
import com.haitech.find.features.officer.domain.contract.CustomerCreationResult

/**
 * OfficerCustomerFormScreen — Tạo mới / Sửa thông tin khách hàng theo phong cách Neo-Brutalism:
 * thẻ form nét dày, chip trạng thái eKYC và nút tạo/cập nhật có hiệu ứng ấn cơ học.
 *
 * @param customerId null = tạo mới, ngược lại là id khách hàng cần chỉnh sửa.
 */
@Composable
fun OfficerCustomerFormScreen(
    customerId: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OfficerCustomerFormViewModel = hiltViewModel(),
) {
    val finD = LocalFinDColors.current
    val state by viewModel.state.collectAsState()

    LaunchedEffect(customerId) {
        viewModel.start(customerId)
    }

    LaunchedEffect(state.isSaved, state.createdCustomerCredentials) {
        if (state.isSaved && state.createdCustomerCredentials == null) {
            onBack()
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FormHeader(isEditMode = state.isEditMode, onBack = onBack)

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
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
                            .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    FormSectionLabel(text = "Thông tin khách hàng")
                    FinDTextField(
                        value = state.fullName,
                        onValueChange = viewModel::onFullNameChange,
                        label = "Họ và tên",
                        errorMessage = state.fullNameError,
                    )
                    FinDTextField(
                        value = state.email,
                        onValueChange = viewModel::onEmailChange,
                        label = "Email",
                        errorMessage = state.emailError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    )
                    FinDTextField(
                        value = state.phone,
                        onValueChange = viewModel::onPhoneChange,
                        label = "Số điện thoại",
                        errorMessage = state.phoneError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    )
                    FinDTextField(
                        value = state.dateOfBirth,
                        onValueChange = viewModel::onDateOfBirthChange,
                        label = "Ngày sinh (yyyy-MM-dd)",
                        placeholder = "1985-04-12",
                        errorMessage = state.dateOfBirthError,
                    )
                    FinDTextField(
                        value = state.nationalId,
                        onValueChange = viewModel::onNationalIdChange,
                        label = "Số CCCD",
                        errorMessage = state.nationalIdError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    FinDTextField(
                        value = state.address,
                        onValueChange = viewModel::onAddressChange,
                        label = "Địa chỉ thường trú",
                    )
                }

                EkycStatusSelector(
                    selected = state.ekycStatus,
                    onSelect = viewModel::onEkycStatusChange,
                )
            }

            FinDButton(
                text = if (state.isEditMode) "Cập nhật" else "Tạo khách hàng",
                isLoading = state.isSaving,
                onClick = viewModel::submit,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        state.feedback?.let { message ->
            FinDToastHost(
                toastData = ToastData(message = message, type = ToastType.ERROR),
                onDismiss = viewModel::consumeFeedback,
            )
        }

        state.createdCustomerCredentials?.let { credentials ->
            CustomerCredentialsDialog(
                credentials = credentials,
                onDismiss = onBack,
            )
        }
    }
}

@Composable
private fun CustomerCredentialsDialog(
    credentials: CustomerCreationResult,
    onDismiss: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val clipboard = LocalClipboardManager.current
    val loginDetails = buildString {
        appendLine("Tài khoản: ${credentials.customer.email}")
        appendLine("Mật khẩu tạm thời: ${credentials.oneTimePassword}")
        credentials.accountNumber?.let { append("Số tài khoản: $it") }
    }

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
                text = "Tạo khách hàng thành công",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = finD.text,
            )
            Text(
                text = "Thông tin đăng nhập khách hàng",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = finD.textMuted,
            )
            CredentialValue(label = "Tài khoản", value = credentials.customer.email)
            CredentialValue(label = "Mật khẩu tạm thời", value = credentials.oneTimePassword)
            credentials.accountNumber?.let { accountNumber ->
                CredentialValue(label = "Số tài khoản", value = accountNumber)
            }
            Text(
                text = "Hãy sao chép và gửi bảo mật cho khách hàng. Mật khẩu sẽ không hiển thị lại sau khi đóng popup.",
                style = MaterialTheme.typography.bodySmall,
                color = finD.textMuted,
            )
            FinDButton(
                text = "Sao chép thông tin đăng nhập",
                onClick = { clipboard.setText(AnnotatedString(loginDetails)) },
                modifier = Modifier.fillMaxWidth(),
            )
            FinDButton(
                text = "Đóng",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun CredentialValue(
    label: String,
    value: String,
) {
    val finD = LocalFinDColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = finD.textMuted,
        )
        Text(
            text = value,
            style = FinDNumericStyles.BodyNumber,
            color = finD.text,
        )
    }
}

@Composable
private fun FormHeader(
    isEditMode: Boolean,
    onBack: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NeoIconButton(
            icon = FinDIcons.ArrowLeft,
            contentDescription = "Quay lại",
            onClick = onBack,
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isEditMode) "Sửa khách hàng" else "Tạo khách hàng",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = finD.text,
            )
            Text(
                text = if (isEditMode) "Cập nhật hồ sơ định danh" else "Thêm hồ sơ khách hàng mới",
                style = MaterialTheme.typography.labelSmall,
                color = finD.textMuted,
            )
        }
        ModeBadge(isEditMode = isEditMode)
    }
}

@Composable
private fun ModeBadge(isEditMode: Boolean) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(FinDRadii.Badge))
                .background(if (isEditMode) finD.accentSky else finD.accentGreen)
                .border(FinDBrutal.BadgeBorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge))
                .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = if (isEditMode) "EDIT" else "NEW",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
    }
}

@Composable
private fun FormSectionLabel(text: String) {
    val finD = LocalFinDColors.current
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.Black,
        color = finD.textMuted,
    )
}

@Composable
private fun EkycStatusSelector(
    selected: EkycStatus,
    onSelect: (EkycStatus) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FormSectionLabel(text = "Trạng thái eKYC")
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            EkycStatus.entries.forEach { status ->
                EkycChip(
                    label = status.toLabel(),
                    selected = status == selected,
                    onClick = { onSelect(status) },
                )
            }
        }
    }
}

@Composable
private fun EkycChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(FinDRadii.Badge))
                .background(if (selected) finD.primary else finD.surface)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (selected) {
            Icon(
                imageVector = FinDIcons.Check,
                contentDescription = null,
                tint = finD.onPrimary,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            color = if (selected) finD.onPrimary else finD.text,
        )
    }
}

@Composable
private fun NeoIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(FinDRadii.Button))
                .background(finD.surface)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Button))
                .clickable(onClick = onClick)
                .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = finD.text,
            modifier = Modifier.size(22.dp),
        )
    }
}

private fun EkycStatus.toLabel(): String =
    when (this) {
        EkycStatus.UNVERIFIED -> "Chưa xác thực"
        EkycStatus.PENDING -> "Chờ duyệt"
        EkycStatus.VERIFIED -> "Đã xác thực"
    }
