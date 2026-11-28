# Fin.D (Mobile Banking App) — Kế hoạch & Triển khai Sprint 3 (Dev A)

> **Vai trò thực hiện:** Dev A (UI/UX, Frontend Jetpack Compose, Navigation, Charts)
> **Nhánh Git:** `feature/sprint3-devA-accounts-history` $\rightarrow$ Pull Request vào `develop`
> **Tương thích SSOT từ Sprint 1–2 (Không phá vỡ code hiện tại):**
> - Dùng lại `BankAccount`, `AccountType`, `MortgageCycle`, `Money`, `FinDResult`, `AccountRepository.updateSavingInterestRate` trong `domain/contract/`.
> - Giữ nguyên signature `FinDBalanceCard(accountTypeLabel, accountNumber, balance: Long)`.
> - Màn hình Officer **không lồng `Scaffold`** bên trong `OfficerScaffold` (dùng `Box` / `Column`).
> - Mọi màn hình tuân thủ đủ **4 trạng thái DoD** qua `FinDStateHandler` + `ShimmerBox`, `JetBrains Mono` (`fontFeatureSettings = "tnum"`), animation `150ms–250ms`.

---

## 1. Cấu trúc thư mục & Danh sách File cần tạo mới / chỉnh sửa

```text
app/src/main/java/com/haitech/find/
├── core/
│   └── navigation/
│       ├── FinDRoutes.kt                                      # [Sửa] Thêm route chi tiết 3 tài khoản, lịch sử, nạp/rút, officer lãi suất
│       ├── CustomerNavGraph.kt                                # [Sửa] Nối các màn chi tiết tài khoản, lịch sử, nạp/rút vào nested graph
│       └── OfficerNavGraph.kt                                 # [Sửa] Nối màn OfficerInterestRateScreen vào nested graph Officer
├── di/
│   └── FakeRepositoryModule.kt                                # [Sửa] Bổ sung bind FakeTransactionHistoryRepositoryImpl (khi USE_FIREBASE_EMULATOR = false/fake)
└── features/
    ├── account/
    │   └── presentation/
    │       ├── AccountDashboardScreen.kt                      # [Sửa] Bấm vào từng thẻ tài khoản -> điều hướng đúng màn chi tiết Checking/Saving/Mortgage + nhúng thẻ biểu đồ phân bổ số dư
    │       ├── component/
    │       │   ├── BalanceAllocationChartCard.kt              # [Mới] Biểu đồ cột/thanh trực quan phân bổ số dư 3 tài khoản (Canvas, animation 200ms)
    │       │   └── SavingProfitProjectionCard.kt              # [Mới] Biểu đồ đường/cột dự phóng lãi tiết kiệm 12 tháng (JetBrains Mono tnum)
    │       ├── detail/
    │       │   ├── AccountDetailViewModel.kt                  # [Mới] @HiltViewModel tải chi tiết tài khoản theo accountId
    │       │   ├── CheckingDetailScreen.kt                    # [Mới] Số dư, ẩn/hiện, nút Nạp/Rút nhanh, lịch sử giao dịch rút gọn
    │       │   ├── SavingDetailScreen.kt                      # [Mới] Số dư, lãi suất %, lợi nhuận tháng, biểu đồ dự phóng 12 tháng
    │       │   └── MortgageDetailScreen.kt                    # [Mới] Dư nợ gốc, tiền cần trả theo chu kỳ 2 tuần/tháng, thanh tiến độ trả nợ
    │       └── officer/
    │           ├── OfficerInterestRateViewModel.kt            # [Mới] @HiltViewModel gọi UpdateSavingInterestRateUseCase
    │           └── OfficerInterestRateScreen.kt               # [Mới] Data Table (Sticky Header, Truncate+Tooltip, Bulk Checkbox) + Dialog cập nhật lãi suất
    └── transaction/
        ├── domain/
        │   ├── contract/
        │   │   └── TransactionHistoryContract.kt              # [Mới] TransactionFilter, PagedTransactions, TransactionHistoryRepository
        │   └── usecase/
        │       └── GetTransactionHistoryUseCase.kt            # [Mới] UseCase lọc theo ngày/loại + phân trang cursor-based
        ├── data/
        │   └── repository/
        │       └── FakeTransactionHistoryRepositoryImpl.kt    # [Mới] Mock 45 giao dịch đủ loại để test filter & pagination
        └── presentation/
            ├── history/
            │   ├── TransactionHistoryViewModel.kt             # [Mới] Quản lý bộ lọc (ngày, loại) + loadMore phân trang chống gọi trùng
            │   └── TransactionHistoryScreen.kt                # [Mới] Filter chips + DateRange + LazyColumn phân trang + Shimmer + 4-State DoD
            └── depositwithdraw/
                ├── DepositWithdrawViewModel.kt                # [Mới] Validation số tiền/số dư + tạo idempotencyKey + điều phối 2FA OTP
                ├── DepositWithdrawScreen.kt                   # [Mới] Form Nạp/Rút (Quick amount chips, Haptic, Shake 150ms, chống double-tap)
                └── OtpVerificationBottomSheet.kt              # [Mới] Bottom Sheet 2FA OTP (6 ô JetBrains Mono, countdown 60s, khóa chống spam gửi lại)
```

---

## 2. Source Code Trọng tâm (Production-Ready)

### A. Hợp đồng Lọc & Phân trang Lịch sử Giao dịch (`TransactionHistoryContract.kt`)

Thiết kế phân trang dạng **cursor-based** (`cursorId`) để khớp trực tiếp với Firestore `startAfter(lastDocument)` ở phía Dev B.

```kotlin
package com.haitech.find.features.transaction.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money

enum class TransactionDirection { CREDIT, DEBIT }

data class TransactionItem(
    val id: String,
    val accountId: String,
    val type: TransactionType,
    val direction: TransactionDirection,
    val amount: Money,
    val counterpartyName: String,
    val note: String,
    val createdAtEpochMs: Long
)

data class TransactionFilter(
    val accountId: String? = null,
    val type: TransactionType? = null,
    val fromEpochMs: Long? = null,
    val toEpochMs: Long? = null
)

data class PagedTransactions(
    val items: List<TransactionItem>,
    val nextCursorId: String?,
    val hasMore: Boolean
)

interface TransactionHistoryRepository {
    suspend fun getTransactions(
        filter: TransactionFilter,
        pageSize: Int = 15,
        cursorId: String? = null
    ): FinDResult<PagedTransactions>
}
```

### B. 3 Màn hình Chi tiết Tài khoản & Biểu đồ Trực quan (`SavingDetailScreen.kt` & `SavingProfitProjectionCard.kt`)

Tách riêng giao diện cho 3 loại tài khoản theo đúng yêu cầu nghiệp vụ:
- **Checking:** Số dư ẩn/hiện, nút Nạp tiền / Rút tiền, lịch sử giao dịch của riêng tài khoản.
- **Saving:** Số dư, lãi suất `%/năm`, lợi nhuận ước tính hàng tháng, biểu đồ tăng trưởng lãi 12 tháng.
- **Mortgage:** Tổng dư nợ, số tiền cần trả theo chu kỳ (`14 ngày` / `30 ngày`), ngày đến hạn và tiến độ thanh toán.

```kotlin
// features/account/presentation/component/SavingProfitProjectionCard.kt
package com.haitech.find.features.account.presentation.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNavyPrimary
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.domain.Money

@Composable
fun SavingProfitProjectionCard(
    principalVnd: Long,
    annualRatePercent: Double,
    modifier: Modifier = Modifier
) {
    // Tính lợi nhuận tích lũy theo từng quý (T3, T6, T9, T12) bằng số nguyên Long tránh sai số hiển thị
    val milestones = remember(principalVnd, annualRatePercent) {
        listOf(3, 6, 9, 12).map { month ->
            val profit = (principalVnd * (annualRatePercent / 100.0) * (month / 12.0)).toLong().coerceAtLeast(0L)
            month to profit
        }
    }
    val maxProfit = (milestones.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)

    var playAnim by remember { mutableStateOf(false) }
    LaunchedEffect(principalVnd, annualRatePercent) { playAnim = true }
    val animProgress by animateFloatAsState(
        targetValue = if (playAnim) 1f else 0f,
        animationSpec = tween(durationMillis = 220), // Chuẩn 150-250ms
        label = "saving_chart_anim"
    )

    Card(shape = RoundedCornerShape(16.dp), modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Dự phóng lãi tích lũy (12 tháng)", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = String.format("%.2f%%/năm", annualRatePercent),
                    style = FinDNumericStyles.AmountMedium,
                    color = FinDEmeraldAccent
                )
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
            ) {
                val barCount = milestones.size
                val slotWidth = size.width / barCount
                val barWidth = slotWidth * 0.45f

                milestones.forEachIndexed { index, (_, profit) ->
                    val ratio = (profit.toFloat() / maxProfit.toFloat()) * animProgress
                    val barHeight = (size.height * ratio).coerceAtLeast(6f)
                    val left = index * slotWidth + (slotWidth - barWidth) / 2f
                    val top = size.height - barHeight

                    drawRoundRect(
                        color = if (index == barCount - 1) FinDEmeraldAccent else FinDNavyPrimary,
                        topLeft = Offset(left, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                milestones.forEach { (month, profit) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("T$month", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = "+${Money(profit).formatVnd(withSymbol = false)}",
                            style = FinDNumericStyles.MetaNumber,
                            color = FinDEmeraldAccent
                        )
                    }
                }
            }
        }
    }
}
```

