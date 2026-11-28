package com.haitech.find.core.designsystem.component

import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.haitech.find.core.designsystem.theme.EmeraldPrimary
import com.haitech.find.core.designsystem.theme.NavyDark

/**
 * Bottom Navigation Bar cho Customer — 5 tab.
 * Dùng chung được cho cả Customer (5 tab) và Officer (3 tab).
 */
data class FinDNavItem(
    val route: String,
    val title: String,
    val icon: ImageVector,
)

@Composable
fun FinDBottomNavBar(
    items: List<FinDNavItem>,
    selectedRoute: String,
    onItemSelected: (FinDNavItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavigationBar(
        containerColor = NavyDark,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier,
    ) {
        items.forEach { item ->
            val isSelected = item.route == selectedRoute
            NavigationBarItem(
                selected = isSelected,
                onClick = { onItemSelected(item) },
                icon = { Icon(item.icon, contentDescription = item.title) },
                label = { Text(item.title, style = MaterialTheme.typography.labelSmall) },
                colors =
                    NavigationBarItemDefaults.colors(
                        selectedIconColor = NavyDark,
                        selectedTextColor = EmeraldPrimary,
                        indicatorColor = EmeraldPrimary,
                        unselectedIconColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
                        unselectedTextColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f),
                    ),
            )
        }
    }
}
