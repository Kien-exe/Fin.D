package com.haitech.find.features.utilities.presentation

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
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
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.core.domain.Money
import com.haitech.find.features.transaction.presentation.depositwithdraw.OtpVerificationBottomSheet
import com.haitech.find.features.utilities.domain.contract.BillInquiryResult
import com.haitech.find.features.utilities.domain.contract.MobileCarrier
import com.haitech.find.features.utilities.domain.contract.UtilityCategory

private val TOP_UP_PRESETS = listOf(50_000L, 100_000L, 200_000L, 500_000L)
private const val SEATS_PER_ROW = 6

/**
 * Màn thanh toán tiện ích Neo-Brutalism: chọn nguồn tiền → nhập mã KH/SĐT →
 * (mệnh giá preset | tra cứu hóa đơn | chọn ghế vé phim) → CTA xác nhận OTP.
 * Giữ nguyên toàn bộ luồng nghiệp vụ trong [UtilityPaymentViewModel].
 */
@Composable
fun UtilityPaymentScreen(
    category: UtilityCategory,
    onPaymentSuccess: () -> Unit,
    viewModel: UtilityPaymentViewModel = hiltViewModel(),
) {
    LaunchedEffect(category) {
        viewModel.init()
        viewModel.initCategory(category)
    }
    val uiState by viewModel.uiState.collectAsState()
    val finD = LocalFinDColors.current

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
                        ShimmerBox(Modifier.fillMaxWidth().height(96.dp))
                        ShimmerBox(Modifier.fillMaxWidth().height(56.dp))
                        ShimmerBox(Modifier.fillMaxWidth().height(120.dp))
                    }
                },
                successContent = { accounts ->
                    val source = uiState.selectedSourceAccount ?: accounts.first()
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = category.displayTitle(),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = finD.text,
                            )
                            Text(
                                text = "Thanh toán hóa đơn & dịch vụ liên kết",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = finD.textMuted,
                            )
                        }

                        SourceAccountCard(
                            typeName = source.type.name,
                            accountNumber = source.accountNumber,
                            balanceFormatted = source.balance.formatVnd(),
                        )

                        FinDTextField(
                            value = uiState.customerCode,
                            onValueChange = viewModel::onCustomerCodeChange,
                            label = category.inputLabel,
                            errorMessage = uiState.codeError,
                        )

                        if (category == UtilityCategory.MOBILE_TOPUP) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeading("Chọn nhà mạng")
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MobileCarrier.entries.forEach { carrier ->
                                        NeoSelectChip(
                                            label = carrier.displayName,
                                            selected = uiState.selectedCarrier == carrier,
                                            onClick = { viewModel.onSelectCarrier(carrier) },
                                        )
                                    }
                                }
                            }
                        }

                        if (category.isPresetAmount) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeading("Chọn mệnh giá / Gói thanh toán")
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TOP_UP_PRESETS.forEach { preset ->
                                        NeoSelectChip(
                                            label = "${preset / 1000}K",
                                            selected = uiState.selectedAmountVnd == preset,
                                            onClick = { viewModel.onSelectPresetAmount(preset) },
                                        )
                                    }
                                }
                            }
                        } else {
                            FinDButton(
                                text = "Tra cứu hóa đơn",
                                onClick = viewModel::inquireBill,
                                enabled = uiState.customerCode.trim().length >= 6 && !uiState.isInquiring,
                                modifier = Modifier.fillMaxWidth(),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = finD.surface,
                                        contentColor = finD.text,
                                    ),
                            )

                            if (uiState.isInquiring) {
                                ShimmerBox(Modifier.fillMaxWidth().height(120.dp))
                            } else {
                                uiState.billInquiry?.let { bill ->
                                    BillInquiryCard(bill = bill)

                                    if (category == UtilityCategory.MOVIE_TICKET && bill.availableSeats.isNotEmpty()) {
                                        SeatPicker(
                                            bill = bill,
                                            selectedSeats = uiState.selectedSeats,
                                            totalFormatted = Money(uiState.payableAmountVnd).formatVnd(),
                                            onToggleSeat = viewModel::onToggleSeat,
                                        )
                                    }
                                }
                            }
                        }

                        uiState.balanceError?.let { message ->
                            Text(
                                text = message,
                                color = finD.error,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        FinDButton(
                            text = "Xác nhận & Nhận mã OTP",
                            enabled = !uiState.isOffline && uiState.canProceedToOtp,
                            isLoading = uiState.isSubmitting,
                            onClick = viewModel::initiateUtilityOtp,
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

    if (uiState.showOtpSheet) {
        OtpVerificationBottomSheet(
            amountFormatted = Money(uiState.payableAmountVnd).formatVnd(),
            otpError = uiState.otpError,
            devOtpCode = uiState.otpSession?.devOtpCode,
            isSubmitting = uiState.isSubmitting,
            onResendOtp = viewModel::resendUtilityOtp,
            onConfirmOtp = { otp -> viewModel.confirmUtilityPayment(otp) { onPaymentSuccess() } },
            // Receipt đọc lastReceipt từ ViewModel sau khi navigate sang UTILITY_RECEIPT
            onDismiss = viewModel::dismissOtpSheet,
        )
    }
}

@Composable
private fun SectionHeading(text: String) {
    val finD = LocalFinDColors.current
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Black,
        color = finD.text,
    )
}

@Composable
private fun SourceAccountCard(
    typeName: String,
    accountNumber: String,
    balanceFormatted: String,
) {
    val finD = LocalFinDColors.current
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
                .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "Thanh toán từ tài khoản",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = finD.textMuted,
        )
        Text(
            text = "$typeName • $accountNumber",
            style = FinDNumericStyles.BodyNumber,
            color = finD.text,
        )
        Text(
            text = "Khả dụng: $balanceFormatted",
            style = FinDNumericStyles.AmountMedium,
            color = finD.successText,
        )
    }
}

