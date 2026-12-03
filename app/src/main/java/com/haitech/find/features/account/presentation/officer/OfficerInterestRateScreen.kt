package com.haitech.find.features.account.presentation.officer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDSearchField
import com.haitech.find.core.designsystem.component.FinDSearchSectionHeader
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.component.ToastType
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.account.domain.contract.BankAccount
import java.text.Normalizer
import java.util.Locale

private const val MAX_RATE_PERCENT = 25.0
private const val RATE_SHIMMER_ROWS = 6

/**
 * Officer — Data Table lãi suất SAVING, bám SCREEN 7 trong `change ui.html`:
 * bảng nét dày với sticky header, checkbox chọn đơn/bulk và hộp thoại brutalist đổi lãi suất.
 *
 * Chỉ render nội dung (không lồng `Scaffold`) để nhúng an toàn vào `OfficerScaffold`.
 */
@Composable
fun OfficerInterestRateScreen(viewModel: OfficerInterestRateViewModel = hiltViewModel()) {
    val finD = LocalFinDColors.current
    val uiState by viewModel.uiState.collectAsState()
    val selectedIds by viewModel.selectedAccountIds.collectAsState()
    val isApplying by viewModel.isApplying.collectAsState()
    val feedback by viewModel.feedback.collectAsState()
    var showEditDialog by remember { mutableStateOf(false) }
    var rateInput by remember { mutableStateOf("") }
    var rateError by remember { mutableStateOf<String?>(null) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (selectedIds.isNotEmpty()) {
                SavingBulkBar(
                    selectedCount = selectedIds.size,
                    isApplying = isApplying,
                    onClear = viewModel::clearSelection,
                    onEditRate = {
                        rateInput = ""
                        rateError = null
                        showEditDialog = true
                    },
                )
            }

            FinDStateHandler(
                state = uiState,
                onRetry = viewModel::loadSavingAccounts,
                loadingContent = { RateTableShimmer() },
                successContent = { accounts ->
                    val filteredAccounts = accounts.filter { it.matchesSearch(searchQuery) }
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FinDSearchSectionHeader(
                            title = "Bảng lãi suất tiết kiệm",
                            trailing = "FinDData",
                            searchActive = searchActive,
                            onToggleSearch = {
                                searchActive = !searchActive
                                if (!searchActive) searchQuery = ""
                            },
                            searchContentDescription = "Tìm tài khoản tiết kiệm",
                        )
                        if (searchActive) {
                            FinDSearchField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                label = "Tìm tài khoản",
                                placeholder = "Số tài khoản hoặc UID chủ tài khoản...",
                                clearContentDescription = "Xóa từ khóa tìm kiếm",
                            )
                        }
                        if (searchQuery.isNotBlank() && filteredAccounts.isEmpty()) {
                            Text(
                                text = "Không tìm thấy tài khoản tiết kiệm phù hợp",
                                style = MaterialTheme.typography.bodyMedium,
                                color = finD.textMuted,
                            )
                        }
                        RateTableCard(
                            accounts = filteredAccounts,
                            selectedIds = selectedIds,
                            onToggleSelect = viewModel::toggleSelect,
                            onToggleSelectAll = { viewModel.toggleSelectAll(filteredAccounts) },
                            onPickRate = { account ->
                                viewModel.selectSingle(account.id)
                                rateInput = (account.interestRatePercent ?: 0.0).toString()
                                rateError = null
                                showEditDialog = true
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                },
            )
        }

        feedback?.let { message ->
            FinDToastHost(
                toastData = ToastData(message = message, type = ToastType.SUCCESS),
                onDismiss = viewModel::consumeFeedback,
            )
        }

        if (showEditDialog) {
            RateEditDialog(
                selectedCount = selectedIds.size,
                rateInput = rateInput,
                rateError = rateError,
                isApplying = isApplying,
                onRateChange = { value ->
                    rateInput = value
                    rateError = null
                },
                onDismiss = { if (!isApplying) showEditDialog = false },
                onConfirm = {
                    val parsed = rateInput.toDoubleOrNull()
                    if (parsed == null || parsed < 0.0 || parsed > MAX_RATE_PERCENT) {
                        rateError = "Lãi suất phải nằm trong khoảng 0% – $MAX_RATE_PERCENT%/năm"
                    } else {
                        viewModel.applyNewRateToSelected(parsed)
                        showEditDialog = false
                    }
                },
            )
        }
    }
}

