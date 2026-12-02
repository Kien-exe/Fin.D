package com.haitech.find.features.payment.presentation

import androidx.compose.foundation.background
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
    val finD = LocalFinDColors.current
    val timeText =
        remember(result.timestampMs) {
            SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("vi", "VN")).format(Date(result.timestampMs))
        }

    val visual =
        when (result.status) {
            PaymentStatus.SUCCESS ->
                ResultVisual(FinDIcons.CheckCircle, finD.success, finD.accentMint, "Thanh toán thành công")
            PaymentStatus.PENDING ->
                ResultVisual(FinDIcons.Clock, finD.warning, finD.accentSoft, "Giao dịch đang xử lý")
            PaymentStatus.FAILED ->
                ResultVisual(FinDIcons.AlertCircle, finD.error, finD.accentCoral, "Thanh toán thất bại")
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
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(88.dp)
                            .neoBrutalistSurface(
                                backgroundColor = visual.badgeBg,
                                borderColor = finD.border,
                                shadowColor = finD.shadow,
                                cornerRadius = FinDRadii.HeroCard,
                                borderWidth = FinDBrutal.BorderWidth,
                                shadowOffset = FinDBrutal.ShadowOffset,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = visual.icon,
                        contentDescription = visual.title,
                        tint = visual.tint,
                        modifier = Modifier.size(44.dp),
                    )
                }
                Text(
                    text = visual.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = finD.text,
                )
                Text(
                    text = result.amount.formatVnd(),
                    style = FinDNumericStyles.HeroBalance,
                    color = visual.tint,
                )

                result.failureReason?.takeIf { result.status == PaymentStatus.FAILED && it.isNotBlank() }?.let { reason ->
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = finD.error,
                    )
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
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ResultRow("Cổng thanh toán", result.provider.displayName, isNumeric = false)
                        ResultRow("Tài khoản nhận", result.targetAccountNumber, isNumeric = true)
                        ResultRow("Phí giao dịch", result.fee.formatVnd(), isNumeric = true)
                        ResultDivider()
                        ResultRow("Mã giao dịch", result.txId.take(16).uppercase(), isNumeric = true)
                        ResultRow("Thời gian", timeText, isNumeric = true)
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (result.status == PaymentStatus.FAILED) {
                    FinDButton(
                        text = "Thử lại thanh toán",
                        onClick = onRetryPayment,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                FinDButton(
                    text = "Về trang chủ",
                    onClick = onDoneToHome,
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

private data class ResultVisual(
    val icon: ImageVector,
    val tint: Color,
    val badgeBg: Color,
    val title: String,
)

@Composable
private fun ResultRow(
    label: String,
    value: String,
    isNumeric: Boolean,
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
            color = finD.text,
        )
    }
}

@Composable
private fun ResultDivider() {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(finD.border.copy(alpha = 0.2f)),
    )
}
