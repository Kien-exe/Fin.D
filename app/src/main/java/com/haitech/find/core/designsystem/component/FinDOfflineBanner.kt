package com.haitech.find.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors

/**
 * Banner cảnh báo mất mạng — animation expand/shrink 200ms + nút Thử lại.
 * Nền `errorBg` + viền dưới 2.dp, không dùng elevation của M3.
 *
 * Signature được giữ nguyên để không phá vỡ các màn hình hiện tại.
 */
@Composable
fun FinDOfflineBanner(
    isOffline: Boolean,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    AnimatedVisibility(
        visible = isOffline,
        modifier = modifier.fillMaxWidth(),
        enter = expandVertically(animationSpec = tween(200)),
        exit = shrinkVertically(animationSpec = tween(200)),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(finD.errorBg)
                    .drawBehind {
                        val stroke = FinDBrutal.BorderWidth.toPx()
                        drawLine(
                            color = finD.error,
                            start = Offset(0f, size.height - stroke / 2f),
                            end = Offset(size.width, size.height - stroke / 2f),
                            strokeWidth = stroke,
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Mất kết nối mạng. Không thể thực hiện giao dịch.",
                style = MaterialTheme.typography.labelSmall,
                color = finD.error,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier =
                    Modifier
                        .neoBrutalistSurface(
                            backgroundColor = finD.surface,
                            borderColor = finD.error,
                            shadowColor = finD.error,
                            cornerRadius = FinDRadii.Button,
                            borderWidth = FinDBrutal.BorderWidth,
                            shadowOffset = FinDBrutal.ShadowOffsetSmall,
                        )
                        .clickable { onRetry() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Thử lại",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = finD.error,
                )
            }
        }
    }
}
