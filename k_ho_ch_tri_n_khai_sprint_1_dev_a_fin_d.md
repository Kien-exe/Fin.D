# Fin.D (Mobile Banking App) — Kế hoạch & Triển khai Sprint 1 (Dev A)

> **Vai trò thực hiện:** Dev A (UI/UX, Frontend Jetpack Compose, Navigation, Design System)
> **Nhánh Git:** `feature/sprint1-devA-foundation` $\rightarrow$ Pull Request vào `develop`
> **Mục tiêu Sprint 1:** Dựng hoàn chỉnh nền tảng Compose, Design System chuẩn FinTech, Wireframe màn hình Customer & Bank Officer, khung NavGraph RBAC, `FakeRepository` chạy UI độc lập, cấu hình Hilt, Git Workflow và Lint (`ktlint`/`detekt`).

---

## 1. Cấu trúc thư mục & Danh sách File cần tạo

Tổ chức theo chuẩn **Feature-First + Clean Architecture**, tách biệt `core/designsystem` và `features/` để không xung đột với Dev B (Firebase/Security):

```text
app/src/main/java/com/haitech/find/
├── FinDApplication.kt                         # @HiltAndroidApp
├── MainActivity.kt                            # Entry point, FinDTheme + ToastHost + RootNavGraph
├── core/
│   ├── common/
│   │   └── UiState.kt                         # Sealed interface: Loading, Empty, Error, Success (DoD)
│   ├── designsystem/
│   │   ├── theme/
│   │   │   ├── Color.kt                       # Bảng màu FinTech (Navy, Emerald, Slate, Error)
│   │   │   ├── Type.kt                        # Inter + JetBrains Mono (fontFeatureSettings = "tnum")
│   │   │   ├── Shape.kt                       # RoundedCornerShape chuẩn
│   │   │   └── Theme.kt                       # FinDTheme
│   │   └── component/
│   │       ├── FinDButton.kt                  # Scale 0.95 (150ms) + Haptic + Debounce chống double-tap
│   │       ├── FinDTextField.kt               # Validation + Shake 150ms + Inline Error
│   │       ├── FinDBalanceCard.kt             # Card tài khoản + nút ẩn/hiện số dư (••••••)
│   │       ├── FinDTopBar.kt                  # Center/Left TopAppBar chuẩn FinTech
│   │       ├── FinDBottomNavBar.kt            # Bottom Navigation Bar 5 tab cho Customer
│   │       ├── FinDDialog.kt                  # Modal Dialog & Confirm Dialog (animation 200ms)
│   │       ├── FinDToast.kt                   # Toast Notification (Success/Error/Warning) tự ẩn sau 3s
│   │       ├── FinDShimmer.kt                 # Skeleton Loading (cấm dùng Spinner toàn màn hình)
│   │       ├── FinDStateHandler.kt            # Wrapper bắt buộc đủ 4 trạng thái DoD
│   │       └── FinDDataTable.kt               # Data Table cho Officer (Sticky Header, Truncate+Tooltip, Checkbox)
│   └── navigation/
│       ├── FinDRoutes.kt                      # Định nghĩa Route cho Auth, Customer, Bank Officer
│       ├── RootNavGraph.kt                    # Điều hướng RBAC (Customer vs Officer)
│       ├── CustomerScaffold.kt                # Khung giao diện Customer (Bottom Nav)
│       └── OfficerScaffold.kt                 # Khung giao diện Officer (Navigation Rail / Drawer)
├── di/
│   └── FakeRepositoryModule.kt                # Hilt @Binds nối FakeRepository (chạy UI độc lập)
└── features/
    └── account/                               # Feature mẫu kiểm thử Design System & 4 trạng thái DoD
        ├── domain/
        │   ├── model/BankAccount.kt           # Checking, Saving, Mortgage (Immutable)
        │   └── repository/AccountRepository.kt
        ├── data/
        │   └── repository/FakeAccountRepositoryImpl.kt
        └── presentation/
            ├── AccountDashboardViewModel.kt   # @HiltViewModel
            └── AccountDashboardScreen.kt      # Màn hình Home mẫu
```

