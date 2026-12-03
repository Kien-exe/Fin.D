package com.haitech.find.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import java.text.NumberFormat
import java.util.Locale

/**
 * Thẻ hero "Tổng tài sản" Neo-Brutalism: nền Navy phẳng + viền 2.dp + bóng Cobalt 4.dp
 * (chuyển thể từ `.nb-hero-card`). Signature được giữ nguyên.
 */
@Composable
fun FinDBalanceCard(
    accountNumber: String,
    accountTypeLabel: String,
    balance: Long,
    modifier: Modifier = Modifier,
    initialVisible: Boolean = false,
    subtitle: String? = null,
) {
    val finD = LocalFinDColors.current
    var isVisible by remember { mutableStateOf(initialVisible) }
    val formatter = remember { NumberFormat.getNumberInstance(Locale("vi", "VN")) }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.assetCardBg,
                    borderColor = finD.heroBorder,
                    shadowColor = finD.assetCardShadow,
                    cornerRadius = FinDRadii.HeroCard,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .padding(20.dp),
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = accountTypeLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = finD.heroMuted,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = accountNumber,
                        style = FinDNumericStyles.MetaNumber,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                Box(
                    modifier =
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(FinDRadii.IconBox))
                            .background(Color.White.copy(alpha = 0.1f))
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(FinDRadii.IconBox),
                            )
                            .clickable { isVisible = !isVisible },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isVisible) FinDIcons.Eye else FinDIcons.EyeOff,
                        contentDescription = if (isVisible) "Ẩn số dư" else "Hiện số dư",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Tổng số dư khả dụng",
                style = MaterialTheme.typography.labelSmall,
                color = finD.heroMuted,
            )

            Spacer(modifier = Modifier.height(4.dp))

            AnimatedContent(
                targetState = isVisible,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "balance_anim",
            ) { visible ->
                if (visible) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = formatter.format(balance),
                            style = FinDNumericStyles.HeroBalance,
                            color = Color.White,
                        )
                        Text(
                            text = " VND",
                            style = MaterialTheme.typography.titleMedium,
                            color = finD.success,
                            modifier = Modifier.padding(bottom = 4.dp, start = 4.dp),
                        )
                    }
                } else {
                    Text(
                        text = "••••••••••• VND",
                        style = FinDNumericStyles.HeroBalance,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }
            }

            if (subtitle != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = subtitle,
                    style = FinDNumericStyles.MetaNumber,
                    color = finD.heroMuted,
                )
            }
        }
    }
}
