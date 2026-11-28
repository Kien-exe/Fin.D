package com.haitech.find.features.payment.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDOfflineBanner
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.component.ToastType
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.domain.Money
import com.haitech.find.features.payment.domain.contract.PaymentProvider
import com.haitech.find.features.payment.domain.contract.PaymentResultData
import com.haitech.find.features.transaction.presentation.depositwithdraw.OtpVerificationBottomSheet as OtpSheet

/**
 * Form nạp tiền qua cổng VNPay/Stripe: chọn TK → provider (hiển thị phí
 * JetBrains Mono tnum) → số tiền → 2FA OTP → màn kết quả.
 * UI không gọi SDK thanh toán trực tiếp — backend (Dev B) lo checkout session.
 */
@Composable
fun GatewayTopUpScreen(
    onPaymentFinished: (PaymentResultData) -> Unit,
    viewModel: GatewayTopUpViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val haptic = LocalHapticFeedback.current
    val quickAmounts = listOf(100_000L, 500_000L, 1_000_000L, 5_000_000L)

    LaunchedEffect(Unit) { viewModel.init() }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            FinDOfflineBanner(isOffline = uiState.isOffline, onRetry = viewModel::retryLoadAccounts)

            FinDStateHandler(
                state = uiState.accountsState,
                onRetry = viewModel::retryLoadAccounts,
                loadingContent = {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ShimmerBox(Modifier.fillMaxWidth().height(88.dp))
                        ShimmerBox(Modifier.fillMaxWidth().height(72.dp))
                        ShimmerBox(Modifier.fillMaxWidth().height(56.dp))
                    }
                },
                successContent = { accounts ->
                    val targetAccount = uiState.selectedAccount ?: accounts.first()
                    val amountVnd = uiState.amountInput.toLongOrNull() ?: 0L
                    val totalCharge = Money(amountVnd + uiState.selectedProvider.feeVnd)

                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text("Nạp tiền qua Cổng thanh toán", style = MaterialTheme.typography.headlineSmall)

                        // 1. Tài khoản nhận tiền
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Nạp vào tài khoản", style = MaterialTheme.typography.labelSmall)
                                Text(
                                    "${targetAccount.type.name} • ${targetAccount.accountNumber}",
                                    style = FinDNumericStyles.BodyNumber,
                                )
                                Text(
                                    "Số dư hiện tại: ${targetAccount.balance.formatVnd()}",
                                    style = FinDNumericStyles.MetaNumber,
                                )
                            }
                        }

                        // 2. Chọn cổng thanh toán VNPay / Stripe
                        Text("Chọn cổng thanh toán", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PaymentProvider.entries.forEach { provider ->
                                FilterChip(
                                    selected = uiState.selectedProvider == provider,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.onSelectProvider(provider)
                                    },
                                    label = { Text(provider.displayName) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        // 3. Nhập số tiền + Mệnh giá nhanh
                        FinDTextField(
                            value = uiState.amountInput,
                            onValueChange = viewModel::onAmountChange,
                            label = "Số tiền nạp (VND)",
                            errorMessage = uiState.amountError,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            quickAmounts.forEach { preset ->
                                AssistChip(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.onAmountChange(preset.toString())
                                    },
                                    label = {
                                        Text("${preset / 1000}k", style = FinDNumericStyles.MetaNumber)
                                    },
                                )
                            }
                        }

                        // 4. Bảng tóm tắt phí & tổng tiền
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Phí cổng ${uiState.selectedProvider.displayName}", style = MaterialTheme.typography.labelSmall)
                                    Text(
                                        Money(uiState.selectedProvider.feeVnd).formatVnd(),
                                        style = FinDNumericStyles.BodyNumber,
                                    )
                                }
                                HorizontalDivider()
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Tổng thanh toán", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        totalCharge.formatVnd(),
                                        style = FinDNumericStyles.AmountMedium,
                                        color = FinDEmeraldAccent,
                                    )
                                }
                            }
                        }

                        FinDButton(
                            text = "Thanh toán qua ${uiState.selectedProvider.displayName}",
                            enabled = !uiState.isOffline && amountVnd >= 20_000L,
                            isLoading = uiState.isSubmitting,
                            onClick = viewModel::initiateGatewayTopUp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                },
            )
        }

        uiState.toastMessage?.let { message ->
            FinDToastHost(
                toastData = ToastData(message = message, type = ToastType.ERROR),
                onDismiss = viewModel::clearToast,
            )
        }
    }

    if (uiState.showOtpSheet && uiState.activeSession != null) {
        OtpSheet(
            amountFormatted = uiState.activeSession!!.totalCharge.formatVnd(),
            otpError = uiState.otpError,
            devOtpCode = uiState.otpSession?.devOtpCode,
            isSubmitting = uiState.isSubmitting,
            onResendOtp = viewModel::resendOtp,
            onConfirmOtp = { otp -> viewModel.confirmGatewayTopUp(otp, onPaymentFinished) },
            onDismiss = viewModel::dismissOtpSheet,
        )
    }
}
