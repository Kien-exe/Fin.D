package com.haitech.find.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import kotlin.math.roundToInt

private const val OTP_LENGTH = 6

/**
 * 6 ô nhập OTP chuyên dụng: JetBrains Mono (tnum), Haptic mỗi lần gõ số,
 * rung lắc Shake ~150ms khi sai mã.
 *
 * Ô nhập dùng viền nét dày 2.dp đặc trưng Neo-Brutalism (thay cho viền mảnh 1.dp cũ).
 * Signature được giữ nguyên để không phá vỡ các màn hình hiện tại.
 */
@Composable
fun SixDigitOtpInput(
    otpValue: String,
    onOtpChange: (String) -> Unit,
    errorMessage: String? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    val haptic = LocalHapticFeedback.current
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) {
            listOf(-12f, 12f, -8f, 8f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 30))
            }
        }
    }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BasicTextField(
            value = otpValue,
            onValueChange = { input ->
                val digits = input.filter { it.isDigit() }.take(OTP_LENGTH)
                if (digits.length > otpValue.length) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onOtpChange(digits)
            },
            enabled = enabled,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            decorationBox = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(OTP_LENGTH) { index ->
                        val char = otpValue.getOrNull(index)?.toString().orEmpty()
                        val isFocused = index == otpValue.length && enabled
                        val borderColor =
                            when {
                                errorMessage != null -> finD.error
                                isFocused -> finD.primary
                                char.isNotEmpty() -> finD.primary
                                else -> finD.border
                            }

                        Box(
                            modifier =
                                Modifier
                                    .size(width = 46.dp, height = 54.dp)
                                    .background(color = finD.surface, shape = RoundedCornerShape(FinDRadii.Input))
                                    .border(
                                        width = FinDBrutal.BorderWidth,
                                        color = borderColor,
                                        shape = RoundedCornerShape(FinDRadii.Input),
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = char,
                                style = FinDNumericStyles.HeadingNumber,
                                color = finD.text,
                            )
                        }
                    }
                }
            },
        )

        if (!errorMessage.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = errorMessage,
                color = finD.error,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}