@Composable
private fun BillInquiryCard(bill: BillInquiryResult) {
    val finD = LocalFinDColors.current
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
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = bill.providerName,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
        Text(
            text = "Khách hàng: ${bill.customerName}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = finD.textMuted,
        )
        Text(
            text = "Kỳ thanh toán: ${bill.billingPeriod}",
            style = FinDNumericStyles.MetaNumber,
            color = finD.text,
        )
        NeoDivider()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "Số tiền cần trả",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = finD.text,
            )
            Text(
                text = bill.amount.formatVnd(),
                style = FinDNumericStyles.HeadingNumber,
                color = finD.successText,
            )
        }
    }
}

/** Chọn ghế vé phim — mỗi ghế là 1 chip đạt touch target >= 48.dp. */
@Composable
private fun SeatPicker(
    bill: BillInquiryResult,
    selectedSeats: Set<String>,
    totalFormatted: String,
    onToggleSeat: (String) -> Unit,
) {
    val finD = LocalFinDColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeading("Chọn ghế (${selectedSeats.size} ghế)")
        bill.availableSeats.chunked(SEATS_PER_ROW).forEach { rowSeats ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowSeats.forEach { seat ->
                    NeoSelectChip(
                        label = seat,
                        selected = seat in selectedSeats,
                        onClick = { onToggleSeat(seat) },
                    )
                }
            }
        }
        if (selectedSeats.isNotEmpty()) {
            Text(
                text = "Tổng: $totalFormatted",
                style = FinDNumericStyles.AmountMedium,
                color = finD.successText,
            )
        }
    }
}

@Composable
private fun NeoSelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val shape = RoundedCornerShape(FinDRadii.Button)
    Box(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(if (selected) finD.primary else finD.surface)
                .border(FinDBrutal.BorderWidth, finD.border, shape)
                .clickable { onClick() }
                .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = FinDNumericStyles.BodyNumber,
            fontWeight = FontWeight.Bold,
            color = if (selected) finD.onPrimary else finD.text,
        )
    }
}

@Composable
private fun NeoDivider() {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(finD.border.copy(alpha = 0.2f)),
    )
}