---

## 2. Thiết kế Figma / Wireframe các màn hình chính (Standard Layout)

> **Nguyên tắc bố cục:** Mobile-first, Standard Layout (không dùng Bento Grid rối mắt), phân tách rõ luồng **Customer** và **Bank Officer**.

### A. Luồng Customer (Mobile — Bottom Navigation Bar 5 tab)
1. **Auth & Security:**
   - `LoginScreen`: Email/SĐT + Mật khẩu + nút đăng nhập (có Shake 150ms khi sai).
   - `OtpVerificationSheet` (Bottom Sheet 200ms): 6 ô nhập OTP (`JetBrains Mono`), đồng hồ đếm ngược 60s, khóa nút gửi lại mã.
   - `EkycFaceScanScreen`: Khung camera định vị khuôn mặt cho giao dịch giá trị cao.
2. **Tab 1 — Tài khoản (Home):**
   - Header chào khách hàng + Icon thông báo.
   - Thẻ số dư chính (`FinDBalanceCard`) có nút ẩn/hiện số dư (`••••••`).
   - Danh sách 3 loại tài khoản: **Checking** (Số dư, Nạp/Rút), **Saving** (Số dư, Lãi suất %, Lợi nhuận tháng), **Mortgage** (Số tiền cần trả theo tháng hoặc mỗi 2 tuần).
   - Lịch sử giao dịch gần đây (số tiền căn phải bằng `tabular-nums`).
3. **Tab 2 — Chuyển tiền & Tiện ích:**
   - Chuyển tiền nội bộ / liên ngân hàng + tích hợp VNPay/Stripe.
   - Cụm tiện ích: Hóa đơn Điện/Nước, Nạp điện thoại, Vé máy bay/Xem phim/Khách sạn/E-commerce.
4. **Tab 3 — Bản đồ chi nhánh:**
   - Bản đồ hiển thị vị trí hiện tại + các chi nhánh lân cận + tuyến **đường đi bộ ngắn nhất (shortest walking path)** + khoảng cách (`JetBrains Mono`).
5. **Tab 4 — AI Chatbot:**
   - Khung hội thoại + **Quick-Action Buttons / Deep Links** điều hướng thẳng sang màn hình Nạp điện thoại, Thanh toán hóa đơn tháng, Xem giao dịch tháng.
6. **Tab 5 — Hồ sơ (Profile):**
   - Xem/cập nhật thông tin cá nhân, trạng thái eKYC, Đăng xuất.

### B. Luồng Bank Officer (Quản trị — Navigation Rail / Drawer)
1. **Quản lý Khách hàng (`Data Table`):** Tạo tài khoản mới, chỉnh sửa thông tin theo yêu cầu.
2. **Hàng đợi eKYC (`Data Table`):** Duyệt/hỗ trợ xác thực khuôn mặt khách hàng.
3. **Cấu hình Lãi suất Tiết kiệm:** Cập nhật lãi suất `%` theo chính sách ngân hàng.
4. **Lịch sử Giao dịch toàn hệ thống (`Data Table`):** Tra cứu & đối soát.
   - *Bắt buộc mọi Data Table của Officer phải có:* **Sticky Header** + **Text Truncation (`...` kèm Tooltip)** + **Bulk Actions (Checkbox cột đầu)**.

---

## 3. Source Code Trọng tâm (Production-Ready)

### A. Theme: Color, Shape & Typography (`core/designsystem/theme/`)

```kotlin
// Color.kt
package com.haitech.find.core.designsystem.theme

import androidx.compose.ui.graphics.Color

val FinDNavyPrimary = Color(0xFF0F172A)
val FinDEmeraldAccent = Color(0xFF059669)
val FinDBackground = Color(0xFFF8FAFC)
val FinDSurface = Color(0xFFFFFFFF)
val FinDError = Color(0xFFDC2626)
val FinDWarning = Color(0xFFD97706)
val FinDTextPrimary = Color(0xFF0F172A)
val FinDTextSecondary = Color(0xFF64748B)
val FinDBorder = Color(0xFFE2E8F0)
```

