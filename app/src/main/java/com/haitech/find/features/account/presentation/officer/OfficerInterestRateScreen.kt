package com.haitech.find.features.account.presentation.officer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.features.account.domain.contract.BankAccount
import java.util.Locale

/**
 * Officer — Data Table lãi suất SAVING: Sticky Header + Truncation/Tooltip + Bulk Checkbox.
 * KHÔNG lồng Scaffold (đã nằm trong OfficerScaffold).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OfficerInterestRateScreen(viewModel: OfficerInterestRateViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedIds by viewModel.selectedAccountIds.collectAsState()
    val isApplying by viewModel.isApplying.collectAsState()
    val feedback by viewModel.feedback.collectAsState()
    var showEditDialog by remember { mutableStateOf(false) }
    var rateInput by remember { mutableStateOf("") }
    var rateError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(feedback) {
        if (feedback != null) viewModel.consumeFeedback()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Thanh Bulk Actions khi chọn >= 1 tài khoản Saving
            if (selectedIds.isNotEmpty()) {
                Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Đã chọn ${selectedIds.size} TK tiết kiệm",
                            style = FinDNumericStyles.BodyNumber,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { viewModel.clearSelection() }) { Text("Bỏ chọn") }
                            Button(
                                enabled = !isApplying,
                                onClick = {
                                    rateInput = ""
                                    rateError = null
                                    showEditDialog = true
                                },
                            ) { Text("Đổi lãi suất") }
                        }
                    }
                }
            }

            FinDStateHandler(
                state = uiState,
                onRetry = viewModel::loadSavingAccounts,
                loadingContent = {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(6) { ShimmerBox(Modifier.fillMaxWidth().height(56.dp)) }
                    }
                },
                successContent = { accounts ->
                    val allSelected = accounts.isNotEmpty() && selectedIds.size == accounts.size
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        // 1. STICKY HEADER
                        stickyHeader {
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = allSelected,
                                    onCheckedChange = { viewModel.toggleSelectAll(accounts) },
                                )
                                Text(
                                    "Số TK / Chủ TK",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1.4f),
                                )
                                Text(
                                    "Số dư / Lãi",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        items(accounts, key = { it.id }) { acc ->
                            SavingRateRow(
                                account = acc,
                                selected = acc.id in selectedIds,
                                onToggle = { viewModel.toggleSelect(acc.id) },
                                onClick = {
                                    viewModel.selectSingle(acc.id)
                                    rateInput = (acc.interestRatePercent ?: 0.0).toString()
                                    rateError = null
                                    showEditDialog = true
                                },
                            )
                            HorizontalDivider()
                        }
                    }
                },
            )
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { if (!isApplying) showEditDialog = false },
            title = { Text("Cập nhật lãi suất tiết kiệm") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Áp dụng cho ${selectedIds.size} tài khoản đã chọn",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    FinDTextField(
                        value = rateInput,
                        onValueChange = {
                            rateInput = it
                            rateError = null
                        },
                        label = "Lãi suất mới (%/năm, từ 0.0 đến 25.0)",
                        errorMessage = rateError,
                    )
                }
            },
            confirmButton = {
                FinDButton(
                    text = "Áp dụng",
                    enabled = !isApplying,
                    isLoading = isApplying,
                    onClick = {
                        val parsed = rateInput.toDoubleOrNull()
                        if (parsed == null || parsed < 0.0 || parsed > MAX_RATE_PERCENT) {
                            rateError = "Lãi suất phải nằm trong khoảng 0% – $MAX_RATE_PERCENT%/năm"
                        } else {
                            viewModel.applyNewRateToSelected(parsed)
                            showEditDialog = false
                        }
                    },
                )
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Hủy") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SavingRateRow(
    account: BankAccount,
    selected: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = selected, onCheckedChange = { onToggle() })

        // 2. TEXT TRUNCATION + TOOLTIP
        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = { PlainTooltip { Text("STK ${account.accountNumber} — UID: ${account.ownerId}") } },
            state = rememberTooltipState(),
            modifier = Modifier.weight(1.4f),
        ) {
            Column {
                Text(
                    account.accountNumber,
                    style = FinDNumericStyles.BodyNumber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "UID: ${account.ownerId}",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(account.balance.formatVnd(), style = FinDNumericStyles.MetaNumber, maxLines = 1)
            Text(
                text = String.format(Locale.US, "%.2f%%/năm", account.interestRatePercent ?: 0.0),
                style = FinDNumericStyles.AmountMedium,
                color = FinDEmeraldAccent,
            )
        }
    }
}

private const val MAX_RATE_PERCENT = 25.0
