package com.haitech.find.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haitech.find.core.designsystem.theme.InterFontFamily
import com.haitech.find.core.designsystem.theme.JetBrainsMonoFamily
import com.haitech.find.core.designsystem.theme.LocalFinDColors

/**
 * Logo chính thức Fin.D (Mark + Wordmark).
 *
 * - Logo Mark: khối chữ D cách điệu từ tấm khiên FinTech + đường cắt chữ F màu Primary.
 * - Wordmark: "Fin" (Inter Bold) + ".D" (JetBrains Mono Bold, tnum) màu Primary.
 *
 * Hiển thị sắc nét ở mọi mật độ màn hình và tự thích ứng Light/Dark qua [isDarkSurface].
 * Signature được giữ nguyên để không phá vỡ các màn hình hiện tại.
 */
@Composable
fun FinDLogo(
    modifier: Modifier = Modifier,
    iconSize: Dp = 36.dp,
    showWordmark: Boolean = true,
    isDarkSurface: Boolean = false,
) {
    val finD = LocalFinDColors.current
    val primaryTextColor = if (isDarkSurface) Color.White else finD.text

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Logo Mark: Khiên FinTech bo góc + nét cắt dòng tiền màu Primary
        Canvas(modifier = Modifier.size(iconSize)) {
            val width = size.width
            val height = size.height

            drawRoundRect(
                color = finD.heroBg,
                size = Size(width, height),
                cornerRadius = CornerRadius(width * 0.28f, height * 0.28f),
            )

            val slashPath =
                Path().apply {
                    moveTo(width * 0.26f, height * 0.72f)
                    lineTo(width * 0.52f, height * 0.28f)
                    lineTo(width * 0.74f, height * 0.28f)
                    lineTo(width * 0.48f, height * 0.72f)
                    close()
                }
            drawPath(path = slashPath, color = finD.primary)

            drawCircle(
                color = Color.White,
                radius = width * 0.08f,
                center = Offset(width * 0.68f, height * 0.66f),
            )
        }

        if (showWordmark) {
            Text(
                text =
                    buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = primaryTextColor,
                                fontSize = 24.sp,
                            ),
                        ) { append("Fin") }
                        withStyle(
                            SpanStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                                color = finD.primary,
                                fontSize = 24.sp,
                                fontFeatureSettings = "tnum",
                            ),
                        ) { append(".D") }
                    },
                style = MaterialTheme.typography.headlineMedium,
            )
        }
    }
}
