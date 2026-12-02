package com.haitech.find.features.transaction.presentation.depositwithdraw

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ShimmerAccountCard
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.core.domain.Money
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val QUICK_AMOUNTS = listOf(100_000L, 500_000L, 1_000_000L, 5_000_000L)
private const val SUCCESS_TOAST_MS = 3_000L

/**
 * Form Nạp/Rút tiền: quick-amount chips, validate số dư, chống double-tap,
 * điều phối 2FA OTP qua [OtpVerificationBottomSheet].
 *
 * UI Neo-Brutalism (nền dot-field, card bóng cứng, số JetBrains Mono). Toàn bộ luồng nghiệp vụ
 * (ViewModel/State) và signature được giữ nguyên.
 */
@Composable
fun DepositWithdrawScreen(
    accountId: String,
    isDeposit: Boolean,
    onBack: () -> Unit,
    viewModel: DepositWithdrawViewModel = hiltViewModel(),
) {
    LaunchedEffect(accountId, isDeposit) { viewModel.loadAccount(accountId, isDeposit) }

    val uiState by viewModel.uiState.collectAsState()
    val step by viewModel.step.collectAsState()
    val amountInput by viewModel.amountInput.collectAsState()
    val amountError by viewModel.amountError.collectAsState()
    val otpError by viewModel.otpError.collectAsState()
    val isSubmitting by viewModel.isSubmitting.collectAsState()
    val isSuccess by viewModel.isSuccess.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val devOtpCode by viewModel.devOtpCode.collectAsState()

    val finD = LocalFinDColors.current
    var showOtpSheet by remember { mutableStateOf(false) }
    LaunchedEffect(step) { showOtpSheet = step == DepositWithdrawStep.OTP }

    // Thành công → hiện Toast 3s rồi tự quay lại màn chi tiết (số dư đã realtime)
    LaunchedEffect(isSuccess) {
        if (isSuccess) {
            delay(SUCCESS_TOAST_MS)
            onBack()
        }
    }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        FinDStateHandler(
            state = uiState,
            onRetry = { viewModel.loadAccount(accountId, isDeposit) },
            loadingContent = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ShimmerAccountCard()
                    ShimmerBox(Modifier.fillMaxWidth().height(240.dp))
                }
            },
            successContent = { account ->
                val shakeOffset = remember { Animatable(0f) }
                val haptic = LocalHapticFeedback.current

                LaunchedEffect(amountError) {
                    if (amountError != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        listOf(-12f, 12f, -8f, 8f, 0f).forEach { target ->
                            shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 30))
                        }
                    }
                }

                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = if (isDeposit) "Nạp tiền vào tài khoản" else "Rút tiền từ tài khoản",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = finD.text,
                    )

                    SourceAccountCard(
                        accountNumber = account.accountNumber,
                        balanceVnd = account.balance.amountVnd,
                    )

                    if (isSuccess) {
                        SuccessCard(amountVnd = amountInput.toLongOrNull() ?: 0L)
                    }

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
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                text = "CHỌN NHANH",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Black,
                                color = finD.textMuted,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                QUICK_AMOUNTS.take(2).forEach { amount ->
                                    QuickAmountChip(
                                        label = Money(amount).formatVnd(withSymbol = false),
                                        onClick = { viewModel.onAmountChange(amount.toString()) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                QUICK_AMOUNTS.drop(2).forEach { amount ->
                                    QuickAmountChip(
                                        label = Money(amount).formatVnd(withSymbol = false),
                                        onClick = { viewModel.onAmountChange(amount.toString()) },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }

                            FinDTextField(
                                value = amountInput,
                                onValueChange = viewModel::onAmountChange,
                                label = "Số tiền (VND)",
                                errorMessage = amountError,
                                placeholder = "0",
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )

                            FinDButton(
                                text = if (isDeposit) "Tiếp tục — Nạp tiền" else "Tiếp tục — Rút tiền",
                                onClick = viewModel::proceedToOtp,
                                enabled = amountInput.isNotEmpty() && !isSubmitting && !isSuccess,
                                isLoading = isSubmitting,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            if (isSuccess) {
                                FinDButton(
                                    text = "Quay lại",
                                    onClick = {
                                        viewModel.resetForm()
                                        onBack()
                                    },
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
                }
            },
        )
    }

    // Toast overlay (thành công / lỗi không thuộc OTP)
    FinDToastHost(
        toastData = toastMessage?.let { ToastData(message = it) },
        onDismiss = viewModel::clearToast,
    )

    if (showOtpSheet) {
        val formatted = Money(amountInput.toLongOrNull() ?: 0L).formatVnd()
        OtpVerificationBottomSheet(
            amountFormatted = formatted,
            otpError = otpError,
            isSubmitting = isSubmitting,
            // devOtpCode chỉ khác null khi chạy Emulator — debug không cần SMS thật
            devOtpCode = devOtpCode,
            onResendOtp = viewModel::onResendOtp,
            onConfirmOtp = viewModel::confirmTransaction,
            onDismiss = {
                showOtpSheet = false
                viewModel.dismissOtp()
            },
        )
    }
}

@Composable
private fun SourceAccountCard(
    accountNumber: String,
    balanceVnd: Long,
) {
    val finD = LocalFinDColors.current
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier =
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(FinDRadii.IconBox))
                        .background(finD.accentBlue),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FinDIcons.CreditCard,
                    contentDescription = null,
                    tint = finD.text,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column(modifier = Modifier.padding(start = 12.dp)) {
                Text(
                    text = "Tài khoản nguồn",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = finD.textMuted,
                )
                Text(
                    text = accountNumber,
                    style = FinDNumericStyles.BodyNumber,
                    fontWeight = FontWeight.Bold,
                    color = finD.text,
                )
                Text(
                    text = "Số dư: ${Money(balanceVnd).formatVnd()}",
                    style = FinDNumericStyles.MetaNumber,
                    color = finD.successText,
                )
            }
        }
    }
}

@Composable
private fun SuccessCard(amountVnd: Long) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.accentMint,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = FinDIcons.CheckCircle,
                    contentDescription = null,
                    tint = finD.successText,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Giao dịch thành công!",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = finD.text,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                text = Money(amountVnd).formatVnd(),
                style = FinDNumericStyles.HeadingNumber,
                color = finD.text,
                modifier = Modifier.padding(top = 6.dp),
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
    Box(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(FinDRadii.Button))
                .background(finD.surfaceAlt)
                .clickable { onClick() }
                .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = FinDNumericStyles.BodyNumber,
            fontWeight = FontWeight.Bold,
            color = finD.text,
        )
    }
}
