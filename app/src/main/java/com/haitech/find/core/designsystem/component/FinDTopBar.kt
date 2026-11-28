package com.haitech.find.core.designsystem.component

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.haitech.find.core.designsystem.theme.NavyDark

/**
 * FinDTopBar — Center/Left TopAppBar chuẩn FinTech
 *
 * @param title Tiêu đề hiển thị
 * @param centerAligned true = CenterAligned (mặc định cho Customer), false = Left-aligned (Officer)
 * @param onNavigationClick Callback nút Back (null = ẩn nút)
 * @param actions Các action buttons phía phải (logout, notification, etc.)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinDTopBar(
    title: String,
    modifier: Modifier = Modifier,
    centerAligned: Boolean = true,
    onNavigationClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors =
        TopAppBarDefaults.topAppBarColors(
            containerColor = NavyDark,
            titleContentColor = MaterialTheme.colorScheme.onPrimary,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
            actionIconContentColor = MaterialTheme.colorScheme.onPrimary,
        )

    val navigationIcon: @Composable () -> Unit = {
        if (onNavigationClick != null) {
            IconButton(onClick = onNavigationClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                )
            }
        }
    }

    if (centerAligned) {
        CenterAlignedTopAppBar(
            title = { Text(text = title, style = MaterialTheme.typography.titleMedium) },
            navigationIcon = navigationIcon,
            actions = actions,
            colors = colors,
            modifier = modifier,
        )
    } else {
        TopAppBar(
            title = { Text(text = title, style = MaterialTheme.typography.titleMedium) },
            navigationIcon = navigationIcon,
            actions = actions,
            colors = colors,
            modifier = modifier,
        )
    }
}
