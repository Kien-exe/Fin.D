package com.haitech.find.core.designsystem.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Bán kính bo góc chuẩn Neo-Brutalism v3 — trích 1:1 từ CSS trong `change ui.html`:
 *  - 10.dp → `.nb-card`
 *  - 8.dp  → `.nb-card-sm`, `.nb-btn-primary/surface/danger`, `.nb-icon-box`
 *  - 12.dp → `.nb-hero-card`
 *  - 6.dp  → `.nb-input`, `.nb-switch`
 *  - 4.dp  → `.nb-badge`
 */
object FinDRadii {
    val Card = 10.dp
    val CardSmall = 8.dp
    val HeroCard = 12.dp
    val Input = 6.dp
    val Button = 8.dp
    val IconBox = 8.dp
    val Badge = 4.dp
    val Switch = 6.dp
}

/**
 * Độ dày viền & độ lệch bóng cứng — đặc trưng Neo-Brutalism.
 * Bóng cứng KHÔNG blur (blur-radius = 0) nên tuyệt đối không dùng elevation/blur của M3.
 */
object FinDBrutal {
    val BorderWidth = 2.dp
    val BadgeBorderWidth = 1.5.dp
    val ShadowOffset = 4.dp
    val ShadowOffsetSmall = 3.dp
    val PressOffset = 3.dp
}

/** Shapes M3 — ánh xạ sang thang bo góc Neo-Brutalism. */
val FinDShapes =
    Shapes(
        small = RoundedCornerShape(FinDRadii.CardSmall),
        medium = RoundedCornerShape(FinDRadii.Card),
        large = RoundedCornerShape(FinDRadii.HeroCard),
        extraLarge = RoundedCornerShape(16.dp),
    )
