package com.haitech.find.features.ekyc.presentation

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.component.ToastType
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.features.auth.domain.contract.EkycStatus

/**
 * Hàng đợi eKYC của Bank Officer — Data Table 3 tiêu chí:
 * sticky header, text truncation + tooltip, bulk actions checkbox.
 * Đặt trực tiếp trong OfficerScaffold (không lồng Scaffold).
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OfficerEkycQueueScreen(
    onAssistFaceScan: (customerUid: String, fullName: String) -> Unit,
    viewModel: OfficerEkycQueueViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Thanh Bulk Actions khi chọn >= 1 hồ sơ
            if (selectedIds.isNotEmpty()) {
                Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Đã chọn ${selectedIds.size} hồ sơ", style = FinDNumericStyles.BodyNumber)
                        Button(onClick = viewModel::approveSelected) { Text("Duyệt hàng loạt") }
                    }
                }
            }

            FinDStateHandler(
                state = uiState,
                onRetry = viewModel::loadQueue,
                loadingContent = {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(6) { ShimmerBox(Modifier.fillMaxWidth().height(60.dp)) }
                    }
                },
                successContent = { queue ->
                    val allSelected = queue.isNotEmpty() && selectedIds.size == queue.size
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
                                    onCheckedChange = { viewModel.toggleSelectAll(queue) },
                                )
                                Text(
                                    "Khách hàng",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1.3f),
                                )
                                Text(
                                    "Trạng thái / Hỗ trợ",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.weight(1.1f),
                                )
                            }
                        }

                        items(queue, key = { it.customerUid }) { item ->
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // 3. BULK CHECKBOX
                                Checkbox(
                                    checked = item.customerUid in selectedIds,
                                    onCheckedChange = { viewModel.toggleSelect(item.customerUid) },
                                )

                                // 2. TEXT TRUNCATION + TOOLTIP
                                TooltipBox(
                                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                                    tooltip = {
                                        PlainTooltip {
                                            Text("${item.fullName} • ${item.email} • ${item.phone}")
                                        }
                                    },
                                    state = rememberTooltipState(),
                                    modifier = Modifier.weight(1.3f),
                                ) {
                                    Column {
                                        Text(
                                            item.fullName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            item.phone,
                                            style = FinDNumericStyles.MetaNumber,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.weight(1.1f),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (item.status == EkycStatus.VERIFIED) {
                                        Text(
                                            "VERIFIED",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = FinDEmeraldAccent,
                                        )
                                    } else {
                                        OutlinedButton(
                                            onClick = { onAssistFaceScan(item.customerUid, item.fullName) },
                                            contentPadding =
                                                PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        ) {
                                            Text("Quét mặt", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                },
            )
        }

        toastMessage?.let { message ->
            FinDToastHost(
                toastData = ToastData(message = message, type = ToastType.SUCCESS),
                onDismiss = viewModel::clearToast,
            )
        }
    }
}
