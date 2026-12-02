package com.haitech.find.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haitech.find.R
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.core.settings.AppLanguage
import com.haitech.find.core.settings.AppSettingsState
import com.haitech.find.core.settings.LocalAppSettings
import com.haitech.find.core.settings.ThemeMode

/**
 * Card "Cài đặt ứng dụng" (Neo-Brutalism): đổi Giao diện (Sáng/Tối) và Ngôn ngữ (VI/EN).
 *
 * Đọc trạng thái + hành động từ [LocalAppSettings] nên không phụ thuộc ViewModel nghiệp vụ.
 */
@Composable
fun FinDAppSettingsCard(modifier: Modifier = Modifier) {
    val finD = LocalFinDColors.current
    val settings = LocalAppSettings.current
    val isDarkSelected = settings.isDarkSelection(isSystemInDarkTheme())

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(FinDRadii.IconBox))
                        .background(finD.accentSky)
                        .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.IconBox)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FinDIcons.Globe,
                    contentDescription = null,
                    tint = finD.text,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = stringResource(R.string.settings_title).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Black,
                color = finD.text,
            )
        }

        SettingsRow(label = stringResource(R.string.settings_appearance)) {
            SettingsSegment(
                text = stringResource(R.string.settings_theme_light),
                icon = FinDIcons.Sun,
                selected = !isDarkSelected,
                onClick = { settings.onThemeModeChange(ThemeMode.LIGHT) },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            SettingsSegment(
                text = stringResource(R.string.settings_theme_dark),
                icon = FinDIcons.Moon,
                selected = isDarkSelected,
                onClick = { settings.onThemeModeChange(ThemeMode.DARK) },
                modifier = Modifier.weight(1f),
            )
        }

        SettingsRow(label = stringResource(R.string.settings_language)) {
            SettingsSegment(
                text = stringResource(R.string.settings_language_vi),
                selected = settings.language == AppLanguage.VIETNAMESE,
                onClick = { settings.onLanguageChange(AppLanguage.VIETNAMESE) },
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(8.dp))
            SettingsSegment(
                text = stringResource(R.string.settings_language_en),
                selected = settings.language == AppLanguage.ENGLISH,
                onClick = { settings.onLanguageChange(AppLanguage.ENGLISH) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** Nút đổi nhanh trên TopBar Officer: gạt Sáng/Tối + gạt VI/EN. */
@Composable
fun FinDQuickSettingsActions(tint: Color = Color.White) {
    val settings = LocalAppSettings.current
    val isDark = settings.isDarkSelection(isSystemInDarkTheme())
    val nextMode = if (isDark) ThemeMode.LIGHT else ThemeMode.DARK

    QuickSettingChip(
        text = if (isDark) stringResource(R.string.settings_theme_dark) else stringResource(R.string.settings_theme_light),
        icon = if (isDark) FinDIcons.Moon else FinDIcons.Sun,
        tint = tint,
        onClick = { settings.onThemeModeChange(nextMode) },
    )
    Spacer(modifier = Modifier.width(8.dp))
    QuickSettingChip(
        text = if (settings.language == AppLanguage.VIETNAMESE) "VI" else "EN",
        icon = FinDIcons.Globe,
        tint = tint,
        onClick = {
            settings.onLanguageChange(
                if (settings.language == AppLanguage.VIETNAMESE) AppLanguage.ENGLISH else AppLanguage.VIETNAMESE,
            )
        },
    )
}

@Composable
private fun QuickSettingChip(
    text: String,
    icon: ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(FinDRadii.CardSmall))
                .background(finD.heroBg)
                .border(FinDBrutal.BorderWidth, tint.copy(alpha = 0.5f), RoundedCornerShape(FinDRadii.CardSmall))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = tint,
        )
    }
}

@Composable
private fun SettingsRow(
    label: String,
    content: @Composable RowScope.() -> Unit,
) {
    val finD = LocalFinDColors.current
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = finD.textMuted,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

@Composable
private fun SettingsSegment(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(FinDRadii.Input))
                .background(if (selected) finD.primary else finD.surface)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Input))
                .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) finD.onPrimary else finD.text,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.ExtraBold,
            color = if (selected) finD.onPrimary else finD.text,
        )
    }
}

/** Quy đổi lựa chọn hiển thị: `SYSTEM` phản ánh đúng chế độ hệ thống đang áp dụng. */
private fun AppSettingsState.isDarkSelection(systemDark: Boolean): Boolean =
    when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }
