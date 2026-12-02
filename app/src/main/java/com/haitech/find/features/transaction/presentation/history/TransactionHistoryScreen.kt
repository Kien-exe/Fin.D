package com.haitech.find.features.transaction.presentation.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.transaction.domain.contract.TransactionDirection
import com.haitech.find.features.transaction.domain.contract.TransactionItem
import com.haitech.find.features.transaction.domain.contract.TransactionType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lịch sử giao dịch: filter theo loại (chip Neo-Brutalism), phân trang khi cuộn,
 * đầy đủ 4 trạng thái Loading / Empty / Error / Success qua [FinDStateHandler].
 *
 * Signature + luồng dữ liệu (ViewModel) được giữ nguyên.
 */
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
    val finD = LocalFinDColors.current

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

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Bộ lọc nhanh theo loại giao dịch
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    NeoFilterChip(
                        label = "Tất cả",
                        selected = filter.type == null,
                        onClick = { viewModel.onSelectType(null) },
                    )
                }
                items(TransactionType.entries.toList()) { type ->
                    NeoFilterChip(
                        label = typeHistoryLabel(type),
                        selected = filter.type == type,
                        onClick = { viewModel.onSelectType(type) },
                    )
                }
            }

            FinDStateHandler(
                state = uiState,
                onRetry = viewModel::refresh,
                onEmptyAction = viewModel::clearFilters,
                loadingContent = {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        repeat(6) { ShimmerBox(Modifier.fillMaxWidth().height(68.dp)) }
                    }
                },
                successContent = { transactions ->
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(transactions, key = { it.id }) { tx ->
                            TransactionRow(tx = tx)
                        }
                        if (isLoadingMore) {
                            item { ShimmerBox(Modifier.fillMaxWidth().height(64.dp)) }
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun NeoFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    val shape = RoundedCornerShape(FinDRadii.Button)
    Box(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(if (selected) finD.primary else finD.surface)
                .border(FinDBrutal.BorderWidth, finD.border, shape)
                .clickable { onClick() }
                .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (selected) finD.onPrimary else finD.text,
        )
    }
}

@Composable
private fun TransactionRow(tx: TransactionItem) {
    val finD = LocalFinDColors.current
    val dateStr =
        remember(tx.createdAtEpochMs) {
            SimpleDateFormat("dd/MM/yyyy • HH:mm", Locale("vi", "VN")).format(Date(tx.createdAtEpochMs))
        }
    val isCredit = tx.direction == TransactionDirection.CREDIT
    val prefix = if (isCredit) "+" else "-"
    val amountColor = if (isCredit) finD.successText else finD.error
    val boxColor = if (isCredit) finD.accentMint else finD.accentCoral

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.CardSmall,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffsetSmall,
                )
                .padding(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(FinDRadii.IconBox))
                        .background(boxColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FinDIcons.SwapVertical,
                    contentDescription = null,
                    tint = finD.text,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = tx.counterpartyName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = finD.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${typeHistoryLabel(tx.type)} • $dateStr",
                    style = FinDNumericStyles.MetaNumber,
                    color = finD.textMuted,
                )
            }
            Text(
                text = "$prefix${tx.amount.formatVnd()}",
                style = FinDNumericStyles.AmountMedium,
                color = amountColor,
            )
        }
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
