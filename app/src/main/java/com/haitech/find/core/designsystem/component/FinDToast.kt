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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.theme.ErrorRed
import com.haitech.find.core.designsystem.theme.SuccessGreen
import com.haitech.find.core.designsystem.theme.ToastErrorBg
import com.haitech.find.core.designsystem.theme.ToastSuccessBg
import com.haitech.find.core.designsystem.theme.ToastWarningBg
import com.haitech.find.core.designsystem.theme.WarningAmber
import kotlinx.coroutines.delay

/**
 * FinDToast — Toast Notification (Success/Error/Warning) tự ẩn sau 3s.
 * Hiển thị từ trên xuống, tự động dismiss.
 */
enum class ToastType(
    val icon: ImageVector,
    val iconTint: Color,
    val backgroundColor: Color,
) {
    SUCCESS(Icons.Outlined.CheckCircle, SuccessGreen, ToastSuccessBg),
    ERROR(Icons.Outlined.ErrorOutline, ErrorRed, ToastErrorBg),
    WARNING(Icons.Outlined.Warning, WarningAmber, ToastWarningBg),
}

data class ToastData(
    val message: String,
    val type: ToastType = ToastType.SUCCESS,
    val durationMs: Long = 3000L,
)

/**
 * ToastHost — Container hiển thị toast messages.
 * Đặt trong Scaffold/Box level cao nhất.
 */
@Composable
fun FinDToastHost(
    toastData: ToastData?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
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
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = data.type.backgroundColor),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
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
                            tint = data.type.iconTint,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = data.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
