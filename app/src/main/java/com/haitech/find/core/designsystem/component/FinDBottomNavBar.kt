package com.haitech.find.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors

/**
 * Bottom Navigation Bar cho Customer — 5 tab.
 * Dùng chung được cho cả Customer (5 tab) và Officer (3 tab).
 */
data class FinDNavItem(
    val route: String,
    val title: String,
    val icon: ImageVector,
)

/**
 * Thanh điều hướng đáy Neo-Brutalism: nền giấy, viền trên đậm và tab đang chọn dạng badge vàng.
 * Insets đáy được giữ lại để nội dung không chạm vùng system navigation.
 *
 * Signature được giữ nguyên để không phá vỡ các màn hình hiện tại.
 */
@Composable
fun FinDBottomNavBar(
    items: List<FinDNavItem>,
    selectedRoute: String,
    onItemSelected: (FinDNavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .background(finD.surface)
                .drawBehind {
                    val stroke = FinDBrutal.BorderWidth.toPx()
                    drawLine(
                        color = finD.border,
                        start = Offset(0f, stroke / 2f),
                        end = Offset(size.width, stroke / 2f),
                        strokeWidth = stroke,
                    )
                }
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEach { item ->
            val isSelected = item.route == selectedRoute
            val interactionSource = remember(item.route) { MutableInteractionSource() }
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 2.dp)
                        .heightIn(min = 48.dp)
                        .then(
                            if (isSelected) {
                                Modifier.neoBrutalistSurface(
                                    backgroundColor = finD.accentSoft,
                                    borderColor = finD.border,
                                    shadowColor = Color.Transparent,
                                    cornerRadius = FinDRadii.Switch,
                                    borderWidth = FinDBrutal.BadgeBorderWidth,
                                    shadowOffset = 0.dp,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .clip(RoundedCornerShape(FinDRadii.CardSmall))
                        .semantics { selected = isSelected }
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                        ) { onItemSelected(item) }
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = finD.text,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = finD.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
