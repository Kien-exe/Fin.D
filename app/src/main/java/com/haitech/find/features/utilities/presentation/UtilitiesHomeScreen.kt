package com.haitech.find.features.utilities.presentation

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haitech.find.R
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDColors
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.utilities.domain.contract.UtilityCategory

/**
 * Màn Tiện ích — lưới 7 danh mục Neo-Brutalism (SCREEN 5) + ô tìm kiếm lọc danh mục.
 * Số danh mục/tên hiển thị bám theo `change ui.html`; nhãn nghiệp vụ trong contract giữ nguyên.
 */
@Composable
fun UtilitiesHomeScreen(
    onSelectCategory: (UtilityCategory) -> Unit,
    onNavigateTransfer: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }

    val categories =
        remember(query, context) {
            val keyword = query.trim().lowercase()
            if (keyword.isEmpty()) {
                UtilityCategory.entries.toList()
            } else {
                UtilityCategory.entries.filter { it.searchText(context).contains(keyword) }
            }
        }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.utilities_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = finD.text,
                )
                Text(
                    text = stringResource(R.string.utilities_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = finD.textMuted,
                )
                FinDTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = stringResource(R.string.utilities_search_label),
                    placeholder = stringResource(R.string.utilities_search_placeholder),
                    trailingIcon = {
                        Icon(
                            imageVector = FinDIcons.Search,
                            contentDescription = stringResource(R.string.utilities_search_label),
                            tint = finD.textMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "transfer_shortcut", span = { GridItemSpan(maxLineSpan) }) {
                    TransferShortcutCard(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onNavigateTransfer()
                        },
                    )
                }

                if (categories.isEmpty()) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        UtilitiesEmptyState()
                    }
                } else {
                    categories.forEach { category ->
                        item(
                            key = category.name,
                            span = {
                                if (category == UtilityCategory.ECOMMERCE) {
                                    GridItemSpan(maxLineSpan)
                                } else {
                                    GridItemSpan(1)
                                }
                            },
                        ) {
                            val onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectCategory(category)
                            }
                            if (category == UtilityCategory.ECOMMERCE) {
                                EcommerceCategoryCard(category = category, onClick = onClick)
                            } else {
                                UtilityCategoryCard(category = category, onClick = onClick)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Lối tắt "Chuyển tiền" — tab gộp "Chuyển tiền & Tiện ích". */
@Composable
private fun TransferShortcutCard(onClick: () -> Unit) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .neoBrutalistSurface(
                    backgroundColor = finD.assetCardBg,
                    borderColor = finD.heroBorder,
                    shadowColor = finD.assetCardShadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .clip(RoundedCornerShape(FinDRadii.Card))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CategoryIconBox(icon = FinDIcons.SwapVertical, boxColor = finD.accentBlue, size = 44.dp, iconSize = 22.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.utilities_transfer_shortcut),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                color = finD.onPrimary,
            )
            Text(
                text = stringResource(R.string.utilities_transfer_shortcut_subtitle),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = finD.heroMuted,
            )
        }
        Icon(
            imageVector = FinDIcons.ArrowRight,
            contentDescription = null,
            tint = finD.onPrimary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun UtilityCategoryCard(
    category: UtilityCategory,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 104.dp)
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .clip(RoundedCornerShape(FinDRadii.Card))
                .clickable(onClick = onClick)
                .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        CategoryIconBox(icon = category.icon(), boxColor = category.boxColor(finD))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = category.displayTitle(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Black,
                color = finD.text,
            )
            Text(
                text = category.displaySubtitle(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = finD.textMuted,
            )
        }
    }
}

/** "Mua sắm / TMĐT" — thẻ toàn chiều rộng kèm badge "MỚI". */
@Composable
private fun EcommerceCategoryCard(
    category: UtilityCategory,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 80.dp)
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .clip(RoundedCornerShape(FinDRadii.Card))
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CategoryIconBox(icon = category.icon(), boxColor = category.boxColor(finD), size = 40.dp, iconSize = 20.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = category.displayTitle(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = finD.text,
                )
                NewBadge()
            }
            Text(
                text = category.displaySubtitle(),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = finD.textMuted,
            )
        }
        Icon(
            imageVector = FinDIcons.ArrowRight,
            contentDescription = null,
            tint = finD.text,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun CategoryIconBox(
    icon: ImageVector,
    boxColor: Color,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .size(size)
                .neoBrutalistSurface(
                    backgroundColor = boxColor,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.IconBox,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffsetSmall,
                ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = finD.text,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun NewBadge() {
    val finD = LocalFinDColors.current
    val shape = RoundedCornerShape(FinDRadii.Badge)
    Box(
        modifier =
            Modifier
                .clip(shape)
                .background(finD.accentSoft)
                .border(FinDBrutal.BadgeBorderWidth, finD.border, shape)
                .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = stringResource(R.string.utilities_badge_new),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
    }
}

@Composable
private fun UtilitiesEmptyState() {
    val finD = LocalFinDColors.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = FinDIcons.Search,
            contentDescription = stringResource(R.string.utilities_empty_icon_desc),
            tint = finD.textMuted,
            modifier = Modifier.size(48.dp),
        )
        Text(
            text = stringResource(R.string.utilities_empty_title),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = finD.textMuted,
        )
    }
}

/** Tiêu đề hiển thị theo design SCREEN 5 (khác nhãn nghiệp vụ trong contract). */
@Composable
internal fun UtilityCategory.displayTitle(): String = stringResource(titleRes())

@Composable
private fun UtilityCategory.displaySubtitle(): String = stringResource(subtitleRes())

private fun UtilityCategory.searchText(context: Context): String =
    "${context.getString(titleRes())} ${context.getString(subtitleRes())} $name $title".lowercase()

private fun UtilityCategory.titleRes(): Int =
    when (this) {
        UtilityCategory.MOBILE_TOPUP -> R.string.utilities_cat_mobile_topup_title
        UtilityCategory.ELECTRICITY -> R.string.utilities_cat_electricity_title
        UtilityCategory.WATER -> R.string.utilities_cat_water_title
        UtilityCategory.FLIGHT_TICKET -> R.string.utilities_cat_flight_title
        UtilityCategory.HOTEL_BOOKING -> R.string.utilities_cat_hotel_title
        UtilityCategory.MOVIE_TICKET -> R.string.utilities_cat_movie_title
        UtilityCategory.ECOMMERCE -> R.string.utilities_cat_ecommerce_title
    }

private fun UtilityCategory.subtitleRes(): Int =
    when (this) {
        UtilityCategory.MOBILE_TOPUP -> R.string.utilities_cat_mobile_topup_subtitle
        UtilityCategory.ELECTRICITY -> R.string.utilities_cat_electricity_subtitle
        UtilityCategory.WATER -> R.string.utilities_cat_water_subtitle
        UtilityCategory.FLIGHT_TICKET -> R.string.utilities_cat_flight_subtitle
        UtilityCategory.HOTEL_BOOKING -> R.string.utilities_cat_hotel_subtitle
        UtilityCategory.MOVIE_TICKET -> R.string.utilities_cat_movie_subtitle
        UtilityCategory.ECOMMERCE -> R.string.utilities_cat_ecommerce_subtitle
    }

private fun UtilityCategory.icon(): ImageVector =
    when (this) {
        UtilityCategory.MOBILE_TOPUP -> FinDIcons.Smartphone
        UtilityCategory.ELECTRICITY -> FinDIcons.Bolt
        UtilityCategory.WATER -> FinDIcons.WaterDrop
        UtilityCategory.FLIGHT_TICKET -> FinDIcons.Plane
        UtilityCategory.HOTEL_BOOKING -> FinDIcons.Hotel
        UtilityCategory.MOVIE_TICKET -> FinDIcons.Movie
        UtilityCategory.ECOMMERCE -> FinDIcons.ShoppingBag
    }

private fun UtilityCategory.boxColor(finD: FinDColors): Color =
    when (this) {
        UtilityCategory.MOBILE_TOPUP -> finD.accentBlue
        UtilityCategory.ELECTRICITY -> finD.accentSoft
        UtilityCategory.WATER -> finD.accentSky
        UtilityCategory.FLIGHT_TICKET -> finD.accentIndigo
        UtilityCategory.HOTEL_BOOKING -> finD.accentGreen
        UtilityCategory.MOVIE_TICKET -> finD.accentCoral
        UtilityCategory.ECOMMERCE -> finD.accentMint
    }
