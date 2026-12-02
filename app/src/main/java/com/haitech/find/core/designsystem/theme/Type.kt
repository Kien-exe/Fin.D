package com.haitech.find.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.haitech.find.R

/*
 * Typography Neo-Brutalism v3.
 *
 * Quy tắc bắt buộc (theo `change ui.html`):
 *  - Text: font **Inter** (`--font-sans`).
 *  - Số: font **JetBrains Mono** với `fontFeatureSettings = "tnum"` (`font-variant-numeric: tabular-nums`)
 *    để các chữ số thẳng cột — xem [FinDNumericStyles].
 */

/** Inter — dùng cho toàn bộ text thường. */
val InterFontFamily =
    FontFamily(
        Font(R.font.inter_regular, FontWeight.Normal),
        Font(R.font.inter_medium, FontWeight.Medium),
        Font(R.font.inter_semibold, FontWeight.SemiBold),
        Font(R.font.inter_bold, FontWeight.Bold),
        // Inter Bold phủ luôn các bậc đậm hơn để tên weight "đậm" của design (800/900) không rơi về font mặc định.
        Font(R.font.inter_bold, FontWeight.ExtraBold),
        Font(R.font.inter_bold, FontWeight.Black),
    )

/** JetBrains Mono — bắt buộc cho mọi con số (tabular-nums). */
val JetBrainsMonoFamily =
    FontFamily(
        Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
        Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
        Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
        Font(R.font.jetbrains_mono_bold, FontWeight.ExtraBold),
        Font(R.font.jetbrains_mono_bold, FontWeight.Black),
    )

// BẮT BUỘC dùng cho mọi dữ liệu số: Số dư, Tiền +/-, STK, Lãi suất %, Mortgage, OTP, Thời gian, Khoảng cách
object FinDNumericStyles {
    val HeroBalance =
        TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontFeatureSettings = "tnum",
        )
    val HeadingNumber =
        TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontFeatureSettings = "tnum",
        )
    val AmountMedium =
        TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontFeatureSettings = "tnum",
        )
    val BodyNumber =
        TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontFeatureSettings = "tnum",
        )
    val MetaNumber =
        TextStyle(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontFeatureSettings = "tnum",
        )
}

/** Typography M3 đầy đủ — toàn bộ dùng Inter để không rơi về font hệ thống. */
val FinDTypography =
    Typography(
        displayLarge = interStyle(57, 64, FontWeight.Bold, letterSpacing = -0.25),
        displayMedium = interStyle(45, 52, FontWeight.Bold),
        displaySmall = interStyle(36, 44, FontWeight.Bold),
        headlineLarge = interStyle(32, 40, FontWeight.Bold),
        headlineMedium = interStyle(28, 36, FontWeight.Bold),
        headlineSmall = interStyle(24, 32, FontWeight.Bold),
        titleLarge = interStyle(22, 28, FontWeight.SemiBold),
        titleMedium = interStyle(16, 22, FontWeight.SemiBold),
        titleSmall = interStyle(14, 20, FontWeight.SemiBold),
        bodyLarge = interStyle(16, 24, FontWeight.Normal),
        bodyMedium = interStyle(14, 20, FontWeight.Normal),
        bodySmall = interStyle(12, 16, FontWeight.Normal),
        labelLarge = interStyle(14, 20, FontWeight.SemiBold, letterSpacing = 0.1),
        labelMedium = interStyle(12, 16, FontWeight.SemiBold, letterSpacing = 0.4),
        labelSmall = interStyle(11, 16, FontWeight.SemiBold, letterSpacing = 0.4),
    )

private fun interStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    letterSpacing: Double = 0.0,
) = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
)
