package com.haitech.find.features.transfer.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDOfflineBanner
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.features.transfer.domain.contract.RecentRecipient

/**
 * Màn Chuyển tiền: chọn nguồn, tab Nội bộ/Liên NH, danh bạ gần đây,
 * tra cứu tên chủ TK (debounce 400ms + Shimmer), nhập tiền & nội dung.
 */
@Composable
fun TransferScreen(
    onNavigateToConfirm: () -> Unit,
    viewModel: TransferViewModel = hiltViewModel(),
) {
    LaunchedEffect(Unit) { viewModel.init() }
    val uiState by viewModel.uiState.collectAsState()

    Column(modifier = Modifier.fillMaxSize()) {
        FinDOfflineBanner(
            isOffline = uiState.isOffline,
            onRetry = viewModel::retryLoadInitialData,
        )

        FinDStateHandler(
            state = uiState.accountsState,
            onRetry = viewModel::retryLoadInitialData,
            loadingContent = {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShimmerBox(Modifier.fillMaxWidth().height(92.dp))
                    ShimmerBox(Modifier.fillMaxWidth().height(48.dp))
                    ShimmerBox(Modifier.fillMaxWidth().height(56.dp))
                    ShimmerBox(Modifier.fillMaxWidth().height(56.dp))
                }
            },
            successContent = { accounts ->
                val selectedSource = uiState.selectedSourceAccount ?: accounts.first()
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // 1. Tài khoản nguồn
                    Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Từ tài khoản nguồn", style = MaterialTheme.typography.labelSmall)
                            accounts.forEach { account ->
                                FilterChip(
                                    selected = selectedSource.id == account.id,
                                    onClick = { viewModel.onSelectSourceAccount(account) },
                                    label = {
                                        Text(
                                            "${account.type.name} • ${account.accountNumber} — ${account.balance.formatVnd()}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    // 2. Loại chuyển tiền
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = uiState.isInternalTransfer,
                            onClick = { viewModel.onSelectTransferMode(isInternal = true) },
                            label = { Text("Nội bộ Fin.D") },
                            modifier = Modifier.weight(1f),
                        )
                        FilterChip(
                            selected = !uiState.isInternalTransfer,
                            onClick = { viewModel.onSelectTransferMode(isInternal = false) },
                            label = { Text("Liên ngân hàng") },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    // 2b. Chọn ngân hàng nhận (chỉ khi liên ngân hàng)
                    if (!uiState.isInternalTransfer && uiState.supportedBanks.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.supportedBanks, key = { it.code }) { bank ->
                                FilterChip(
                                    selected = uiState.selectedBankCode == bank.code,
                                    onClick = { viewModel.onSelectBank(bank) },
                                    label = { Text(bank.shortName) },
                                )
                            }
                        }
                    }

                    // 3. Danh bạ gần đây
                    if (uiState.recentRecipients.isNotEmpty()) {
                        Text("Người nhận gần đây", style = MaterialTheme.typography.titleMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(uiState.recentRecipients, key = { it.id }) { recipient ->
                                RecentRecipientChip(
                                    recipient = recipient,
                                    onClick = { viewModel.onSelectRecentRecipient(recipient) },
                                )
                            }
                        }
                    }

                    // 4. Số tài khoản nhận + tra cứu tên chủ TK
                    FinDTextField(
                        value = uiState.recipientAccountNumber,
                        onValueChange = viewModel::onRecipientAccountChange,
                        label =
                            if (uiState.isInternalTransfer) {
                                "Số tài khoản Fin.D"
                            } else {
                                "Số tài khoản ngân hàng nhận"
                            },
                        errorMessage = uiState.recipientError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )

                    when {
                        uiState.isLookingUpRecipient -> ShimmerBox(Modifier.fillMaxWidth().height(40.dp))
                        uiState.resolvedRecipientName != null ->
                            Surface(
                                color = FinDEmeraldAccent.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Chủ tài khoản: ${uiState.resolvedRecipientName}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FinDEmeraldAccent,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                    }

                    // 5. Số tiền & nội dung
                    FinDTextField(
                        value = uiState.amountInput,
                        onValueChange = viewModel::onAmountChange,
                        label = "Số tiền chuyển (VND)",
                        errorMessage = uiState.amountError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    FinDTextField(
                        value = uiState.note,
                        onValueChange = viewModel::onNoteChange,
                        label = "Nội dung chuyển tiền",
                    )

                    FinDButton(
                        text = "Tiếp tục",
                        enabled =
                            !uiState.isOffline &&
                                uiState.resolvedRecipientName != null &&
                                !uiState.isLookingUpRecipient &&
                                !uiState.isSubmitting,
                        onClick = {
                            if (viewModel.validateBeforeConfirm()) {
                                onNavigateToConfirm()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
        )
    }
}

@Composable
private fun RecentRecipientChip(
    recipient: RecentRecipient,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        tonalElevation = 2.dp,
        modifier =
            Modifier
                .width(156.dp)
                .clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = recipient.accountName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = recipient.bankShortName, style = MaterialTheme.typography.labelSmall)
            Text(text = recipient.accountNumber, style = FinDNumericStyles.MetaNumber, maxLines = 1)
        }
    }
}
