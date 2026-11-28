package com.haitech.find.features.transfer.presentation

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
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.domain.Money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Biên lai giao dịch chuẩn FinTech — mã GD, thời gian, số tiền tnum. */
data class TransferReceiptData(
    val txId: String,
    val amount: Money,
    val recipientName: String,
    val recipientAccountNumber: String,
    val bankShortName: String,
    val note: String,
    val timestampMs: Long,
)

@Composable
fun TransferReceiptScreen(
    receipt: TransferReceiptData,
    onDone: () -> Unit,
    onNewTransfer: () -> Unit,
) {
    val timeText =
        remember(receipt.timestampMs) {
            SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("vi", "VN")).format(Date(receipt.timestampMs))
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(16.dp))
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Thành công",
                tint = FinDEmeraldAccent,
                modifier = Modifier.size(64.dp),
            )
            Text("Chuyển tiền thành công", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = receipt.amount.formatVnd(),
                style = FinDNumericStyles.HeroBalance,
                color = FinDEmeraldAccent,
            )

            Spacer(Modifier.height(8.dp))

            Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ReceiptRow(label = "Người nhận", value = receipt.recipientName, isNumeric = false)
                    ReceiptRow(label = "Ngân hàng", value = receipt.bankShortName, isNumeric = false)
                    ReceiptRow(label = "Số tài khoản", value = receipt.recipientAccountNumber, isNumeric = true)
                    HorizontalDivider()
                    ReceiptRow(label = "Mã giao dịch", value = receipt.txId.take(16).uppercase(), isNumeric = true)
                    ReceiptRow(label = "Thời gian", value = timeText, isNumeric = true)
                    ReceiptRow(label = "Nội dung", value = receipt.note.ifBlank { "Chuyển tiền Fin.D" }, isNumeric = false)
                }
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FinDButton(
                text = "Về trang chủ",
                onClick = onDone,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(
                onClick = onNewTransfer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Thực hiện giao dịch mới")
            }
        }
    }
}

@Composable
private fun ReceiptRow(
    label: String,
    value: String,
    isNumeric: Boolean,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = if (isNumeric) FinDNumericStyles.BodyNumber else MaterialTheme.typography.bodyMedium,
        )
    }
}
