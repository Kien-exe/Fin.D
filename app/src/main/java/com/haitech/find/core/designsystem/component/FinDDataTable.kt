package com.haitech.find.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.LocalFinDColors

/**
 * FinDDataTable — Data Table cho Officer.
 * Bắt buộc: Sticky Header + Text Truncation (... kèm Tooltip) + Bulk Actions (Checkbox cột đầu).
 *
 * @param T Kiểu dữ liệu của mỗi hàng
 * @param columns Danh sách cột (header + render)
 * @param rows Danh sách dữ liệu
 * @param rowKey Lambda lấy key duy nhất cho mỗi hàng
 * @param selectedKeys Set các key đang được chọn
 * @param onSelectionChange Callback khi thay đổi selection
 * @param showCheckbox true = hiện cột checkbox (mặc định true)
 */
data class FinDColumn<T>(
    val header: String,
    val width: Dp = 140.dp,
    val content: @Composable RowScope.(T) -> Unit,
)

/**
 * Bảng dữ liệu Neo-Brutalism: header nền `tableHead` + viền phân cách 2.dp, không dùng elevation.
 * Signature được giữ nguyên để không phá vỡ các màn hình hiện tại.
 */
@Composable
fun <T> FinDDataTable(
    columns: List<FinDColumn<T>>,
    rows: List<T>,
    rowKey: (T) -> String,
    modifier: Modifier = Modifier,
    selectedKeys: Set<String> = emptySet(),
    onSelectionChange: ((Set<String>) -> Unit)? = null,
    showCheckbox: Boolean = true,
) {
    val finD = LocalFinDColors.current
    val scrollState = rememberScrollState()
    val allSelected = rows.isNotEmpty() && selectedKeys.size == rows.size

    Column(modifier = modifier) {
        // Sticky Header
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
                    .background(finD.tableHead)
                    .padding(vertical = 12.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showCheckbox && onSelectionChange != null) {
                Checkbox(
                    checked = allSelected,
                    onCheckedChange = { checked ->
                        if (checked) {
                            onSelectionChange(rows.map { rowKey(it) }.toSet())
                        } else {
                            onSelectionChange(emptySet())
                        }
                    },
                    colors =
                        CheckboxDefaults.colors(
                            checkedColor = finD.primary,
                            uncheckedColor = finD.textMuted,
                            checkmarkColor = finD.onPrimary,
                        ),
                )
            }
            columns.forEach { column ->
                Box(
                    modifier =
                        Modifier
                            .width(column.width)
                            .padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = column.header,
                        style = MaterialTheme.typography.labelSmall,
                        color = finD.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        HorizontalDivider(color = finD.border, thickness = 2.dp)

        // Data Rows
        LazyColumn {
            items(rows, key = { rowKey(it) }) { row ->
                val key = rowKey(row)
                val isSelected = key in selectedKeys

                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(scrollState)
                            .background(
                                if (isSelected) {
                                    finD.primary.copy(alpha = 0.10f)
                                } else {
                                    finD.surface
                                },
                            )
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showCheckbox && onSelectionChange != null) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { checked ->
                                val newSet =
                                    if (checked) {
                                        selectedKeys + key
                                    } else {
                                        selectedKeys - key
                                    }
                                onSelectionChange(newSet)
                            },
                            colors =
                                CheckboxDefaults.colors(
                                    checkedColor = finD.primary,
                                    checkmarkColor = finD.onPrimary,
                                ),
                        )
                    }
                    columns.forEach { column ->
                        Box(
                            modifier =
                                Modifier
                                    .width(column.width)
                                    .padding(horizontal = 8.dp),
                        ) {
                            column.content(this@Row, row)
                        }
                    }
                }

                HorizontalDivider(color = finD.border.copy(alpha = 0.35f))
            }
        }
    }
}

/**
 * Helper: Text cell cho DataTable với truncation + tooltip.
 * Dùng maxLines = 1, overflow = Ellipsis.
 */
@Composable
fun FinDTableCell(
    text: String,
    modifier: Modifier = Modifier,
    isNumeric: Boolean = false,
) {
    Text(
        text = text,
        style =
            if (isNumeric) {
                FinDNumericStyles.BodyNumber
            } else {
                MaterialTheme.typography.bodyMedium
            },
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}
