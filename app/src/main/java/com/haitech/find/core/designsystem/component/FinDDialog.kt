package com.haitech.find.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * FinDDialog — Modal Dialog & Confirm Dialog (animation 200ms)
 *
 * @param title Tiêu đề dialog
 * @param message Nội dung thông báo
 * @param confirmText Nhãn nút xác nhận (mặc định "Xác nhận")
 * @param dismissText Nhãn nút huỷ (null = ẩn nút huỷ)
 * @param onConfirm Callback khi bấm xác nhận
 * @param onDismiss Callback khi bấm huỷ hoặc bấm ngoài
 * @param isDangerous true = nút xác nhận hiển thị màu Error (cho xóa, hủy giao dịch)
 */
@Composable
fun FinDDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmText: String = "Xác nhận",
    dismissText: String? = "Huỷ",
    isDangerous: Boolean = false,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        AnimatedVisibility(
            visible = true,
            enter =
                fadeIn(tween(200)) +
                    scaleIn(
                        initialScale = 0.92f,
                        animationSpec = tween(200),
                    ),
            exit =
                fadeOut(tween(200)) +
                    scaleOut(
                        targetScale = 0.92f,
                        animationSpec = tween(200),
                    ),
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier =
                    modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (dismissText != null) {
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = dismissText,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        FinDButton(
                            text = confirmText,
                            onClick = onConfirm,
                            colors =
                                if (isDangerous) {
                                    androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError,
                                    )
                                } else {
                                    androidx.compose.material3.ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    )
                                },
                        )
                    }
                }
            }
        }
    }
}
