package com.haitech.find.features.account.presentation.detail

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDBalanceCard
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerAccountCard
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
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
 *
 * UI Neo-Brutalism (nền dot-field, hero card Navy, card bóng cứng, số JetBrains Mono).
 * Signature + luồng dữ liệu (ViewModel) được giữ nguyên.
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
    val finD = LocalFinDColors.current

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        FinDStateHandler(
            state = uiState,
            onRetry = { viewModel.observeAccountAndRecentHistory(accountId) },
            loadingContent = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ShimmerAccountCard()
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ShimmerBox(Modifier.weight(1f).height(52.dp))
                        ShimmerBox(Modifier.weight(1f).height(52.dp))
                    }
                    repeat(4) { ShimmerBox(Modifier.fillMaxWidth().height(72.dp)) }
                }
            },
            successContent = { data ->
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        FinDBalanceCard(
                            accountNumber = data.account.accountNumber,
                            accountTypeLabel = "Tài khoản thanh toán",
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
                            FinDButton(
                                text = "Rút tiền",
                                onClick = {
                                    onNavigateDepositWithdraw(data.account.id, TransactionType.WITHDRAW)
                                },
                                modifier = Modifier.weight(1f),
                                colors =
                                    ButtonDefaults.buttonColors(
                                        containerColor = finD.surface,
                                        contentColor = finD.text,
                                    ),
                            )
                        }
                    }

                    item {
                        FinDButton(
                            text = "Nạp qua cổng thanh toán",
                            onClick = onNavigateGatewayTopUp,
                            modifier = Modifier.fillMaxWidth(),
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = finD.accentBlue,
                                    contentColor = finD.text,
                                ),
                        )
                    }

                    item {
                        SectionHeaderRow(
                            title = "Giao dịch gần đây",
                            actionLabel = "Xem tất cả",
                            onAction = { onNavigateHistory(data.account.id) },
                        )
                    }

                    if (data.recentTransactions.isEmpty()) {
                        item { EmptyRecentCard() }
                    } else {
                        items(data.recentTransactions, key = { it.id }) { tx ->
                            AccountTxRow(tx = tx)
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
        Box(
            modifier =
                Modifier
                    .heightIn(min = 48.dp)
                    .clickable { onAction() }
                    .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = finD.primary,
            )
        }
    }
}

@Composable
private fun EmptyRecentCard() {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffset,
                )
                .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = FinDIcons.Inbox,
                contentDescription = null,
                tint = finD.textMuted,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Chưa có giao dịch nào trên tài khoản này.",
                style = MaterialTheme.typography.bodyMedium,
                color = finD.textMuted,
            )
        }
    }
}

@Composable
private fun AccountTxRow(tx: TransactionItem) {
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
                    text = dateStr,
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
