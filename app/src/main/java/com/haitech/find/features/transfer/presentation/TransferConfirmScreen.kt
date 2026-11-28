package com.haitech.find.features.transfer.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.domain.Money

/**
 * Màn Xác nhận giao dịch: tóm tắt nguồn/nhận/số tiền/nội dung,
 * nút "Xác nhận & Nhập OTP" → requestOtp → mở OtpVerificationBottomSheet.
 */
@Composable
fun TransferConfirmScreen(
    onNavigateToReceipt: () -> Unit,
    onBack: () -> Unit,
    viewModel: TransferViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    // Thành công → điều hướng sang biên lai (VM đã set receipt)
    androidx.compose.runtime.LaunchedEffect(uiState.receipt) {
        if (uiState.receipt != null) onNavigateToReceipt()
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Xác nhận chuyển tiền", style = MaterialTheme.typography.headlineSmall)

        val source = uiState.selectedSourceAccount
        val amount = Money(uiState.amountInput.toLongOrNull() ?: 0L)

        androidx.compose.material3.Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ConfirmRow("Từ", "${source?.type?.name.orEmpty()} • ${source?.accountNumber.orEmpty()}")
                ConfirmRow("Đến", "${uiState.resolvedRecipientName.orEmpty()} • ${uiState.recipientAccountNumber}")
                ConfirmRow("Ngân hàng", uiState.recipientBankShortName.ifBlank { "Fin.D" })
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Số tiền", style = MaterialTheme.typography.labelSmall)
                    Text(
                        text = amount.formatVnd(),
                        style = FinDNumericStyles.AmountMedium,
                        color = FinDEmeraldAccent,
                    )
                }
                if (uiState.note.isNotBlank()) {
                    ConfirmRow("Nội dung", uiState.note)
                }
            }
        }

        Text(
            text = "Giao dịch sẽ được xác thực bằng mã OTP 6 số (2FA).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FinDButton(
            text = "Xác nhận & Nhập OTP",
            enabled = !uiState.isSubmitting && !uiState.isOffline,
            isLoading = uiState.isSubmitting,
            onClick = viewModel::proceedToOtp,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = onBack,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            Text("Quay lại chỉnh sửa")
        }
    }

    FinDToastHost(
        toastData = uiState.toastMessage?.let { ToastData(message = it) },
        onDismiss = viewModel::clearToast,
    )
}

@Composable
private fun ConfirmRow(
    label: String,
    value: String,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}