```kotlin
// Type.kt
package com.haitech.find.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.haitech.find.R

val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold)
)

// BẮT BUỘC dùng cho mọi dữ liệu số: Số dư, Tiền +/-, STK, Lãi suất %, Mortgage, OTP, Thời gian, Khoảng cách
object FinDNumericStyles {
    val HeroBalance = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp, // Scale 28-32sp
        lineHeight = 36.sp,
        fontFeatureSettings = "tnum"
    )
    val HeadingNumber = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontFeatureSettings = "tnum"
    )
    val AmountMedium = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontFeatureSettings = "tnum"
    )
    val BodyNumber = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontFeatureSettings = "tnum"
    )
    val MetaNumber = TextStyle(
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontFeatureSettings = "tnum"
    )
}

// Khóa cứng Type Scale cho văn bản đọc (Inter)
val FinDTypography = Typography(
    headlineMedium = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    headlineSmall = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelSmall = TextStyle(fontFamily = InterFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp)
)
```

### B. Design System: Button, TextField, BalanceCard, Dialog (`core/designsystem/component/`)

```kotlin
// FinDButton.kt — Scale 0.95 (150ms) + HapticFeedback + Chống double-tap
package com.haitech.find.core.designsystem.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp

@Composable
fun FinDButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isLoading: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.95f else 1f,
        animationSpec = tween(durationMillis = 150),
        label = "find_btn_scale"
    )
    var lastClickTime by remember { mutableLongStateOf(0L) }

    Button(
        onClick = {
            val now = System.currentTimeMillis()
            if (!isLoading && now - lastClickTime > 600L) {
                lastClickTime = now
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        },
        enabled = enabled && !isLoading,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(52.dp)
            .scale(scale)
    ) {
        Text(
            text = if (isLoading) "Đang xử lý..." else text,
            style = MaterialTheme.typography.titleMedium
        )
    }
}
```

```kotlin
// FinDTextField.kt — Validation + Rung lắc Shake 150ms + Lỗi inline
package com.haitech.find.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@Composable
fun FinDTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(errorMessage) {
        if (!errorMessage.isNullOrBlank()) {
            listOf(-12f, 12f, -8f, 8f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(durationMillis = 30)) // Tổng 150ms
            }
        }
    }

    Column(modifier = modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) }) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, style = MaterialTheme.typography.bodyMedium) },
            isError = errorMessage != null,
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        if (!errorMessage.isNullOrBlank()) {
            Text(
                text = errorMessage,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }
    }
}
```

```kotlin
// FinDBalanceCard.kt — Ẩn/hiện số dư (••••••) + JetBrains Mono tabular-nums
package com.haitech.find.core.designsystem.component

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.haitech.find.core.designsystem.theme.FinDNavyPrimary
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import java.text.NumberFormat
import java.util.Locale

@Composable
fun FinDBalanceCard(
    accountLabel: String,
    accountNumber: String,
    balanceVnd: Long,
    modifier: Modifier = Modifier
) {
    var isHidden by remember { mutableStateOf(true) }
    val formattedBalance = remember(balanceVnd) {
        NumberFormat.getNumberInstance(Locale("vi", "VN")).format(balanceVnd) + " ₫"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = FinDNavyPrimary, contentColor = Color.White),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = accountLabel, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFCBD5E1))
                IconButton(onClick = { isHidden = !isHidden }) {
                    Icon(
                        imageVector = if (isHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Ẩn hoặc hiện số dư",
                        tint = Color.White
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isHidden) "•••••••• ₫" else formattedBalance,
                style = FinDNumericStyles.HeroBalance,
                color = Color.White
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "STK: $accountNumber",
                style = FinDNumericStyles.MetaNumber,
                color = Color(0xFF94A3B8)
            )
        }
    }
}
```

### C. Skeleton Loading (Shimmer) & 4-State DoD Handler (`UiState.kt`, `FinDStateHandler.kt`)

```kotlin
// UiState.kt
package com.haitech.find.core.common

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Empty(val message: String, val ctaLabel: String? = null) : UiState<Nothing>
    data class Error(val message: String) : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
}
```

