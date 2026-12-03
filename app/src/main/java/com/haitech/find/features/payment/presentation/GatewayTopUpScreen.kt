package com.haitech.find.features.payment.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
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
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.core.domain.Money
import com.haitech.find.features.payment.domain.contract.PaymentProvider
import com.haitech.find.features.payment.domain.contract.PaymentResultData
import com.haitech.find.features.transaction.presentation.depositwithdraw.OtpVerificationBottomSheet

private val GATEWAY_QUICK_AMOUNTS =
    listOf(
        100_000L to "100K",
        500_000L to "500K",
        1_000_000L to "1TR",
        5_000_000L to "5TR",
    )

/**
 * Form nạp tiền qua cổng VNPay/Stripe: chọn TK → provider (hiển thị phí
 * JetBrains Mono tnum) → số tiền → tạo checkout session → chờ webhook/IPN
 * cập nhật realtime → màn kết quả. UI không gọi SDK thanh toán trực tiếp.
 *
 * UI Neo-Brutalism — giữ nguyên luồng nghiệp vụ + signature.
 */
@Composable
fun GatewayTopUpScreen(
    onPaymentFinished: (PaymentResultData) -> Unit,
    viewModel: GatewayTopUpViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val haptic = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    val finD = LocalFinDColors.current

    LaunchedEffect(Unit) { viewModel.init() }

    // Webhook/IPN (hoặc emulator simulator) cập nhật session → sang màn kết quả
    LaunchedEffect(uiState.paymentResult) {
        uiState.paymentResult?.let(onPaymentFinished)
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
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
                        Text(
                            text = "Nạp tiền qua Cổng thanh toán",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = finD.text,
                        )

                        // 1. Tài khoản nhận tiền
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
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "NẠP VÀO TÀI KHOẢN",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black,
                                    color = finD.textMuted,
                                )
                                Text(
                                    text = "${targetAccount.type.name} • ${targetAccount.accountNumber}",
                                    style = FinDNumericStyles.BodyNumber,
                                    fontWeight = FontWeight.Bold,
                                    color = finD.text,
                                )
                                Text(
                                    text = "Số dư hiện tại: ${targetAccount.balance.formatVnd()}",
                                    style = FinDNumericStyles.MetaNumber,
                                    color = finD.successText,
                                )
                            }
                        }

                        // 2. Chọn cổng thanh toán VNPay / Stripe
                        Text(
                            text = "CHỌN CỔNG THANH TOÁN",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Black,
                            color = finD.textMuted,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PaymentProvider.entries.forEach { provider ->
                                ProviderOptionCard(
                                    provider = provider,
                                    selected = uiState.selectedProvider == provider,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.onSelectProvider(provider)
                                    },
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
                            GATEWAY_QUICK_AMOUNTS.forEach { (preset, label) ->
                                QuickAmountChip(
                                    label = label,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        viewModel.onAmountChange(preset.toString())
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        // 4. Bảng tóm tắt phí & tổng tiền
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .neoBrutalistSurface(
                                        backgroundColor = finD.surfaceAlt,
                                        borderColor = finD.border,
                                        shadowColor = Color.Transparent,
                                        cornerRadius = FinDRadii.CardSmall,
                                        borderWidth = FinDBrutal.BorderWidth,
                                        shadowOffset = 0.dp,
                                    )
                                    .padding(14.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "Phí cổng ${uiState.selectedProvider.displayName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = finD.textMuted,
                                    )
                                    Text(
                                        text = Money(uiState.selectedProvider.feeVnd).formatVnd(),
                                        style = FinDNumericStyles.BodyNumber,
                                        color = finD.text,
                                    )
                                }
                                FeeDivider()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Tổng thanh toán",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = finD.text,
                                    )
                                    Text(
                                        text = totalCharge.formatVnd(),
                                        style = FinDNumericStyles.AmountMedium,
                                        color = finD.successText,
                                    )
                                }
                            }
                        }

                        if (uiState.isWaitingGateway) {
                            WaitingGatewayCard(
                                sessionId = uiState.activeSession?.sessionId.orEmpty(),
                                checkoutUrl =
                                    uiState.activeSession
                                        ?.checkoutUrlOrClientSecret
                                        ?.takeIf { it.startsWith("https://") },
                                onOpenCheckout = { uriHandler.openUri(it) },
                                onCancel = viewModel::cancelWaiting,
                            )
                        } else {
                            FinDButton(
                                text = "Thanh toán qua ${uiState.selectedProvider.displayName}",
                                enabled = !uiState.isOffline && amountVnd >= 20_000L,
                                isLoading = uiState.isSubmitting,
                                onClick = viewModel::initiateGatewayTopUp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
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

    // Sheet OTP 6 số (2FA) — server verify trong createPaymentTopUp
    if (uiState.showOtpSheet) {
        OtpVerificationBottomSheet(
            amountFormatted = Money(uiState.amountInput.toLongOrNull() ?: 0L).formatVnd(),
            otpError = uiState.otpError,
            devOtpCode = uiState.devOtpCode,
            isSubmitting = uiState.isSubmitting,
            onResendOtp = viewModel::resendTopUpOtp,
            onConfirmOtp = viewModel::confirmTopUpWithOtp,
            onDismiss = viewModel::dismissOtpSheet,
        )
    }
}

@Composable
private fun ProviderOptionCard(
    provider: PaymentProvider,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val shape = RoundedCornerShape(FinDRadii.CardSmall)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = if (selected) finD.accentBlue else finD.surface,
                    borderColor = if (selected) finD.primary else finD.border,
                    shadowColor = if (selected) finD.shadow else Color.Transparent,
                    cornerRadius = FinDRadii.CardSmall,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = if (selected) FinDBrutal.ShadowOffsetSmall else 0.dp,
                )
                .clip(shape)
                .clickable { onClick() }
                .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = provider.displayName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = finD.text,
                )
                Text(
                    text = "Phí: ${Money(provider.feeVnd).formatVnd()}",
                    style = FinDNumericStyles.MetaNumber,
                    color = finD.textMuted,
                )
            }
            Box(
                modifier =
                    Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(FinDRadii.Badge))
                        .background(if (selected) finD.primary else finD.surfaceAlt)
                        .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge)),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = FinDIcons.Check,
                        contentDescription = null,
                        tint = finD.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun WaitingGatewayCard(
    sessionId: String,
    checkoutUrl: String?,
    onOpenCheckout: (String) -> Unit,
    onCancel: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.accentBlue,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = FinDIcons.Clock,
                    contentDescription = null,
                    tint = finD.text,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Đang chờ xác nhận thanh toán...",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = finD.text,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                text = "Phiên ${sessionId.take(10)}… — số dư sẽ cập nhật ngay khi cổng xác nhận.",
                style = FinDNumericStyles.MetaNumber,
                color = finD.text,
            )
            // VNPay/Stripe thật trả URL https → mở trình duyệt thanh toán.
            // emulator:// / sandbox:// / client_secret Stripe → bỏ qua (ViewModel tự giả lập callback).
            checkoutUrl?.let { url ->
                FinDButton(
                    text = "Mở trang thanh toán",
                    onClick = { onOpenCheckout(url) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            FinDButton(
                text = "Huỷ chờ",
                onClick = onCancel,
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

@Composable
private fun QuickAmountChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    val shape = RoundedCornerShape(FinDRadii.Button)
    Box(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(finD.surface)
                .border(FinDBrutal.BorderWidth, finD.border, shape)
                .clickable { onClick() }
                .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = FinDNumericStyles.BodyNumber,
            fontWeight = FontWeight.ExtraBold,
            color = finD.text,
        )
    }
}

@Composable
private fun FeeDivider() {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(finD.border.copy(alpha = 0.2f)),
    )
}
