package com.haitech.find.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.haitech.find.R
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.LocalFinDColors

/**
 * FinDTopBar — Center/Left TopAppBar chuẩn FinTech (Neo-Brutalism):
 * nền Navy, viền dưới 2.dp, không dùng elevation của M3.
 *
 * @param title Tiêu đề hiển thị
 * @param centerAligned true = CenterAligned (mặc định cho Customer), false = Left-aligned (Officer)
 * @param onNavigationClick Callback nút Back (null = ẩn nút)
 * @param actions Các action buttons phía phải (logout, notification, etc.)
 *
 * Signature được giữ nguyên để không phá vỡ các màn hình hiện tại.
 */
@Composable
fun FinDTopBar(
    title: String,
    modifier: Modifier = Modifier,
    centerAligned: Boolean = true,
    onNavigationClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(finD.heroBg)
                .drawBehind {
                    val stroke = FinDBrutal.BorderWidth.toPx()
                    drawLine(
                        color = finD.border,
                        start = Offset(0f, size.height - stroke / 2f),
                        end = Offset(size.width, size.height - stroke / 2f),
                        strokeWidth = stroke,
                    )
                }
                .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onNavigationClick != null) {
            IconButton(onClick = onNavigationClick) {
                Icon(
                    imageVector = FinDIcons.ArrowLeft,
                    contentDescription = stringResource(R.string.common_back),
                    tint = Color.White,
                )
            }
        } else if (centerAligned) {
            Spacer(modifier = Modifier.width(48.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            textAlign = if (centerAligned) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.weight(1f),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            actions()
        }
    }
}
