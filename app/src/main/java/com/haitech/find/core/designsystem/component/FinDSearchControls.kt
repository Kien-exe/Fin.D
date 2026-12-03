package com.haitech.find.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors

@Composable
fun FinDSearchSectionHeader(
    title: String,
    trailing: String,
    searchActive: Boolean,
    onToggleSearch: () -> Unit,
    searchContentDescription: String,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(FinDRadii.Button))
                        .background(if (searchActive) finD.primary else finD.surface)
                        .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Button))
                        .clickable(onClick = onToggleSearch)
                        .semantics { contentDescription = searchContentDescription },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FinDIcons.Search,
                    contentDescription = null,
                    tint = if (searchActive) finD.onPrimary else finD.text,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = finD.textMuted,
            )
        }
    }
}

@Composable
fun FinDSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    clearContentDescription: String,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    FinDTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        placeholder = placeholder,
        modifier = modifier,
        leadingIcon = {
            Icon(
                imageVector = FinDIcons.Search,
                contentDescription = null,
                tint = finD.textMuted,
                modifier = Modifier.size(20.dp),
            )
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                Box(
                    modifier =
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(FinDRadii.Badge))
                            .clickable(onClick = { onValueChange("") })
                            .semantics { contentDescription = clearContentDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = FinDIcons.Close,
                        contentDescription = null,
                        tint = finD.textMuted,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
    )
}
