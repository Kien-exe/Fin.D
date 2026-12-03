package com.haitech.find.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Fin.D Neo-Brutalism v3 — bộ token màu Light/Dark trích xuất 1:1 từ `change ui.html`
 * (`.mode-light` / `.mode-dark`). Đây là Single Source of Truth cho toàn bộ màu của design system.
 *
 * Không nhồi tất cả vào Material [androidx.compose.material3.ColorScheme] vì hero card (Navy +
 * bóng Cobalt) và bóng cứng (hard shadow) là token riêng của trường phái Neo-Brutalism.
 */
@Immutable
interface FinDColors {
    /** Nền giấy ấm của toàn app. */
    val bg: Color
    val surface: Color
    val surfaceAlt: Color

    /** Viền nét dày 2.dp đặc trưng. */
    val border: Color

    /** Bóng cứng (hard shadow) đặc trưng. */
    val shadow: Color

    /** Thẻ hero "Tổng tài sản" (Navy) + bóng Cobalt. */
    val heroBg: Color
    val heroBorder: Color
    val heroShadow: Color
    val heroMuted: Color

    /** Thẻ số dư/tổng tài sản — Sapphire Blue #1E40AF + bóng đen (Light Mode). */
    val assetCardBg: Color
    val assetCardShadow: Color

    val primary: Color
    val onPrimary: Color

    /** Bảng pastel accent cho icon-box / badge. */
    val accentSoft: Color
    val accentMint: Color
    val accentBlue: Color
    val accentCoral: Color

    /** Bảng pastel bổ sung cho icon-box danh mục Tiện ích (SCREEN 5). */
    val accentSky: Color
    val accentIndigo: Color
    val accentGreen: Color

    val text: Color
    val textMuted: Color

    /** Màu chấm lưới nền (dot background). */
    val dot: Color

    val success: Color
    val successText: Color
    val error: Color
    val errorBg: Color
    val warning: Color
    val toastSuccessBg: Color
    val toastErrorBg: Color
    val toastWarningBg: Color
    val tableHead: Color
    val tableAlt: Color
}

/** Light Mode — nền giấy ấm #F8F7F4, hero Navy #0F172A + bóng Cobalt #2563EB. */
object LightFinDColors : FinDColors {
    override val bg = Color(0xFFF8F7F4)
    override val surface = Color(0xFFFFFFFF)
    override val surfaceAlt = Color(0xFFF1F5F9)
    override val border = Color(0xFF111827)
    override val shadow = Color(0xFF111827)
    override val heroBg = Color(0xFF0F172A)
    override val heroBorder = Color(0xFF111827)
    override val heroShadow = Color(0xFF2563EB)
    override val heroMuted = Color(0xFF94A3B8)
    override val assetCardBg = Color(0xFF1E40AF)
    override val assetCardShadow = Color(0xFF111827)
    override val primary = Color(0xFF2563EB)
    override val onPrimary = Color(0xFFFFFFFF)
    override val accentSoft = Color(0xFFFDE68A)
    override val accentMint = Color(0xFFA7F3D0)
    override val accentBlue = Color(0xFFDBEAFE)
    override val accentCoral = Color(0xFFFEE2E2)
    override val accentSky = Color(0xFFBAE6FD)
    override val accentIndigo = Color(0xFFE0E7FF)
    override val accentGreen = Color(0xFFD1FAE5)
    override val text = Color(0xFF111827)
    override val textMuted = Color(0xFF475569)
    override val dot = Color(0xFFD6D3C9)
    override val success = Color(0xFF10B981)
    override val successText = Color(0xFF047857)
    override val error = Color(0xFFEF4444)
    override val errorBg = Color(0xFFFEF2F2)
    override val warning = Color(0xFFF59E0B)
    override val toastSuccessBg = Color(0xFFECFDF5)
    override val toastErrorBg = Color(0xFFFEF2F2)
    override val toastWarningBg = Color(0xFFFFFBEB)
    override val tableHead = Color(0xFFF1F5F9)
    override val tableAlt = Color(0xFFF8FAFC)
}