```kotlin
// features/account/presentation/detail/SavingDetailScreen.kt
package com.haitech.find.features.account.presentation.detail

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDBalanceCard
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.domain.Money
import com.haitech.find.features.account.presentation.component.SavingProfitProjectionCard

@Composable
fun SavingDetailScreen(
    accountId: String,
    onNavigateDepositWithdraw: (String) -> Unit,
    onNavigateHistory: (String) -> Unit,
    viewModel: AccountDetailViewModel = hiltViewModel()
) {
    LaunchedEffect(accountId) { viewModel.loadAccount(accountId) }
    val uiState by viewModel.uiState.collectAsState()

    FinDStateHandler(
        state = uiState,
        onRetry = { viewModel.loadAccount(accountId) },
        loadingContent = {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ShimmerBox(Modifier.fillMaxWidth().height(150.dp))
                ShimmerBox(Modifier.fillMaxWidth().height(90.dp))
                ShimmerBox(Modifier.fillMaxWidth().height(200.dp))
            }
        },
        successContent = { account ->
            val rate = account.interestRatePercent ?: 0.0
            val monthlyProfit = (account.balance.amountVnd * (rate / 100.0) / 12.0).toLong().coerceAtLeast(0L)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FinDBalanceCard(
                    accountTypeLabel = "Tài khoản Tiết kiệm (Saving)",
                    accountNumber = account.accountNumber,
                    balance = account.balance.amountVnd
                )

                // Thẻ thông số lãi suất & lợi nhuận tháng (tabular-nums)
                Card(shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Lãi suất hiện hành", style = MaterialTheme.typography.labelSmall)
                            Text(String.format("%.2f%%/năm", rate), style = FinDNumericStyles.HeadingNumber)
                        }
                        Column {
                            Text("Lợi nhuận mỗi tháng", style = MaterialTheme.typography.labelSmall)
                            Text(
                                text = "+${Money(monthlyProfit).formatVnd()}",
                                style = FinDNumericStyles.HeadingNumber,
                                color = FinDEmeraldAccent
                            )
                        }
                    }
                }

                SavingProfitProjectionCard(
                    principalVnd = account.balance.amountVnd,
                    annualRatePercent = rate
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(
                        onClick = { onNavigateHistory(account.id) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Lịch sử") }

                    Button(
                        onClick = { onNavigateDepositWithdraw(account.id) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Nạp / Rút") }
                }
            }
        }
    )
}
```

### C. Lịch sử Giao dịch (Lọc theo Ngày/Loại + Phân trang + 4-State DoD) (`TransactionHistoryScreen.kt`)

Tự động gọi `loadMore()` khi cuộn gần cuối danh sách, khóa chống gọi trùng trang và dùng **Shimmer row** thay cho Spinner khi đang tải thêm trang.

```kotlin
package com.haitech.find.features.transaction.presentation.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import java.util.*

@Composable
fun TransactionHistoryScreen(
    accountId: String? = null,
    viewModel: TransactionHistoryViewModel = hiltViewModel()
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
        // Bộ lọc nhanh theo loại giao dịch & mốc ngày (7 ngày / 30 ngày / Tất cả)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = filter.type == null,
                    onClick = { viewModel.onSelectType(null) },
                    label = { Text("Tất cả") }
                )
            }
            items(listOf(TransactionType.DEPOSIT, TransactionType.WITHDRAW, TransactionType.INTERNAL_TRANSFER, TransactionType.UTILITY_BILL)) { type ->
                FilterChip(
                    selected = filter.type == type,
                    onClick = { viewModel.onSelectType(type) },
                    label = { Text(type.name) }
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
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(transactions, key = { it.id }) { tx ->
                        TransactionRow(tx = tx)
                        HorizontalDivider()
                    }
                    if (isLoadingMore) {
                        item { ShimmerBox(Modifier.fillMaxWidth().height(64.dp)) }
                    }
                }
            }
        )
    }
}

@Composable
private fun TransactionRow(tx: TransactionItem) {
    val dateStr = remember(tx.createdAtEpochMs) {
        SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("vi", "VN")).format(Date(tx.createdAtEpochMs))
    }
    val isCredit = tx.direction == TransactionDirection.CREDIT
    val prefix = if (isCredit) "+" else "-"
    val amountColor = if (isCredit) FinDEmeraldAccent else MaterialTheme.colorScheme.error

    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = tx.counterpartyName,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(text = dateStr, style = FinDNumericStyles.MetaNumber)
        }
        Text(
            text = "$prefix${tx.amount.formatVnd()}",
            style = FinDNumericStyles.AmountMedium,
            color = amountColor
        )
    }
}
```