@Composable
private fun SavingBulkBar(
    selectedCount: Int,
    isApplying: Boolean,
    onClear: () -> Unit,
    onEditRate: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(finD.heroBg)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Đã chọn $selectedCount TK tiết kiệm",
            style = FinDNumericStyles.BodyNumber,
            color = finD.onPrimary,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NeoGhostButton(text = "Bỏ chọn", onClick = onClear)
            FinDButton(
                text = "Đổi lãi suất",
                enabled = !isApplying,
                isLoading = isApplying,
                onClick = onEditRate,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RateTableCard(
    accounts: List<BankAccount>,
    selectedIds: Set<String>,
    onToggleSelect: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onPickRate: (BankAccount) -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    val accountIds = accounts.map { it.id }.toSet()
    val allSelected = accountIds.isNotEmpty() && selectedIds.containsAll(accountIds)

    Box(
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
                .clip(RoundedCornerShape(FinDRadii.Card)),
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            stickyHeader {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(finD.tableHead)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NeoCheckbox(
                        checked = allSelected,
                        onCheckedChange = onToggleSelectAll,
                        contentDescription = "Chọn tất cả tài khoản tiết kiệm",
                    )
                    Text(
                        text = "SỐ TK / CHỦ TK",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = finD.text,
                        modifier = Modifier.weight(1.4f),
                    )
                    Text(
                        text = "SỐ DƯ / LÃI",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        color = finD.text,
                        modifier = Modifier.weight(1f),
                    )
                }
                Box(modifier = Modifier.fillMaxWidth().height(FinDBrutal.BorderWidth).background(finD.border))
            }

            items(accounts, key = { it.id }) { account ->
                SavingRateRow(
                    account = account,
                    selected = account.id in selectedIds,
                    onToggle = { onToggleSelect(account.id) },
                    onClick = { onPickRate(account) },
                )
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(finD.border.copy(alpha = 0.2f)),
                )
            }
        }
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
    val finD = LocalFinDColors.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NeoCheckbox(
            checked = selected,
            onCheckedChange = onToggle,
            contentDescription = "Chọn tài khoản ${account.accountNumber}",
        )

        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = {
                PlainTooltip(
                    containerColor = finD.heroBg,
                    contentColor = finD.onPrimary,
                ) {
                    Text("STK ${account.accountNumber} — UID: ${account.ownerId}")
                }
            },
            state = rememberTooltipState(),
            modifier = Modifier.weight(1.4f),
        ) {
            Column {
                Text(
                    text = account.accountNumber,
                    style = FinDNumericStyles.BodyNumber,
                    color = finD.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "UID: ${account.ownerId}",
                    style = MaterialTheme.typography.labelSmall,
                    color = finD.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(
                text = account.balance.formatVnd(),
                style = FinDNumericStyles.MetaNumber,
                color = finD.text,
                maxLines = 1,
            )
            Text(
                text = String.format(Locale.US, "%.2f%%/năm", account.interestRatePercent ?: 0.0),
                style = FinDNumericStyles.AmountMedium,
                color = finD.successText,
            )
        }
    }
}

@Composable
private fun RateEditDialog(
    selectedCount: Int,
    rateInput: String,
    rateError: String?,
    isApplying: Boolean,
    onRateChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(enabled = !isApplying, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .neoBrutalistSurface(
                        backgroundColor = finD.surface,
                        borderColor = finD.border,
                        shadowColor = finD.shadow,
                        cornerRadius = FinDRadii.Card,
                        borderWidth = FinDBrutal.BorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffset,
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    )
                    .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = FinDIcons.Percent,
                    contentDescription = null,
                    tint = finD.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = "Cập nhật lãi suất",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = finD.text,
                )
            }
            Text(
                text = "Áp dụng cho $selectedCount tài khoản đã chọn",
                style = MaterialTheme.typography.bodyMedium,
                color = finD.textMuted,
            )
            FinDTextField(
                value = rateInput,
                onValueChange = onRateChange,
                label = "Lãi suất mới (%/năm, 0.0 – $MAX_RATE_PERCENT)",
                errorMessage = rateError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NeoGhostButton(
                    text = "Hủy",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                FinDButton(
                    text = "Áp dụng",
                    enabled = !isApplying,
                    isLoading = isApplying,
                    onClick = onConfirm,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun NeoGhostButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            modifier
                .height(52.dp)
                .clip(RoundedCornerShape(FinDRadii.Button))
                .background(finD.surface)
                .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Button))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
    }
}

@Composable
private fun NeoCheckbox(
    checked: Boolean,
    onCheckedChange: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            modifier
                .size(48.dp)
                .clickable(onClick = onCheckedChange)
                .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(22.dp)
                    .clip(RoundedCornerShape(FinDRadii.Badge))
                    .background(if (checked) finD.primary else finD.surface)
                    .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge)),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Icon(
                    imageVector = FinDIcons.Check,
                    contentDescription = null,
                    tint = finD.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

private fun BankAccount.matchesSearch(query: String): Boolean {
    val keyword = query.foldSearch()
    if (keyword.isEmpty()) return true
    return accountNumber.foldSearch().contains(keyword) ||
        id.foldSearch().contains(keyword) ||
        ownerId.foldSearch().contains(keyword) ||
        (interestRatePercent?.toString().orEmpty()).foldSearch().contains(keyword)
}

private fun String.foldSearch(): String =
    Normalizer
        .normalize(this, Normalizer.Form.NFD)
        .replace("\\p{M}+".toRegex(), "")
        .lowercase()

@Composable
private fun RateTableShimmer() {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(RATE_SHIMMER_ROWS) {
            ShimmerBox(modifier = Modifier.fillMaxWidth().height(56.dp))
        }
    }
}
