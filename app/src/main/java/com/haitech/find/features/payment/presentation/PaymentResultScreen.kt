package com.haitech.find.features.payment.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDWarning
import com.haitech.find.features.payment.domain.contract.PaymentResultData
import com.haitech.find.features.payment.domain.contract.PaymentStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Màn hình kết quả thanh toán — số tiền JetBrains Mono tnum, xóa sạch backstack. */
@Composable
fun PaymentResultScreen(
    result: PaymentResultData,
    onDoneToHome: () -> Unit,
    onRetryPayment: () -> Unit,
) {
    val timeText =
        remember(result.timestampMs) {
            SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("vi", "VN")).format(Date(result.timestampMs))
        }

    val (icon, tint, title) =
        when (result.status) {
            PaymentStatus.SUCCESS -> Triple(Icons.Default.CheckCircle, FinDEmeraldAccent, "Thanh toán thành công")
            PaymentStatus.PENDING -> Triple(Icons.Default.Schedule, FinDWarning, "Giao dịch đang xử lý")
            PaymentStatus.FAILED -> Triple(Icons.Default.Error, MaterialTheme.colorScheme.error, "Thanh toán thất bại")
        }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(16.dp))
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(68.dp),
            )
            Text(title, style = MaterialTheme.typography.headlineSmall)
            Text(result.amount.formatVnd(), style = FinDNumericStyles.HeroBalance, color = tint)

            result.failureReason?.takeIf { result.status == PaymentStatus.FAILED && it.isNotBlank() }?.let { reason ->
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ResultRow("Cổng thanh toán", result.provider.displayName, isNumeric = false)
                    ResultRow("Tài khoản nhận", result.targetAccountNumber, isNumeric = true)
                    ResultRow("Phí giao dịch", result.fee.formatVnd(), isNumeric = true)
                    HorizontalDivider()
                    ResultRow("Mã giao dịch", result.txId.take(16).uppercase(), isNumeric = true)
                    ResultRow("Thời gian", timeText, isNumeric = true)
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (result.status == PaymentStatus.FAILED) {
                FinDButton(text = "Thử lại thanh toán", onClick = onRetryPayment, modifier = Modifier.fillMaxWidth())
            }
            FinDButton(
                text = "Về trang chủ",
                onClick = onDoneToHome,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ResultRow(
    label: String,
    value: String,
    isNumeric: Boolean,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = if (isNumeric) FinDNumericStyles.BodyNumber else MaterialTheme.typography.bodyMedium)
    }
}
