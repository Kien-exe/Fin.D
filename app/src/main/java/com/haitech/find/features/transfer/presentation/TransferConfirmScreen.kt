package com.haitech.find.features.transfer.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDOfflineBanner
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.core.domain.Money
import com.haitech.find.core.security.BiometricAvailability
import com.haitech.find.core.security.BiometricUnlockManager
import com.haitech.find.features.transaction.presentation.depositwithdraw.OtpVerificationBottomSheet

/**
 * Màn Xác nhận giao dịch: tóm tắt nguồn/nhận/số tiền/nội dung,
 * nút "Xác nhận & Nhập OTP" → requestOtp → mở OtpVerificationBottomSheet.
 *
 * UI Neo-Brutalism — giữ nguyên luồng nghiệp vụ + signature.
 */
@Composable
fun TransferConfirmScreen(
    onNavigateToReceipt: () -> Unit,
    onBack: () -> Unit,
    onRequireFaceVerify: () -> Unit,
    viewModel: TransferViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val amount = Money(uiState.amountInput.toLongOrNull() ?: 0L)
    val finD = LocalFinDColors.current
    val context = LocalContext.current

    // Step-up auth: vân tay/khuôn mặt hoặc mã PIN thiết bị đã cài — bắt buộc
    // trước khi pipeline initiateTransfer → requestOtp được gọi.
    val onConfirmClick = {
        val activity = context as? FragmentActivity
        if (activity == null) {
            viewModel.proceedToOtp()
        } else {
            when (BiometricUnlockManager.checkAvailability(context)) {
                BiometricAvailability.Available ->
                    BiometricUnlockManager.authenticate(
                        activity = activity,
                        title = "Xác nhận giao dịch",
                        subtitle = "Vân tay/khuôn mặt hoặc mã PIN để nhận mã OTP",
                        onSuccess = viewModel::proceedToOtp,
                        onError = { viewModel.notifyAuthError("Xác thực không thành công: $it") },
                    )
                else -> viewModel.proceedToOtp()
            }
        }
    }

    // Thành công → điều hướng sang biên lai (VM đã set receipt)
    LaunchedEffect(uiState.receipt) {
        if (uiState.receipt != null) onNavigateToReceipt()
    }

    // GD >= 20tr chưa có faceVerifyToken → điều hướng sang màn quét mặt
    LaunchedEffect(uiState.requiresFaceVerification) {
        if (uiState.requiresFaceVerification) {
            viewModel.onFaceVerifyNavigationHandled()
            onRequireFaceVerify()
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            FinDOfflineBanner(isOffline = uiState.isOffline, onRetry = viewModel::retryLoadInitialData)

            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Xác nhận chuyển tiền",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = finD.text,
                )

                val source = uiState.selectedSourceAccount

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
                            )
                            .padding(16.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ConfirmRow("Từ", "${source?.type?.name.orEmpty()} • ${source?.accountNumber.orEmpty()}")
                        ConfirmRow("Đến", "${uiState.resolvedRecipientName.orEmpty()} • ${uiState.recipientAccountNumber}")
                        ConfirmRow("Ngân hàng", uiState.recipientBankShortName.ifBlank { "Fin.D" })
                        ConfirmDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "SỐ TIỀN",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = finD.textMuted,
                            )
                            Text(
                                text = amount.formatVnd(),
                                style = FinDNumericStyles.AmountMedium,
                                color = finD.successText,
                            )
                        }
                        if (uiState.note.isNotBlank()) {
                            ConfirmRow("Nội dung", uiState.note)
                        }
                    }
                }

                FinDButton(
                    text = "Xác nhận & Nhập OTP",
                    enabled = !uiState.isSubmitting && !uiState.isOffline,
                    isLoading = uiState.isSubmitting,
                    onClick = onConfirmClick,
                    modifier = Modifier.fillMaxWidth(),
                )
                FinDButton(
                    text = "Quay lại chỉnh sửa",
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth(),
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = finD.surface,
                            contentColor = finD.text,
                        ),
                )
            }
        }
    }

    FinDToastHost(
        toastData = uiState.toastMessage?.let { ToastData(message = it) },
        onDismiss = viewModel::clearToast,
    )

    // Sheet nhập PIN giao dịch — step-up trước khi requestOtp (cài đặt lần đầu
    // hoặc xác thực lại tuỳ transactionPinSet của user)
    if (uiState.showPinSheet) {
        TransactionPinBottomSheet(
            isSetup = uiState.pinSheetIsSetup,
            pinError = uiState.pinError,
            isSubmitting = uiState.isSubmitting,
            onSubmit = viewModel::onTransactionPinSubmit,
            onDismiss = viewModel::dismissPinSheet,
        )
    }

    // Sheet nhập OTP 6 số (2FA) — hiện khi requestOtp thành công
    if (uiState.showOtpSheet) {
        OtpVerificationBottomSheet(
            amountFormatted = amount.formatVnd(),
            otpError = uiState.otpError,
            devOtpCode = uiState.devOtpCode,
            feeInfoText =
                uiState.pendingInitiation?.let { init ->
                    "Phí giao dịch: ${Money(init.feeVnd).formatVnd()} • Tổng trừ: ${Money(init.totalDebitVnd).formatVnd()}"
                },
            isSubmitting = uiState.isSubmitting,
            onResendOtp = viewModel::resendOtp,
            onConfirmOtp = viewModel::confirmWithOtp,
            onDismiss = viewModel::dismissOtpSheet,
        )
    }
}

@Composable
private fun ConfirmRow(
    label: String,
    value: String,
) {
    val finD = LocalFinDColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = finD.textMuted,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = finD.text,
        )
    }
}

@Composable
private fun ConfirmDivider() {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(finD.border.copy(alpha = 0.2f)),
    )
}
