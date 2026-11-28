package com.haitech.find.features.officer.presentation

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.component.ToastType
import com.haitech.find.core.designsystem.theme.EmeraldPrimary
import com.haitech.find.features.auth.domain.contract.EkycStatus

/**
 * OfficerCustomerFormScreen — màn hình Tạo mới / Sửa thông tin khách hàng.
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
    val state by viewModel.state.collectAsState()

    LaunchedEffect(customerId) {
        viewModel.start(customerId)
    }

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) {
            onBack()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Quay lại",
                    )
                }
                Text(
                    text = if (state.isEditMode) "Sửa khách hàng" else "Tạo khách hàng",
                    style = MaterialTheme.typography.titleLarge,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            FinDTextField(
                value = state.fullName,
                onValueChange = viewModel::onFullNameChange,
                label = "Họ và tên",
                errorMessage = state.fullNameError,
            )
            Spacer(modifier = Modifier.height(12.dp))

            FinDTextField(
                value = state.email,
                onValueChange = viewModel::onEmailChange,
                label = "Email",
                errorMessage = state.emailError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            )
            Spacer(modifier = Modifier.height(12.dp))

            FinDTextField(
                value = state.phone,
                onValueChange = viewModel::onPhoneChange,
                label = "Số điện thoại",
                errorMessage = state.phoneError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Trạng thái eKYC",
                style = MaterialTheme.typography.labelSmall,
            )
            Spacer(modifier = Modifier.height(8.dp))

            EkycSelector(
                selected = state.ekycStatus,
                onSelect = viewModel::onEkycStatusChange,
            )

            Spacer(modifier = Modifier.weight(1f))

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
    }
}

@Composable
private fun EkycSelector(
    selected: EkycStatus,
    onSelect: (EkycStatus) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        EkycStatus.entries.forEach { status ->
            FilterChip(
                selected = status == selected,
                onClick = { onSelect(status) },
                label = { Text(status.toLabel()) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = EmeraldPrimary,
                        selectedLabelColor = Color.White,
                    ),
            )
        }
    }
}

private fun EkycStatus.toLabel(): String =
    when (this) {
        EkycStatus.UNVERIFIED -> "Chưa xác thực"
        EkycStatus.PENDING -> "Chờ duyệt"
        EkycStatus.VERIFIED -> "Đã xác thực"
    }
