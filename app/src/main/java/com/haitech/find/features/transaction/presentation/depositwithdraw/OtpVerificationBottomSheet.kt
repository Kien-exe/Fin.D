package com.haitech.find.features.transaction.presentation.depositwithdraw

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.SixDigitOtpInput
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import kotlinx.coroutines.delay

private const val OTP_RESEND_SECONDS = 60
private const val OTP_CODE_LENGTH = 6

/**
 * Bottom Sheet 2FA OTP: countdown 60s (JetBrains Mono tnum), khóa chống spam
 * nút "Gửi lại mã", FinDTextField tự shake 150ms khi sai OTP.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtpVerificationBottomSheet(
    amountFormatted: String,
    otpError: String?,
    isSubmitting: Boolean,
    onResendOtp: () -> Unit,
    onConfirmOtp: (String) -> Unit,
    onDismiss: () -> Unit,
    devOtpCode: String? = null,
    feeInfoText: String? = null,
) {
    var otpCode by remember { mutableStateOf("") }
    var remainingSeconds by remember { mutableIntStateOf(OTP_RESEND_SECONDS) }

    LaunchedEffect(remainingSeconds) {
        if (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!isSubmitting) onDismiss() }) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Xác thực giao dịch (2FA OTP)", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Số tiền giao dịch: $amountFormatted",
                style = FinDNumericStyles.AmountMedium,
            )
            if (feeInfoText != null) {
                Text(
                    text = feeInfoText,
                    style = FinDNumericStyles.MetaNumber,
                )
            }

            // Mã OTP debug — CHỈ hiển thị khi chạy Firebase Emulator (không có SMS thật)
            if (devOtpCode != null) {
                Text(
                    text = "[Emulator] Mã OTP: $devOtpCode",
                    style = FinDNumericStyles.MetaNumber,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }

            SixDigitOtpInput(
                otpValue = otpCode,
                onOtpChange = { input ->
                    if (input.length <= OTP_CODE_LENGTH && input.all { it.isDigit() }) otpCode = input
                },
                errorMessage = otpError,
                enabled = remainingSeconds > 0 && !isSubmitting,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        if (remainingSeconds > 0) {
                            "Mã hết hạn sau: ${remainingSeconds}s"
                        } else {
                            "Mã OTP đã hết hạn"
                        },
                    style = FinDNumericStyles.MetaNumber,
                    color =
                        if (remainingSeconds == 0) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                )
                TextButton(
                    enabled = remainingSeconds == 0 && !isSubmitting,
                    onClick = {
                        remainingSeconds = OTP_RESEND_SECONDS
                        onResendOtp()
                    },
                ) {
                    Text("Gửi lại mã")
                }
            }

            FinDButton(
                text = "Xác nhận giao dịch",
                enabled = otpCode.length == OTP_CODE_LENGTH && remainingSeconds > 0,
                isLoading = isSubmitting,
                onClick = { onConfirmOtp(otpCode) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