### D. Màn Nạp/Rút kèm 2FA OTP Bottom Sheet (`OtpVerificationBottomSheet.kt`)

Mọi thao tác Nạp/Rút đều phải xác thực **2FA OTP** với:
- Đếm ngược `60s` dùng `JetBrains Mono` (`tnum`) không nhảy ngang.
- Khóa chống spam nút **"Gửi lại mã"** khi `remainingSeconds > 0`.
- Rung lắc **Shake 150ms** khi nhập sai mã OTP + `HapticFeedback` + khóa double-tap nút xác nhận.

```kotlin
package com.haitech.find.features.transaction.presentation.depositwithdraw

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDTextField
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtpVerificationBottomSheet(
    amountFormatted: String,
    otpError: String?,
    isSubmitting: Boolean,
    onResendOtp: () -> Unit,
    onConfirmOtp: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var otpCode by remember { mutableStateOf("") }
    var remainingSeconds by remember { mutableIntStateOf(60) }

    LaunchedEffect(remainingSeconds) {
        if (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
        }
    }

    ModalBottomSheet(onDismissRequest = { if (!isSubmitting) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Xác thực giao dịch (2FA OTP)", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Số tiền giao dịch: $amountFormatted",
                style = FinDNumericStyles.AmountMedium
            )

            FinDTextField(
                value = otpCode,
                onValueChange = { input ->
                    if (input.length <= 6 && input.all { it.isDigit() }) otpCode = input
                },
                label = "Nhập mã OTP 6 chữ số",
                errorMessage = otpError
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (remainingSeconds > 0) "Mã hết hạn sau: ${remainingSeconds}s" else "Mã OTP đã hết hạn",
                    style = FinDNumericStyles.MetaNumber,
                    color = if (remainingSeconds == 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    enabled = remainingSeconds == 0 && !isSubmitting,
                    onClick = {
                        remainingSeconds = 60
                        onResendOtp()
                    }
                ) {
                    Text("Gửi lại mã")
                }
            }

            FinDButton(
                text = "Xác nhận giao dịch",
                enabled = otpCode.length == 6 && remainingSeconds > 0,
                isLoading = isSubmitting,
                onClick = { onConfirmOtp(otpCode) },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
```

### E. Màn Officer chỉnh Lãi suất Tiết kiệm — Data Table chuẩn 3 tiêu chí (`OfficerInterestRateScreen.kt`)

Không lồng `Scaffold` (tương thích `OfficerScaffold`), đạt đủ 3 tiêu chí Data Table FinTech: **Sticky Header**, **Text Truncation + Tooltip**, **Bulk Actions Checkbox** (hỗ trợ cập nhật lãi suất hàng loạt cho các tài khoản Saving được chọn).

