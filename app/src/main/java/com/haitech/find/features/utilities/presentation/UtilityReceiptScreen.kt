package com.haitech.find.features.utilities.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.utilities.domain.contract.UtilityReceiptData
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Biên lai tiện ích — badge "THÀNH CÔNG" nghiêng, biên lai giấy nhiệt với đường kẻ đứt nét
 * (SCREEN 4), toàn bộ chỉ số dùng JetBrains Mono tabular-nums.
 */
@Composable
fun UtilityReceiptScreen(
    receipt: UtilityReceiptData,
    onDoneToHome: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val timeText =
        remember(receipt.timestampMs) {
            SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("vi", "VN")).format(Date(receipt.timestampMs))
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
            SuccessBadge()
            Text(
                text = "Biên lai điện tử Fin.D",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = finD.textMuted,
            )
            Text(
                text = receipt.amount.formatVnd(),
                style = FinDNumericStyles.HeroBalance,
                color = finD.successText,
            )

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
                        .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ReceiptRow("Dịch vụ", receipt.category.displayTitle(), isNumeric = false)
                ReceiptRow("Nhà cung cấp", receipt.providerName, isNumeric = false)
                ReceiptRow("Mã KH / SĐT", receipt.customerCode, isNumeric = true)
                if (receipt.seats.isNotEmpty()) {
                    ReceiptRow("Ghế đã đặt", receipt.seats.joinToString(", "), isNumeric = true)
                }
                DashedDivider()
                ReceiptRow("Mã biên lai / Vé", receipt.referenceCode, isNumeric = true)
                ReceiptRow("Từ tài khoản", receipt.fromAccountNumber, isNumeric = true)
                ReceiptRow("Mã giao dịch", receipt.txId.take(16).uppercase(), isNumeric = true)
                ReceiptRow("Thời gian", timeText, isNumeric = true)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "FIN.D DIGITAL BANK",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = finD.textMuted,
                )
                Text(
                    text = "Biên lai có giá trị tra cứu — vui lòng lưu lại",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = finD.textMuted,
                    textAlign = TextAlign.Center,
                )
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
private fun SuccessBadge() {
    val finD = LocalFinDColors.current
    Row(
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
                .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = FinDIcons.Check,
            contentDescription = null,
            tint = finD.text,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "THÀNH CÔNG",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
    }
}

/** Đường kẻ đứt nét kiểu biên lai giấy nhiệt. */
@Composable
private fun DashedDivider() {
    val finD = LocalFinDColors.current
    Canvas(modifier = Modifier.fillMaxWidth().height(2.dp)) {
        drawLine(
            color = finD.border.copy(alpha = 0.5f),
            start = Offset(0f, center.y),
            end = Offset(size.width, center.y),
            strokeWidth = 2f,
            cap = StrokeCap.Round,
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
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
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}
