package com.haitech.find.features.account.presentation.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNavyPrimary
import com.haitech.find.core.designsystem.theme.FinDNumericStyles

/**
 * Biểu đồ cột phân bổ số dư giữa các nhóm tài khoản (CHECKING / SAVING / MORTGAGE).
 * Animation grow 200ms theo chuẩn FinTech 150–250ms.
 */
@Composable
fun BalanceAllocationChartCard(
    checkingVnd: Long,
    savingVnd: Long,
    mortgageVnd: Long,
    modifier: Modifier = Modifier,
) {
    val segments =
        remember(checkingVnd, savingVnd, mortgageVnd) {
            listOf(
                Triple("Thanh toán", checkingVnd, FinDNavyPrimary),
                Triple("Tiết kiệm", savingVnd, FinDEmeraldAccent),
                Triple("Trả góp", mortgageVnd, FinDEmeraldAccent.copy(alpha = 0.55f)),
            )
        }
    val total = (checkingVnd + savingVnd + mortgageVnd).coerceAtLeast(1L)

    var playAnim by remember { mutableStateOf(false) }
    LaunchedEffect(checkingVnd, savingVnd, mortgageVnd) { playAnim = true }
    val animProgress by animateFloatAsState(
        targetValue = if (playAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "allocation_chart_anim",
    )

    Card(shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Phân bổ số dư", style = MaterialTheme.typography.titleMedium)

            Canvas(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(28.dp),
            ) {
                var left = 0f
                segments.forEach { (_, value, color) ->
                    val width = (value.toFloat() / total.toFloat()) * size.width * animProgress
                    if (width > 0f) {
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(left, 0f),
                            size = Size(width, size.height),
                            cornerRadius = CornerRadius(6.dp.toPx()),
                        )
                    }
                    left += width
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                segments.forEach { (label, value, _) ->
                    Column {
                        Text(label, style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = "${(value * 100 / total)}%",
                            style = FinDNumericStyles.MetaNumber,
                        )
                    }
                }
            }
        }
    }
}
