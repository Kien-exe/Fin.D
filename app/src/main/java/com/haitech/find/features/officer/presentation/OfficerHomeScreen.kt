package com.haitech.find.features.officer.presentation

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.features.officer.domain.contract.CustomerSummary

private const val SHIMMER_ROWS = 6

/**
 * OfficerHomeScreen — Data Table danh sách khách hàng đạt 3 tiêu chí FinTech:
 * 1. Sticky Header  2. Text Truncation + Tooltip  3. Bulk Actions (Checkbox + Bulk bar).
 *
 * Màn hình chỉ render nội dung (không lồng `Scaffold`) để nhúng an toàn vào `OfficerScaffold`.
 */
@Composable
fun OfficerHomeScreen(
    onCreateCustomer: () -> Unit,
    onEditCustomer: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OfficerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedIds by viewModel.selectedCustomerIds.collectAsState()

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (selectedIds.isNotEmpty()) {
                BulkActionBar(
                    selectedCount = selectedIds.size,
                    onClear = viewModel::clearSelection,
                )
            }

            FinDStateHandler(
                state = uiState,
                onRetry = viewModel::loadCustomers,
                onEmptyAction = onCreateCustomer,
                loadingContent = { CustomerTableShimmer() },
                successContent = { customers ->
                    CustomerTable(
                        customers = customers,
                        selectedIds = selectedIds,
                        onToggleSelect = viewModel::toggleSelect,
                        onToggleSelectAll = { viewModel.toggleSelectAll(customers) },
                        onEditCustomer = onEditCustomer,
                    )
                },
            )
        }

        FloatingActionButton(
            onClick = onCreateCustomer,
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Tạo khách hàng mới",
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CustomerTable(
    customers: List<CustomerSummary>,
    selectedIds: Set<String>,
    onToggleSelect: (String) -> Unit,
    onToggleSelectAll: () -> Unit,
    onEditCustomer: (String) -> Unit,
) {
    val allSelected = customers.isNotEmpty() && selectedIds.size == customers.size

    LazyColumn(modifier = Modifier.fillMaxSize()) {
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
                    onCheckedChange = { onToggleSelectAll() },
                )
                Text(
                    text = "Khách hàng",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1.4f),
                )
                Text(
                    text = "SĐT / eKYC",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        items(customers, key = { it.uid }) { customer ->
            CustomerTableRow(
                customer = customer,
                isSelected = customer.uid in selectedIds,
                onToggleSelect = { onToggleSelect(customer.uid) },
                onClickEdit = { onEditCustomer(customer.uid) },
            )
            HorizontalDivider()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerTableRow(
    customer: CustomerSummary,
    isSelected: Boolean,
    onToggleSelect: () -> Unit,
    onClickEdit: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClickEdit)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = isSelected,
            onCheckedChange = { onToggleSelect() },
        )

        TooltipBox(
            positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
            tooltip = {
                PlainTooltip {
                    Text(text = "${customer.fullName} — ${customer.email}")
                }
            },
            state = rememberTooltipState(),
            modifier = Modifier.weight(1.4f),
        ) {
            Column {
                Text(
                    text = customer.fullName,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = customer.email,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = customer.phone,
                style = FinDNumericStyles.MetaNumber,
                maxLines = 1,
            )
            Text(
                text = customer.ekycStatus.name,
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun BulkActionBar(
    selectedCount: Int,
    onClear: () -> Unit,
) {
    Surface(
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Đã chọn $selectedCount khách hàng",
                style = FinDNumericStyles.BodyNumber,
            )
            TextButton(onClick = onClear) {
                Text("Bỏ chọn")
            }
        }
    }
}

@Composable
private fun CustomerTableShimmer() {
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(SHIMMER_ROWS) {
            ShimmerBox(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp),
            )
        }
    }
}
