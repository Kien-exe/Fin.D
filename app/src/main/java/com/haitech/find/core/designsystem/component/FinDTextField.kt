package com.haitech.find.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.InterFontFamily
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import kotlin.math.roundToInt

/**
 * FinDTextField — ô nhập liệu Neo-Brutalism, chuyển thể từ `.nb-input` trong `change ui.html`:
 * nền `surface`, viền 2.dp `border`, bo góc 6.dp; khi focus hiện **bóng cứng 3.dp** màu `primary`
 * (không dùng elevation/blur của M3).
 *
 * Signature được giữ nguyên để không phá vỡ các màn hình hiện tại.
 */
@Composable
fun FinDTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    errorMessage: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    labelStyle: TextStyle = MaterialTheme.typography.labelMedium,
    textStyle: TextStyle? = null,
) {
    val finD = LocalFinDColors.current
    val shakeOffset = remember { Animatable(0f) }
    var isFocused by remember { mutableStateOf(false) }

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) {
            val offsets = listOf(-12f, 12f, -8f, 8f, 0f)
            offsets.forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 30))
            }
        }
    }

    val resolvedTextStyle =
        textStyle
            ?: TextStyle(
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = finD.text,
            )
    val borderColor =
        when {
            errorMessage != null -> finD.error
            isFocused -> finD.primary
            else -> finD.border
        }

    Column(
        modifier = modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
    ) {
        Text(
            text = label,
            style = labelStyle,
            color = finD.text,
            modifier = Modifier.padding(start = 2.dp, bottom = 6.dp),
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .neoBrutalistSurface(
                        backgroundColor = finD.surface,
                        borderColor = borderColor,
                        shadowColor = if (isFocused) finD.primary else Color.Transparent,
                        cornerRadius = FinDRadii.Input,
                        borderWidth = FinDBrutal.BorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffsetSmall,
                    )
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(10.dp))
            }
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder != null) {
                    Text(
                        text = placeholder,
                        style = resolvedTextStyle,
                        color = finD.textMuted,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    textStyle = resolvedTextStyle,
                    cursorBrush = SolidColor(finD.primary),
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isFocused = it.isFocused },
                )
            }
            if (trailingIcon != null) {
                Spacer(modifier = Modifier.width(8.dp))
                trailingIcon()
            }
        }
        if (errorMessage != null) {
            Text(
                text = errorMessage,
                color = finD.error,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp),
            )
        }
    }
}
