package com.haitech.find.features.account.presentation.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDBalanceCard
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.features.account.presentation.AccountDetailViewModel
import com.haitech.find.features.transaction.domain.contract.TransactionDirection
import com.haitech.find.features.transaction.domain.contract.TransactionItem
import com.haitech.find.features.transaction.domain.contract.TransactionType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Chi tiết tài khoản CHECKING realtime: số dư tức thì (Firestore listener),
 * nút Nạp/Rút, danh sách giao dịch gần đây cập nhật real-time.
 */
@Composable
fun CheckingDetailScreen(
    accountId: String,
    onNavigateDepositWithdraw: (String, TransactionType) -> Unit,
    onNavigateHistory: (String) -> Unit,
    onNavigateGatewayTopUp: () -> Unit,
    viewModel: AccountDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(accountId) { viewModel.observeAccountAndRecentHistory(accountId) }
    val uiState by viewModel.detailWithHistoryState.collectAsState()

    FinDStateHandler(
        state = uiState,
        onRetry = { viewModel.observeAccountAndRecentHistory(accountId) },
        loadingContent = {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShimmerBox(Modifier.fillMaxWidth().height(150.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShimmerBox(Modifier.weight(1f).height(52.dp))
                    ShimmerBox(Modifier.weight(1f).height(52.dp))
                }
                repeat(4) { ShimmerBox(Modifier.fillMaxWidth().height(64.dp)) }
            }
        },
        successContent = { data ->
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    FinDBalanceCard(
                        accountNumber = data.account.accountNumber,
                        accountTypeLabel = "Tài khoản thanh toán (Checking)",
                        balance = data.account.balance.amountVnd,
                        initialVisible = true,
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FinDButton(
                            text = "Nạp tiền",
                            onClick = {
                                onNavigateDepositWithdraw(data.account.id, TransactionType.DEPOSIT)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = {
                                onNavigateDepositWithdraw(data.account.id, TransactionType.WITHDRAW)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).height(52.dp),
                        ) {
                            Text("Rút tiền", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                item {
                    OutlinedButton(
                        onClick = onNavigateGatewayTopUp,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Text("Nạp qua cổng thanh toán", style = MaterialTheme.typography.titleMedium)
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Giao dịch gần đây (Realtime)", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { onNavigateHistory(data.account.id) }) {
                            Text("Xem tất cả")
                        }
                    }
                }

                if (data.recentTransactions.isEmpty()) {
                    item {
                        Text(
                            text = "Chưa có giao dịch nào trên tài khoản này.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                } else {
                    items(data.recentTransactions, key = { it.id }) { tx ->
                        RealtimeTxRow(tx = tx)
                        HorizontalDivider()
                    }
                }
            }
        },
    )
}

@Composable
private fun RealtimeTxRow(tx: TransactionItem) {
    val dateStr =
        remember(tx.createdAtEpochMs) {
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")).format(Date(tx.createdAtEpochMs))
        }
    val isCredit = tx.direction == TransactionDirection.CREDIT
    val prefix = if (isCredit) "+" else "-"
    val color = if (isCredit) FinDEmeraldAccent else MaterialTheme.colorScheme.error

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
            Text(text = dateStr, style = FinDNumericStyles.MetaNumber)
        }
        Text(
            text = "$prefix${tx.amount.formatVnd()}",
            style = FinDNumericStyles.AmountMedium,
            color = color,
        )
    }
}
