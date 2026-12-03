package com.haitech.find.core.designsystem.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors

/**
 * Nút Neo-Brutalism: viền 2.dp + bóng cứng 4.dp, hiệu ứng "ấn cơ học" (dịch 3.dp + thu bóng).
 *
 * Signature được giữ nguyên để không phá vỡ các màn hình hiện tại.
 */
@Composable
fun FinDButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    colors: ButtonColors =
        ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            // Disabled: surfaceVariant + onSurfaceVariant (token FinD) — tránh xám alpha
            // của M3 default bị "đen thui" trên nền neoBrutalistSurface.
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    textStyle: TextStyle? = null,
) {
    val finD = LocalFinDColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val isActive = enabled && !isLoading
    val pressOffset by animateDpAsState(
        targetValue = if (isPressed && isActive) FinDBrutal.PressOffset else 0.dp,
        animationSpec = tween(durationMillis = 150),
        label = "btn_press",
    )

    val containerColor = if (isActive) colors.containerColor else colors.disabledContainerColor
    val contentColor = if (isActive) colors.contentColor else colors.disabledContentColor

    var lastClickTime by remember { mutableLongStateOf(0L) }

    Box(
        modifier =
            modifier
                .neoBrutalistSurface(
                    backgroundColor = containerColor,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Button,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                    pressOffset = pressOffset,
                )
                .height(52.dp)
                .clip(RoundedCornerShape(FinDRadii.Button))
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    enabled = isActive,
                    onClick = {
                        val now = System.currentTimeMillis()
                        if (now - lastClickTime > 600L) {
                            lastClickTime = now
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick()
                        }
                    },
                )
                .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (leadingIcon != null && !isLoading) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = if (isLoading) "Đang xử lý..." else text,
                    style = textStyle ?: MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor,
                )
                if (trailingIcon != null && !isLoading) {
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