/** Dark Mode — nền #0B0F19, hero Navy sáng #1E3A8A + bóng Sky #38BDF8. */
object DarkFinDColors : FinDColors {
    override val bg = Color(0xFF0B0F19)
    override val surface = Color(0xFF161E2E)
    override val surfaceAlt = Color(0xFF1C2942)
    override val border = Color(0xFFE2E8F0)
    override val shadow = Color(0xFF020617)
    override val heroBg = Color(0xFF1E3A8A)
    override val heroBorder = Color(0xFFE2E8F0)
    override val heroShadow = Color(0xFF38BDF8)
    override val heroMuted = Color(0xFFCBD5E1)
    override val assetCardBg = Color(0xFF1E40AF)
    override val assetCardShadow = Color(0xFF38BDF8)
    override val primary = Color(0xFF38BDF8)
    override val onPrimary = Color(0xFF0F172A)

    // Dark mode: accent dùng tông 700 (đủ đậm) để chữ/icon sáng (finD.text) tương phản tốt —
    // pastel của Light mode để nguyên sẽ bị "trùng màu" với text sáng.
    override val accentSoft = Color(0xFFB45309)
    override val accentMint = Color(0xFF047857)
    override val accentBlue = Color(0xFF1D4ED8)
    override val accentCoral = Color(0xFFB91C1C)
    override val accentSky = Color(0xFF0369A1)
    override val accentIndigo = Color(0xFF4338CA)
    override val accentGreen = Color(0xFF15803D)
    override val text = Color(0xFFF8FAFC)
    override val textMuted = Color(0xFF94A3B8)
    override val dot = Color(0xFF263147)
    override val success = Color(0xFF34D399)
    override val successText = Color(0xFF34D399)
    override val error = Color(0xFFF87171)
    override val errorBg = Color(0xFF2A1619)
    override val warning = Color(0xFFFBBF24)
    override val toastSuccessBg = Color(0xFF14301F)
    override val toastErrorBg = Color(0xFF2A1619)
    override val toastWarningBg = Color(0xFF2E2013)
    override val tableHead = Color(0xFF1E293B)
    override val tableAlt = Color(0xFF111827)
}

/** CompositionLocal cung cấp bộ token màu hiện hành (Light/Dark) cho toàn bộ component dùng chung. */
val LocalFinDColors = staticCompositionLocalOf<FinDColors> { LightFinDColors }

// =====================================================================================
// Legacy aliases — giữ nguyên để các màn hình trong `features/` biên dịch & hiển thị ổn định
// trong khi chờ migrate sang bộ token mới (Bước 2).
// =====================================================================================

val FinDNavyPrimary = Color(0xFF0F172A)
val FinDEmeraldAccent = Color(0xFF059669)
val FinDBackground = Color(0xFFF8FAFC)
val FinDSurface = Color(0xFFFFFFFF)
val FinDError = Color(0xFFDC2626)
val FinDWarning = Color(0xFFD97706)
val FinDTextPrimary = Color(0xFF0F172A)
val FinDTextSecondary = Color(0xFF64748B)
val FinDBorder = Color(0xFFE2E8F0)

val NavyDark = FinDNavyPrimary
val NavySurface = Color(0xFF1E293B)
val NavyLight = Color(0xFF334155)

val EmeraldPrimary = Color(0xFF10B981)
val EmeraldDark = FinDEmeraldAccent
val EmeraldLight = Color(0xFF34D399)

val SlateBackground = FinDBackground
val CardBackground = FinDSurface
val TextPrimary = FinDTextPrimary
val TextSecondary = FinDTextSecondary
val TextMuted = Color(0xFF94A3B8)
val DividerColor = FinDBorder

val ErrorRed = Color(0xFFEF4444)
val ErrorRedLight = Color(0xFFFEE2E2)
val WarningAmber = Color(0xFFF59E0B)
val SuccessGreen = Color(0xFF10B981)

// Shimmer gradient colors
val ShimmerBase = Color(0xFFE2E8F0)
val ShimmerHighlight = Color(0xFFF8FAFC)

// Toast colors
val ToastSuccessBg = Color(0xFFECFDF5)
val ToastErrorBg = Color(0xFFFEF2F2)
val ToastWarningBg = Color(0xFFFFFBEB)