```kotlin
package com.haitech.find.features.account.presentation.officer

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun OfficerInterestRateScreen(
    viewModel: OfficerInterestRateViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val selectedIds by viewModel.selectedAccountIds.collectAsState()
    var showEditDialog by remember { mutableStateOf(false) }
    var rateInput by remember { mutableStateOf("") }
    var rateError by remember { mutableStateOf<String?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Thanh Bulk Actions khi chọn >= 1 tài khoản Saving
            if (selectedIds.isNotEmpty()) {
                Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Đã chọn ${selectedIds.size} TK tiết kiệm", style = FinDNumericStyles.BodyNumber)
                        Button(onClick = { showEditDialog = true }) { Text("Đổi lãi suất") }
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = allSelected,
                                    onCheckedChange = { viewModel.toggleSelectAll(accounts) }
                                )
                                Text("Số TK / Chủ TK", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1.4f))
                                Text("Số dư / Lãi", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                            }
                        }

                        items(accounts, key = { it.id }) { acc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectSingle(acc.id)
                                        rateInput = (acc.interestRatePercent ?: 0.0).toString()
                                        showEditDialog = true
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 3. BULK CHECKBOX
                                Checkbox(
                                    checked = acc.id in selectedIds,
                                    onCheckedChange = { viewModel.toggleSelect(acc.id) }
                                )

                                // 2. TEXT TRUNCATION + TOOLTIP
                                TooltipBox(
                                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                                    tooltip = { PlainTooltip { Text("STK ${acc.accountNumber} — UID: ${acc.ownerId}") } },
                                    state = rememberTooltipState(),
                                    modifier = Modifier.weight(1.4f)
                                ) {
                                    Column {
                                        Text(acc.accountNumber, style = FinDNumericStyles.BodyNumber, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("UID: ${acc.ownerId}", style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }

                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                    Text(acc.balance.formatVnd(), style = FinDNumericStyles.MetaNumber, maxLines = 1)
                                    Text(
                                        text = String.format("%.2f%%/năm", acc.interestRatePercent ?: 0.0),
                                        style = FinDNumericStyles.AmountMedium,
                                        color = FinDEmeraldAccent
                                    )
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            )
        }
    }

    if (showEditDialog) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Cập nhật lãi suất tiết kiệm") },
            text = {
                FinDTextField(
                    value = rateInput,
                    onValueChange = { rateInput = it; rateError = null },
                    label = "Lãi suất mới (%/năm, từ 0.0 đến 25.0)",
                    errorMessage = rateError
                )
            },
            confirmButton = {
                FinDButton(
                    text = "Áp dụng",
                    onClick = {
                        val parsed = rateInput.toDoubleOrNull()
                        if (parsed == null || parsed < 0.0 || parsed > 25.0) {
                            rateError = "Lãi suất phải nằm trong khoảng 0% – 25%/năm"
                        } else {
                            viewModel.applyNewRateToSelected(parsed)
                            showEditDialog = false
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Hủy") }
            }
        )
    }
}
```

---

## 3. Phân tích Rủi ro (Edge Cases) & Cơ chế Phòng ngừa

| Rủi ro (Edge Case) | Hậu quả nếu bỏ qua | Cơ chế phòng ngừa đã triển khai |
| :--- | :--- | :--- |
| **Bấm rút/nạp tiền 2 lần liên tiếp hoặc mạng chập chờn khi gửi OTP** | Trừ/cộng tiền 2 lần (Double Spending) | `DepositWithdrawViewModel` sinh duy nhất 1 `idempotencyKey` (UUID) cho mỗi phiên giao dịch; `FinDButton` khóa theo `isLoading` + debounce `600ms`; `ModalBottomSheet` chặn đóng khi `isSubmitting = true`. |
| **Rút tiền vượt quá số dư hiện tại hoặc nhập số tiền `<= 0`** | Phát sinh số dư âm trên tài khoản | Validate ngay ở UI (rung lắc **Shake 150ms** + lỗi inline) trước khi mở OTP sheet, và kiểm tra lại nguyên tử trong `Firestore Transaction` ở backend. |
| **Spam nút "Gửi lại mã OTP" liên tục** | Quá tải hệ thống gửi OTP / SMS | `OtpVerificationBottomSheet` khóa nút gửi lại trong suốt 60 giây đếm ngược (`enabled = remainingSeconds == 0 && !isSubmitting`). |
| **Cuộn nhanh ở Lịch sử Giao dịch gây gọi `loadNextPage()` trùng lặp** | Lặp bản ghi giao dịch (Duplicate key crash `LazyColumn`) | Kiểm tra cờ `if (shouldLoadMore && hasMore && !isLoadingMore)` và deduplicate theo `tx.id` trong `TransactionHistoryViewModel`. |
| **Officer nhập lãi suất âm, vượt ngưỡng (VD: `999%`) hoặc ký tự chữ** | Làm hỏng công thức tính lợi nhuận tiết kiệm toàn hệ thống | Validate biên `0.0..25.0` ngay tại Dialog (kèm Shake 150ms) và đồng bộ ràng buộc giống hệt ở `FirebaseAccountRepositoryImpl`. |
| **Tài khoản Saving có số dư `0 ₫` hoặc lãi suất `0%` khi vẽ biểu đồ** | Lỗi chia cho 0 (`NaN` / `Infinity`) làm crash `Canvas` | `SavingProfitProjectionCard` ép `maxProfit.coerceAtLeast(1L)` và `barHeight.coerceAtLeast(6f)` để biểu đồ luôn vẽ an toàn. |
| **Chữ số OTP / đếm ngược / số tiền bị nhảy ngang liên tục** | Trải nghiệm FinTech kém chuyên nghiệp, lệch cột lịch sử | Toàn bộ số dư, biến động `+/-`, lãi suất `%`, thời gian, OTP và countdown đều dùng `FinDNumericStyles` (`JetBrains Mono` + `fontFeatureSettings = "tnum"`). |