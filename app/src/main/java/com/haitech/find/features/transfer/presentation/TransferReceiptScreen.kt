package com.haitech.find.features.transfer.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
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
    val feeVnd: Long = 0L,
)

/**
 * Biên lai điện tử dạng "giấy nhiệt" — bám SCREEN 4 (`change ui.html`):
 * badge THÀNH CÔNG nghiêng, số tiền lớn, đường kẻ đứt nét, footer FIN.D.
 * Signature được giữ nguyên.
 */
@Composable
fun TransferReceiptScreen(
    receipt: TransferReceiptData,
    onDone: () -> Unit,
    onNewTransfer: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val timeText =
        remember(receipt.timestampMs) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")).format(Date(receipt.timestampMs))
        }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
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
                        .padding(20.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SuccessBadge()
                    Text(
                        text = "Biên lai điện tử Fin.D",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = finD.textMuted,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    Text(
                        text = receipt.amount.formatVnd(),
                        style = FinDNumericStyles.HeroBalance,
                        color = finD.text,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )

                    DashedDivider()

                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ReceiptRow(label = "Mã giao dịch", value = receipt.txId.take(16).uppercase(), isNumeric = true)
                        ReceiptRow(label = "Người nhận", value = receipt.recipientName.uppercase(), isNumeric = false)
                        ReceiptRow(label = "Ngân hàng", value = receipt.bankShortName, isNumeric = false)
                        ReceiptRow(label = "STK đích", value = receipt.recipientAccountNumber, isNumeric = true)
                        ReceiptRow(
                            label = "Phí giao dịch",
                            value = Money(receipt.feeVnd).formatVnd(),
                            isNumeric = true,
                            valueColor = finD.successText,
                        )
                    }

                    DashedDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "FIN.D DIGITAL BANK",
                            style = FinDNumericStyles.MetaNumber,
                            color = finD.textMuted,
                        )
                        Text(
                            text = timeText,
                            style = FinDNumericStyles.MetaNumber,
                            color = finD.textMuted,
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FinDButton(
                    text = "Về trang chủ",
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth(),
                )
                FinDButton(
                    text = "Thực hiện giao dịch mới",
                    onClick = onNewTransfer,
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

@Composable
private fun SuccessBadge() {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .rotate(-2f)
                .neoBrutalistSurface(
                    backgroundColor = finD.accentMint,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Badge,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffsetSmall,
                )
                .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = FinDIcons.Check,
                contentDescription = null,
                tint = finD.text,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "THÀNH CÔNG",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = finD.text,
            )
        }
    }
}

@Composable
private fun DashedDivider() {
    val finD = LocalFinDColors.current
    Canvas(modifier = Modifier.fillMaxWidth().height(2.dp)) {
        drawLine(
            color = finD.border,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = 2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f), 0f),
        )
    }
}

@Composable
private fun ReceiptRow(
    label: String,
    value: String,
    isNumeric: Boolean,
    valueColor: Color? = null,
) {
    val finD = LocalFinDColors.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = finD.textMuted,
        )
        Text(
            text = value,
            style = if (isNumeric) FinDNumericStyles.BodyNumber else MaterialTheme.typography.bodyMedium,
            fontWeight = if (isNumeric) FontWeight.Bold else FontWeight.SemiBold,
            color = valueColor ?: finD.text,
        )
    }
}
