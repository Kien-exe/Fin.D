package com.haitech.find.core.designsystem.modifier

import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Bề mặt Neo-Brutalism: viền nét dày + bóng cứng (hard shadow) offset không blur.
 *
 * Chuyển thể 1:1 từ CSS `box-shadow: 4px 4px 0px` trong `change ui.html` bằng [drawBehind],
 * TUYỆT ĐỐI không dùng `elevation`/`shadow`/blur mặc định của Material 3.
 *
 * Cách hoạt động:
 *  1. Chừa sẵn vùng đệm `shadowOffset` ở cạnh phải/dưới để bóng cứng không bị cắt.
 *  2. Vẽ bóng cứng (offset = `shadowOffset - pressOffset`).
 *  3. Vẽ nền phẳng.
 *  4. Vẽ viền nét dày `borderWidth`.
 *  5. Khi [pressOffset] > 0 (trạng thái nhấn) thì dịch cả khối về phía bóng và thu bóng về 0
 *     → hiệu ứng "ấn cơ học" (`transform: translate(3px, 3px); box-shadow: 0`).
 *
 * @param backgroundColor Màu nền phẳng (thường là `surface`/`heroBg`).
 * @param borderColor Màu viền nét dày (thường `border` = #111827 ở Light).
 * @param shadowColor Màu bóng cứng (thường `shadow`, hero card dùng màu Cobalt).
 * @param cornerRadius Bán kính bo góc (10/8/12/6... theo [com.haitech.find.core.designsystem.theme.FinDRadii]).
 * @param borderWidth Độ dày viền (mặc định 2.dp).
 * @param shadowOffset Độ lệch bóng cứng (mặc định 4.dp).
 * @param pressOffset Độ dịch khi nhấn (0.dp = không nhấn).
 */
fun Modifier.neoBrutalistSurface(
    backgroundColor: Color,
    borderColor: Color,
    shadowColor: Color,
    cornerRadius: Dp = 10.dp,
    borderWidth: Dp = 2.dp,
    shadowOffset: Dp = 4.dp,
    pressOffset: Dp = 0.dp,
): Modifier =
    this
        .padding(end = shadowOffset, bottom = shadowOffset)
        .graphicsLayer {
            translationX = pressOffset.toPx()
            translationY = pressOffset.toPx()
        }
        .drawBehind {
            val corner = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
            val surfaceSize = Size(size.width, size.height)

            val drawnShadow = (shadowOffset - pressOffset).coerceAtLeast(0.dp).toPx()
            if (drawnShadow > 0f) {
                drawRoundRect(
                    color = shadowColor,
                    topLeft = Offset(drawnShadow, drawnShadow),
                    size = surfaceSize,
                    cornerRadius = corner,
                )
            }
            drawRoundRect(
                color = backgroundColor,
                size = surfaceSize,
                cornerRadius = corner,
            )
            drawRoundRect(
                color = borderColor,
                size = surfaceSize,
                cornerRadius = corner,
                style = Stroke(width = borderWidth.toPx()),
            )
        }

/**
 * Nền giấy chấm bi (dot field) — chuyển thể từ `.nb-dot-bg`:
 * `radial-gradient(var(--nb-dot) 1.2px, transparent 1.2px); background-size: 16px 16px`.
 */
fun Modifier.neoBrutalistDotField(
    dotColor: Color,
    backgroundColor: Color,
    spacing: Dp = 16.dp,
    dotRadius: Dp = 1.2.dp,
): Modifier =
    this.drawBehind {
        drawRect(color = backgroundColor)

        val step = spacing.toPx()
        val radius = dotRadius.toPx()
        var y = step / 2f
        while (y < size.height) {
            var x = step / 2f
            while (x < size.width) {
                drawCircle(color = dotColor, radius = radius, center = Offset(x, y))
                x += step
            }
            y += step
        }
    }
