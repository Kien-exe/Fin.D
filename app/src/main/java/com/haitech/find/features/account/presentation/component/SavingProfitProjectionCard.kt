package com.haitech.find.features.account.presentation.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.core.domain.Money
import java.util.Locale

/**
 * Biểu đồ cột dự phóng lãi tiết kiệm tích lũy theo quý (T3/T6/T9/T12).
 * Tính bằng số nguyên Long để tránh sai số hiển thị; coerceAtLeast chống chia-0.
 *
 * UI Neo-Brutalism — signature được giữ nguyên để không phá vỡ màn hình hiện tại.
 */
@Composable
fun SavingProfitProjectionCard(
    principalVnd: Long,
    annualRatePercent: Double,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    val milestones =
        remember(principalVnd, annualRatePercent) {
            listOf(3, 6, 9, 12).map { month ->
                val profit =
                    (principalVnd * (annualRatePercent / 100.0) * (month / 12.0))
                        .toLong()
                        .coerceAtLeast(0L)
                month to profit
            }
        }
    val maxProfit = (milestones.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)

    var playAnim by remember { mutableStateOf(false) }
    LaunchedEffect(principalVnd, annualRatePercent) { playAnim = true }
    val animProgress by animateFloatAsState(
        targetValue = if (playAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "saving_chart_anim",
    )

    Box(
        modifier =
            modifier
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
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Dự phóng lãi tích lũy (12 tháng)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = finD.text,
                )
                Text(
                    text = String.format(Locale.US, "%.2f%%/năm", annualRatePercent),
                    style = FinDNumericStyles.AmountMedium,
                    color = finD.successText,
                )
            }

            Canvas(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(120.dp),
            ) {
                val barCount = milestones.size
                val slotWidth = size.width / barCount
                val barWidth = slotWidth * 0.45f

                milestones.forEachIndexed { index, (_, profit) ->
                    val ratio = (profit.toFloat() / maxProfit.toFloat()) * animProgress
                    val barHeight = (size.height * ratio).coerceAtLeast(6f)
                    val left = index * slotWidth + (slotWidth - barWidth) / 2f
                    val top = size.height - barHeight

                    drawRoundRect(
                        color = if (index == barCount - 1) finD.success else finD.text,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                milestones.forEach { (month, profit) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "T$month",
                            style = MaterialTheme.typography.labelSmall,
                            color = finD.textMuted,
                        )
                        Text(
                            text = "+${Money(profit).formatVnd(withSymbol = false)}",
                            style = FinDNumericStyles.MetaNumber,
                            color = finD.successText,
                        )
                    }
                }
            }
        }
    }
}