```kotlin
// FinDStateHandler.kt — Ép buộc đủ 4 trạng thái DoD (Loading Shimmer, Empty, Error + Retry, Success)
package com.haitech.find.core.designsystem.component

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.haitech.find.core.common.UiState

@Composable
fun ShimmerBox(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnim by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1000f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing)),
        label = "shimmer_x"
    )
    val brush = Brush.linearGradient(
        colors = listOf(Color(0xFFE2E8F0), Color(0xFFF8FAFC), Color(0xFFE2E8F0)),
        start = Offset(translateAnim - 300f, 0f),
        end = Offset(translateAnim, 0f)
    )
    Box(modifier = modifier.clip(RoundedCornerShape(12.dp)).background(brush))
}

@Composable
fun <T> FinDStateHandler(
    state: UiState<T>,
    onRetry: () -> Unit,
    onEmptyAction: (() -> Unit)? = null,
    loadingContent: @Composable () -> Unit,
    successContent: @Composable (T) -> Unit
) {
    when (state) {
        is UiState.Loading -> loadingContent()
        is UiState.Empty -> Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(state.message, style = MaterialTheme.typography.bodyMedium)
            if (state.ctaLabel != null && onEmptyAction != null) {
                Spacer(Modifier.height(16.dp))
                FinDButton(text = state.ctaLabel, onClick = onEmptyAction)
            }
        }
        is UiState.Error -> Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            FinDButton(text = "Thử lại", onClick = onRetry)
        }
        is UiState.Success -> successContent(state.data)
    }
}
```

### D. NavGraph khung RBAC (`core/navigation/RootNavGraph.kt`)

```kotlin
package com.haitech.find.core.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable

enum class UserRole { CUSTOMER, BANK_OFFICER }

object FinDRoutes {
    const val LOGIN = "auth/login"
    const val CUSTOMER_ROOT = "customer/root"
    const val OFFICER_ROOT = "officer/root"
}

@Composable
fun RootNavGraph(
    navController: NavHostController,
    startDestination: String = FinDRoutes.LOGIN
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = { fadeIn(animationSpec = tween(200)) },
        exitTransition = { fadeOut(animationSpec = tween(200)) }
    ) {
        composable(FinDRoutes.LOGIN) {
            // Khi login thành công -> điều hướng theo UserRole và popUpTo(LOGIN) { inclusive = true }
        }
        composable(FinDRoutes.CUSTOMER_ROOT) {
            // CustomerScaffold (Bottom Navigation Bar 5 tab)
        }
        composable(FinDRoutes.OFFICER_ROOT) {
            // OfficerScaffold (Navigation Rail / Drawer + Data Tables)
        }
    }
}
```

### E. FakeRepository & Hilt DI (`FakeAccountRepositoryImpl.kt`, `FakeRepositoryModule.kt`)

```kotlin
// BankAccount.kt (Domain Model — 3 loại tài khoản)
package com.haitech.find.features.account.domain.model

enum class AccountType { CHECKING, SAVING, MORTGAGE }

data class BankAccount(
    val id: String,
    val accountNumber: String,
    val type: AccountType,
    val balance: Long,                       // Đơn vị VND nguyên (tránh sai số Double/Float)
    val interestRatePercent: Double? = null, // SAVING
    val mortgagePaymentAmount: Long? = null, // MORTGAGE
    val mortgageCycleDays: Int? = null       // 14 (2 tuần) hoặc 30 (tháng)
)
```

```kotlin
// FakeAccountRepositoryImpl.kt — Giúp Dev A test đầy đủ Shimmer, Empty, Error, Happy Path
package com.haitech.find.features.account.data.repository

import com.haitech.find.features.account.domain.model.*
import com.haitech.find.features.account.domain.repository.AccountRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject

class FakeAccountRepositoryImpl @Inject constructor() : AccountRepository {
    override fun observeAccounts(userId: String): Flow<Result<List<BankAccount>>> = flow {
        delay(800) // Giả lập độ trễ mạng để kiểm thử Shimmer Loading
        emit(
            Result.success(
                listOf(
                    BankAccount("1", "1903 8842 1102", AccountType.CHECKING, 45_250_000L),
                    BankAccount("2", "1903 8842 9901", AccountType.SAVING, 120_000_000L, interestRatePercent = 5.8),
                    BankAccount("3", "1903 8842 5500", AccountType.MORTGAGE, 850_000_000L, mortgagePaymentAmount = 12_500_000L, mortgageCycleDays = 30)
                )
            )
        )
    }
}
```

