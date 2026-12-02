package com.haitech.find.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors

/**
 * FinDDialog — Modal Dialog & Confirm Dialog (animation 200ms) theo phong cách Neo-Brutalism:
 * thẻ nền `surface` + viền 2.dp + bóng cứng 4.dp (không dùng elevation của M3).
 *
 * @param title Tiêu đề dialog
 * @param message Nội dung thông báo
 * @param confirmText Nhãn nút xác nhận (mặc định "Xác nhận")
 * @param dismissText Nhãn nút huỷ (null = ẩn nút huỷ)
 * @param onConfirm Callback khi bấm xác nhận
 * @param onDismiss Callback khi bấm huỷ hoặc bấm ngoài
 * @param isDangerous true = nút xác nhận hiển thị màu Error (cho xóa, hủy giao dịch)
 *
 * Signature được giữ nguyên để không phá vỡ các màn hình hiện tại.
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
    val finD = LocalFinDColors.current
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
            Box(
                modifier =
                    modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp)
                        .neoBrutalistSurface(
                            backgroundColor = finD.surface,
                            borderColor = finD.border,
                            shadowColor = finD.shadow,
                            cornerRadius = FinDRadii.Card,
                            borderWidth = FinDBrutal.BorderWidth,
                            shadowOffset = FinDBrutal.ShadowOffset,
                        ),
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = finD.text,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = finD.textMuted,
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (dismissText != null) {
                            FinDButton(
                                text = dismissText,
                                onClick = onDismiss,
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = finD.surface,
                                        contentColor = finD.text,
                                    ),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                        }
                        FinDButton(
                            text = confirmText,
                            onClick = onConfirm,
                            colors =
                                if (isDangerous) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = finD.errorBg,
                                        contentColor = finD.error,
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        containerColor = finD.primary,
                                        contentColor = finD.onPrimary,
                                    )
                                },
                        )
                    }
                }
            }
        }
    }
}
