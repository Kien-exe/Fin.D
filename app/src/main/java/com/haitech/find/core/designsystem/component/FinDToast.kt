package com.haitech.find.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import kotlinx.coroutines.delay

/**
 * FinDToast — Toast Notification (Success/Error/Warning) tự ẩn sau 3s.
 * Hiển thị từ trên xuống, tự động dismiss.
 * Icon đơn sắc nét dày (FinDIcons), không dùng icon đa sắc hay Emoji.
 * Màu nền/icon resolve theo theme tại [FinDToastHost] qua [LocalFinDColors].
 */
enum class ToastType(val icon: ImageVector) {
    SUCCESS(FinDIcons.CheckCircle),
    ERROR(FinDIcons.AlertCircle),
    WARNING(FinDIcons.AlertTriangle),
}

data class ToastData(
    val message: String,
    val type: ToastType = ToastType.SUCCESS,
    val durationMs: Long = 3000L,
)

/**
 * ToastHost — Container hiển thị toast messages.
 * Đặt trong Scaffold/Box level cao nhất.
 *
 * Signature được giữ nguyên để không phá vỡ các màn hình hiện tại.
 */
@Composable
fun FinDToastHost(
    toastData: ToastData?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    var isVisible by remember { mutableStateOf(false) }

    LaunchedEffect(toastData) {
        if (toastData != null) {
            isVisible = true
            delay(toastData.durationMs)
            isVisible = false
            delay(300) // wait for exit animation
            onDismiss()
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = isVisible && toastData != null,
            enter =
                slideInVertically(
                    initialOffsetY = { -it },
                    animationSpec = tween(250),
                ) + fadeIn(tween(250)),
            exit =
                slideOutVertically(
                    targetOffsetY = { -it },
                    animationSpec = tween(250),
                ) + fadeOut(tween(250)),
        ) {
            toastData?.let { data ->
                val (toastBg, iconTint) =
                    when (data.type) {
                        ToastType.SUCCESS -> finD.toastSuccessBg to finD.success
                        ToastType.ERROR -> finD.toastErrorBg to finD.error
                        ToastType.WARNING -> finD.toastWarningBg to finD.warning
                    }
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .neoBrutalistSurface(
                                backgroundColor = toastBg,
                                borderColor = finD.border,
                                shadowColor = finD.shadow,
                                cornerRadius = FinDRadii.Card,
                                borderWidth = FinDBrutal.BorderWidth,
                                shadowOffset = FinDBrutal.ShadowOffset,
                            ),
                ) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        Icon(
                            imageVector = data.type.icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = data.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = finD.text,
                        )
                    }
                }
            }
        }
    }
}
