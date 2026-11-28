package com.haitech.find.features.transaction.presentation.depositwithdraw

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.domain.Money
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val QUICK_AMOUNTS = listOf(100_000L, 500_000L, 1_000_000L, 5_000_000L)
private const val SUCCESS_TOAST_MS = 3_000L

/**
 * Form Nạp/Rút tiền: quick-amount chips, validate số dư, chống double-tap,
 * điều phối 2FA OTP qua [OtpVerificationBottomSheet].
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

    var showOtpSheet by remember { mutableStateOf(false) }
    LaunchedEffect(step) { showOtpSheet = step == DepositWithdrawStep.OTP }

    // Thành công → hiện Toast 3s rồi tự quay lại màn chi tiết (số dư đã realtime)
    LaunchedEffect(isSuccess) {
        if (isSuccess) {
            delay(SUCCESS_TOAST_MS)
            onBack()
        }
    }

    FinDStateHandler(
        state = uiState,
        onRetry = { viewModel.loadAccount(accountId, isDeposit) },
        loadingContent = {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShimmerBox(Modifier.fillMaxWidth().height(150.dp))
                ShimmerBox(Modifier.fillMaxWidth().height(200.dp))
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
                )
                Text(
                    text = "${account.accountNumber} — Số dư: ${account.balance.formatVnd()}",
                    style = FinDNumericStyles.BodyNumber,
                )

                if (isSuccess) {
                    Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Giao dịch thành công!",
                                style = MaterialTheme.typography.titleMedium,
                                color = FinDEmeraldAccent,
                            )
                            Text(
                                text = "${Money(amountInput.toLongOrNull() ?: 0L).formatVnd()}",
                                style = FinDNumericStyles.HeadingNumber,
                            )
                        }
                    }
                }

                Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Quick amount chips
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QUICK_AMOUNTS.take(2).forEach { amount ->
                                QuickAmountChip(
                                    label = Money(amount).formatVnd(withSymbol = false),
                                    onClick = { viewModel.onAmountChange(amount.toString()) },
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            QUICK_AMOUNTS.drop(2).forEach { amount ->
                                QuickAmountChip(
                                    label = Money(amount).formatVnd(withSymbol = false),
                                    onClick = { viewModel.onAmountChange(amount.toString()) },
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

                        Button(
                            onClick = viewModel::proceedToOtp,
                            enabled = amountInput.isNotEmpty() && !isSubmitting && !isSuccess,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                        ) {
                            Text(if (isDeposit) "Tiếp tục — Nạp tiền" else "Tiếp tục — Rút tiền")
                        }
                        if (isSuccess) {
                            Button(
                                onClick = {
                                    viewModel.resetForm()
                                    onBack()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) { Text("Quay lại") }
                        }
                    }
                }
            }
        },
    )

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
private fun QuickAmountChip(
    label: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = false,
        onClick = onClick,
        label = { Text(label, style = FinDNumericStyles.BodyNumber) },
    )
}
