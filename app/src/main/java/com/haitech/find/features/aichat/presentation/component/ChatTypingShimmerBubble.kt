package com.haitech.find.features.aichat.presentation.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors

/**
 * Typing indicator của AI — 2 thanh ShimmerBox (shimmer 1000ms cycle) trên bề mặt Neo-Brutalism
 * (viền nét dày + bóng cứng). TUYỆT ĐỐI không dùng CircularProgressIndicator/Spinner theo chuẩn Fin.D.
 */
@Composable
fun ChatTypingShimmerBubble(modifier: Modifier = Modifier) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            modifier
                .widthIn(max = 220.dp)
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffsetSmall,
                )
                .padding(12.dp)
                .semantics { contentDescription = "Trợ lý AI đang nhập câu trả lời" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShimmerBox(modifier = Modifier.width(120.dp).height(14.dp))
        ShimmerBox(modifier = Modifier.width(48.dp).height(14.dp))
    }
}
