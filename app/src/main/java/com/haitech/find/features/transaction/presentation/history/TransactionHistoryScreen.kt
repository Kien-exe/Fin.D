package com.haitech.find.features.transaction.presentation.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.features.transaction.domain.contract.TransactionDirection
import com.haitech.find.features.transaction.domain.contract.TransactionItem
import com.haitech.find.features.transaction.domain.contract.TransactionType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TransactionHistoryScreen(
    accountId: String? = null,
    viewModel: TransactionHistoryViewModel = hiltViewModel(),
) {
    LaunchedEffect(accountId) { viewModel.initFilter(accountId) }

    val uiState by viewModel.uiState.collectAsState()
    val filter by viewModel.filter.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val hasMore by viewModel.hasMore.collectAsState()
    val listState = rememberLazyListState()

    // Kích hoạt phân trang khi cuộn tới 3 phần tử cuối cùng
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val total = listState.layoutInfo.totalItemsCount
            total > 0 && lastVisible >= total - 3
        }
    }
    LaunchedEffect(shouldLoadMore, hasMore, isLoadingMore) {
        if (shouldLoadMore && hasMore && !isLoadingMore) {
            viewModel.loadNextPage()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Bộ lọc nhanh theo loại giao dịch
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = filter.type == null,
                    onClick = { viewModel.onSelectType(null) },
                    label = { Text("Tất cả") },
                )
            }
            items(TransactionType.entries.toList()) { type ->
                FilterChip(
                    selected = filter.type == type,
                    onClick = { viewModel.onSelectType(type) },
                    label = { Text(typeHistoryLabel(type)) },
                )
            }
        }

        FinDStateHandler(
            state = uiState,
            onRetry = viewModel::refresh,
            onEmptyAction = viewModel::clearFilters,
            loadingContent = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    repeat(6) { ShimmerBox(Modifier.fillMaxWidth().height(68.dp)) }
                }
            },
            successContent = { transactions ->
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(transactions, key = { it.id }) { tx ->
                        TransactionRow(tx = tx)
                        HorizontalDivider()
                    }
                    if (isLoadingMore) {
                        item { ShimmerBox(Modifier.fillMaxWidth().height(64.dp)) }
                    }
                }
            },
        )
    }
}

@Composable
private fun TransactionRow(tx: TransactionItem) {
    val dateStr =
        remember(tx.createdAtEpochMs) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")).format(Date(tx.createdAtEpochMs))
        }
    val isCredit = tx.direction == TransactionDirection.CREDIT
    val prefix = if (isCredit) "+" else "-"
    val amountColor = if (isCredit) FinDEmeraldAccent else MaterialTheme.colorScheme.error

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = tx.counterpartyName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = "${typeHistoryLabel(tx.type)} • $dateStr", style = FinDNumericStyles.MetaNumber)
        }
        Text(
            text = "$prefix${tx.amount.formatVnd()}",
            style = FinDNumericStyles.AmountMedium,
            color = amountColor,
        )
    }
}

private fun typeHistoryLabel(type: TransactionType): String =
    when (type) {
        TransactionType.DEPOSIT -> "Nạp tiền"
        TransactionType.WITHDRAW -> "Rút tiền"
        TransactionType.INTERNAL_TRANSFER -> "Chuyển nội bộ"
        TransactionType.EXTERNAL_TRANSFER -> "Chuyển ngoài"
        TransactionType.UTILITY_BILL -> "Hóa đơn"
        TransactionType.PHONE_TOPUP -> "Nạp thẻ"
        TransactionType.BOOKING_ECOMMERCE -> "Đặt hàng"
    }
