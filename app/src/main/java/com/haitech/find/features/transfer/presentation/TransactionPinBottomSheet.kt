package com.haitech.find.features.transfer.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.SixDigitOtpInput

private const val PIN_LENGTH = 6

/**
 * Bottom Sheet nhập mã PIN giao dịch 6 số — step-up auth trước khi nhận OTP.
 * - [isSetup] = false: chế độ xác thực (user đã cài PIN trong Hồ sơ).
 * - [isSetup] = true: chế độ cài đặt lần đầu — nhập PIN + nhập lại để xác nhận.
 * PIN không bao giờ hiển thị lại sau khi gửi; server chỉ lưu hash.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionPinBottomSheet(
    isSetup: Boolean,
    pinError: String?,
    isSubmitting: Boolean,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    // Server báo sai PIN → xóa ô nhập để user gõ lại (shake effect trong SixDigitOtpInput)
    LaunchedEffect(pinError) {
        if (pinError != null) {
            pin = ""
            confirmPin = ""
            localError = null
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
            Text(
                text = if (isSetup) "Cài đặt mã PIN giao dịch" else "Nhập mã PIN giao dịch",
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text =
                    if (isSetup) {
                        "Đây là lần đầu bạn chuyển tiền. Tạo mã PIN 6 số để xác thực các giao dịch sau này."
                    } else {
                        "Nhập mã PIN 6 số bạn đã cài trong Hồ sơ để nhận mã OTP."
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SixDigitOtpInput(
                otpValue = pin,
                onOtpChange = { input ->
                    pin = input
                    localError = null
                },
                errorMessage = pinError ?: localError,
                enabled = !isSubmitting,
            )

            if (isSetup) {
                Text(
                    text = "Nhập lại mã PIN",
                    style = MaterialTheme.typography.labelMedium,
                )
                SixDigitOtpInput(
                    otpValue = confirmPin,
                    onOtpChange = { input ->
                        confirmPin = input
                        localError = null
                    },
                    enabled = !isSubmitting,
                )
            }

            val canSubmit =
                pin.length == PIN_LENGTH &&
                    (!isSetup || confirmPin.length == PIN_LENGTH) &&
                    !isSubmitting

            FinDButton(
                text = if (isSetup) "Cài đặt & Tiếp tục" else "Xác nhận",
                enabled = canSubmit,
                isLoading = isSubmitting,
                onClick = {
                    if (isSetup && confirmPin != pin) {
                        localError = "Mã PIN nhập lại không khớp"
                        return@FinDButton
                    }
                    onSubmit(pin)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