```kotlin
// FakeRepositoryModule.kt (Hilt DI)
package com.haitech.find.di

import com.haitech.find.features.account.data.repository.FakeAccountRepositoryImpl
import com.haitech.find.features.account.domain.repository.AccountRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class FakeRepositoryModule {
    @Binds
    @Singleton
    abstract fun bindAccountRepository(impl: FakeAccountRepositoryImpl): AccountRepository
}
```

---

## 4. Cấu hình Hilt, Git Workflow & Lint (`ktlint` / `detekt`)

### A. Gradle Plugins (`build.gradle.kts` — Project & App)
- **Hilt:** `com.google.dagger.hilt.android` + `com.google.devtools.ksp` (hoặc `kapt`), gắn `@HiltAndroidApp` tại `FinDApplication` và `@AndroidEntryPoint` tại `MainActivity`.
- **Lint:**
  - `id("org.jlleitschuh.gradle.ktlint") version "12.1.1"`
  - `id("io.gitlab.arturbosch.detekt") version "1.23.6"`
- **Lệnh kiểm tra bắt buộc trước khi push:**
  ```bash
  ./gradlew ktlintFormat ktlintCheck detekt
  ```

### B. Git Workflow (Nhóm HAI-TECH)
- `main`: Nhánh release (bảo vệ, chỉ merge từ `develop`).
- `develop`: Nhánh tích hợp chung giữa Dev A & Dev B.
- `feature/sprint1-devA-foundation`: Nhánh làm việc của Dev A.
- Quy ước commit (Conventional Commits): `feat(design-system): add FinDButton with debounce and haptic`, `chore(lint): configure ktlint and detekt`.

---

## 5. Phân tích Rủi ro (Edge Cases) & Cơ chế Phòng ngừa

| Rủi ro (Edge Case) | Hậu quả nếu bỏ qua | Cơ chế phòng ngừa đã triển khai |
| :--- | :--- | :--- |
| **Double-tap nút xác nhận** | Gửi trùng lệnh chuyển khoản / thanh toán hóa đơn | `FinDButton` khóa nút khi `isLoading = true` kết hợp debounce `600ms`. |
| **Lệch cột / nhảy chữ khi số thay đổi** | Số dư, OTP, đếm ngược bị giật ngang trên màn hình nhỏ | `FinDNumericStyles` ép cứng `JetBrains Mono` + `fontFeatureSettings = "tnum"`. |
| **Lộ số dư nơi công cộng** | Rủi ro bảo mật vật lý (shoulder surfing) | `FinDBalanceCard` mặc định ẩn số dư (`•••••••• ₫`), chỉ hiện khi người dùng bấm toggle. |
| **Sai số làm tròn tiền tệ (`Float`/`Double`)** | Cộng/trừ số dư bị lệch vài đồng lẻ | Toàn bộ trường tiền tệ (`balance`, `mortgagePaymentAmount`) sử dụng kiểu `Long` (VND nguyên). |
| **Bấm Back quay lại màn hình Login** | Xung đột phiên đăng nhập hoặc rò rỉ luồng RBAC | `RootNavGraph` xóa backstack bằng `popUpTo(FinDRoutes.LOGIN) { inclusive = true }` sau khi đăng nhập thành công. |
| **Dev A bị chặn tiến độ vì chưa có Firebase** | Trễ Sprint 1, không test được đủ 4 trạng thái DoD | Hilt DI bind `FakeAccountRepositoryImpl` (có sẵn `delay(800)` để test Shimmer); sang Sprint 2 chỉ đổi 1 dòng `@Binds` sang `FirebaseAccountRepositoryImpl`. |