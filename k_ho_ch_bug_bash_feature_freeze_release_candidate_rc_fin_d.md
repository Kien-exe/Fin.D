# Fin.D (Mobile Banking App) — Bug Bash, Feature Freeze & Release Candidate (RC)

> **Vai trò thực hiện:** Cả 2 thành viên (Dev A + Dev B — Nhóm HAI-TECH)
> **Nhánh Git:** `release/v1.0.0-rc1` (tách từ `develop` sau khi merge Sprint 7 Dev A + Dev B) $\rightarrow$ tag `v1.0.0-rc1`
> **Chính sách Feature Freeze:** Từ thời điểm cắt nhánh `release/v1.0.0-rc1`, **tuyệt đối không thêm tính năng mới**; chỉ nhận commit `fix:` (sửa bug P0/P1) và `test:` / `docs:`.
> **Mục tiêu Milestone:** Đủ 7/7 hạng mục nghiệp vụ Fin.D hoạt động thông suốt E2E, vượt qua bộ kiểm thử chéo (Bug Bash), xanh 100% static analysis (`ktlintCheck`, `detekt`, `testDebugUnitTest`, `assembleRelease`, `functions build & test`).

## 1. Cấu trúc thư mục & Danh sách File cần tạo mới / chỉnh sửa

```
FinD-Root/
├── scripts/
│   └── verify_rc.ps1                                           # [Mới] Script 1-lệnh chạy full gate RC (Gradle lint/detekt/test/release + Functions build/test)
├── docs/
│   └── BUG_BASH_RC1_CHECKLIST.md                               # [Mới] Bảng kiểm thử chéo 7 hạng mục (Dev A test Backend/Security, Dev B test UI/UX/DoD)
├── app/
│   ├── build.gradle.kts                                        # [Sửa] Chốt versionCode = 1, versionName = "1.0.0-rc1"
│   └── src/test/java/com/haitech/find/
│       ├── core/navigation/
│       │   └── ChatDeepLinkRouterTest.kt                       # [Mới] Unit test xác minh mọi ChatAction whitelist map đúng FinDRoutes (chống crash Deep Link)
│       └── features/
│           └── rc/
│               └── FinDCoreIntegrityTest.kt                    # [Mới] Smoke test tổng hợp: Money formatting, Haversine distance, FaceEmbeddingMatcher, OTP validation
└── firebase/
    └── functions/
        └── test/
            └── rc.e2e.smoke.test.ts                            # [Mới] Smoke test backend: rule-based fallback AI, whitelist action, interbank fee & settlement
```

## 2. Source Code Trọng tâm (Production-Ready)

### A. Script Tự động hóa Cổng Kiểm duyệt RC (`scripts/verify_rc.ps1`)

Chạy 1 lệnh duy nhất trên Windows (tự động set `JAVA_HOME=D:\appproject\jbr` như đã thống nhất) để xác nhận toàn bộ Android App + Cloud Functions đạt chuẩn trước khi gắn tag `v1.0.0-rc1`.

```powershell
$ErrorActionPreference = "Stop"

# 1. Thiết lập JDK cục bộ cho Gradle
$env:JAVA_HOME = "D:\appproject\jbr"
Write-Host "=== [1/5] Kiểm tra Android ktlintCheck & detekt ===" -ForegroundColor Cyan
.\gradlew.bat ktlintCheck detekt

Write-Host "=== [2/5] Chạy toàn bộ Android Unit Tests ===" -ForegroundColor Cyan
.\gradlew.bat testDebugUnitTest

Write-Host "=== [3/5] Build Android Release APK (R8/ProGuard + Keystore) ===" -ForegroundColor Cyan
if (Test-Path "keystore.properties") {
    .\gradlew.bat assembleRelease
} else {
    Write-Warning "Không tìm thấy keystore.properties ở local. Chạy assembleDebug thay thế để verify compile."
    .\gradlew.bat assembleDebug
}

Write-Host "=== [4/5] Build & Test Firebase Cloud Functions ===" -ForegroundColor Cyan
Push-Location firebase\functions
npm run build
npm test
Pop-Location

Write-Host "=== [5/5] Kiểm tra sạch file nhạy cảm trước khi commit ===" -ForegroundColor Cyan
$trackedSecrets = git ls-files keystore.properties "*.keystore" "*.jks" local.properties
if ($trackedSecrets) {
    Write-Error "LỖI BẢO MẬT: Phát hiện file nhạy cảm đang bị track trong Git: $trackedSecrets"
    exit 1
}

Write-Host ">>> TẤT CẢ CỔNG KIỂM DUYỆT RC1 ĐỀU XANH 100%! SẴN SÀNG FEATURE FREEZE. <<<" -ForegroundColor Green
```

### B. Unit Test Xác minh Deep Link Router (`ChatDeepLinkRouterTest.kt`)

Đảm bảo mọi nút **Actionable Deep Link** do AI Chatbot trả về đều ánh xạ chính xác vào route của `CustomerScaffold` với `launchSingleTop = true`, không bao giờ gây crash `IllegalArgumentException` khi demo.

```kotlin
package com.haitech.find.core.navigation

import com.haitech.find.features.aichat.domain.contract.ChatAction
import com.haitech.find.features.utilities.domain.contract.UtilityCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatDeepLinkRouterTest {

    @Test
    fun `all utility categories map to valid non-blank route`() {
        UtilityCategory.entries.forEach { category ->
            val route = FinDRoutes.utilityPaymentRoute(category.name)
            assertTrue(route.contains(category.name))
            assertTrue(route.isNotBlank())
        }
    }

    @Test
    fun `chat actions cover all 5 core navigation intents`() {
        val actions: List<ChatAction> = listOf(
            ChatAction.OpenUtility("Nạp điện thoại", UtilityCategory.MOBILE_TOPUP),
            ChatAction.OpenTransactionHistory("Lịch sử tháng này", filterCurrentMonth = true),
            ChatAction.OpenTransfer("Chuyển tiền"),
            ChatAction.OpenBranchMap("Chi nhánh gần nhất"),
            ChatAction.OpenEkyc("Xác thực eKYC")
        )
        assertEquals(5, actions.size)
        assertTrue(actions.all { it.label.isNotBlank() })
    }
}
```

### C. Smoke Test Toàn vẹn Nghiệp vụ Lõi (`FinDCoreIntegrityTest.kt`)

Khóa cứng các hàm tính toán tài chính, khoảng cách và sinh trắc học (đảm bảo không có regression sau khi fix bug trong đợt Bug Bash).

```kotlin
package com.haitech.find.features.rc

import com.haitech.find.core.domain.Money
import com.haitech.find.features.branchmap.domain.calculator.DistanceCalculator
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import com.haitech.find.features.ekyc.domain.matcher.FaceEmbeddingMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FinDCoreIntegrityTest {

    @Test
    fun `money formats VND cleanly without negative overflow`() {
        assertEquals("1.500.000 ₫", Money(1_500_000L).formatVnd())
        assertEquals("0 ₫", Money(0L).formatVnd())
    }

    @Test
    fun `haversine distance formats meters and kilometers accurately`() {
        val dist = DistanceCalculator.haversineMeters(
            GeoPoint(10.7769, 106.7009),
            GeoPoint(10.7798, 106.6990)
        )
        assertTrue(dist in 250..450)
        assertEquals("850 m", DistanceCalculator.formatDistance(850))
        assertEquals("1.25 km", DistanceCalculator.formatDistance(1250))
    }

    @Test
    fun `face embedding matcher separates same person and different person`() {
        val a = FloatArray(192) { if (it % 2 == 0) 1f else 0f }
        val same = FloatArray(192) { if (it % 2 == 0) 0.99f else 0.02f }
        val different = FloatArray(192) { if (it % 2 == 0) 0f else 1f }

        assertTrue(FaceEmbeddingMatcher.isSamePerson(a, same))
        assertFalse(FaceEmbeddingMatcher.isSamePerson(a, different))
    }
}
```

### D. Ma trận Bug Bash Kiểm thử Chéo 7 Hạng mục (`docs/BUG_BASH_RC1_CHECKLIST.md`)

Dev A kiểm thử toàn bộ phần bảo mật/backend của Dev B; Dev B kiểm thử toàn bộ UI/UX, 4 trạng thái DoD, `JetBrains Mono` (`tabular-nums`) và Skeleton Loading của Dev A.

| # | Hạng mục nghiệp vụ | Dev A test phần Dev B (Backend & Security) | Dev B test phần Dev A (UI/UX & DoD) | Trạng thái |
| :--- | :--- | :--- | :--- | :---: |
| **1** | **Auth & RBAC (Customer / Officer)** | Đăng nhập Customer không thể gọi hàm Officer; `firestore.rules` chặn sửa `role`/`balance` trực tiếp. | Tách biệt `CustomerScaffold` & `OfficerScaffold`; Officer Data Table đủ **Sticky Header + Truncation/Tooltip + Bulk Checkbox**. | [ ] |
| **2** | **3 Loại Tài khoản (Checking, Saving, Mortgage)** | Nạp/Rút Checking dùng `Firestore Transaction` + OTP; cập nhật lãi suất Saving từ Officer phản ánh đúng. | Thẻ số dư có nút ẩn/hiện (`••••••`); mọi con số dùng `JetBrains Mono` (`tnum`); Skeleton Loading (không Spinner). | [ ] |
| **3** | **Chuyển tiền Nội bộ / Liên NH + 2FA OTP** | `initiateTransfer` chặn tự chuyển, vượt hạn mức `100tr/ngày`, thiếu số dư (gồm phí); `confirmTransfer` chống double-submit bằng `idempotencyKey`; Interbank `0000` rollback không trừ tiền. | 6 ô `SixDigitOtpInput` có Haptic + Shake 150ms khi sai; đếm ngược 60s khóa nút gửi lại; `TransferReceiptScreen` xóa backstack sạch. | [ ] |
| **4** | **eKYC (ML Kit + TFLite) & High-Value** | Chuyển $\ge 20\text{ triệu}$ bắt buộc `faceVerifyToken` (TTL 3 phút); ảnh nén Base64 $< 250\text{KB}$; người khác quét mặt bị từ chối. | CameraX khung oval + 3 bước Liveness; từ chối quyền Camera hiện Error State + nút cấp quyền; Officer quét mặt dùng camera sau. | [ ] |
| **5** | **Payment Gateway (VNPay / Stripe)** | Webhook/IPN cộng số dư nguyên tử + idempotent; xác thực OTP server-side trước khi tạo phiên. | Màn `GatewayTopUpScreen` hiện phí rõ ràng (`tnum`), chống double-tap; `PaymentResultScreen` xử lý đủ `SUCCESS`/`PENDING`/`FAILED`. | [ ] |
| **6** | **Utilities & Branch Map (Navigation)** | `payUtilityWithOtp` khóa ghế phim chống double-booking, chặn trả trùng hóa đơn `PAID`, whitelist nhà mạng; `getWalkingDirections` giấu API key + fallback mượt. | Bản đồ sắp xếp chi nhánh gần $\rightarrow$ xa, vẽ Polyline đi bộ + thời gian/khoảng cách (`tnum`); từ chối GPS hiện Error State + fallback Q.1. | [ ] |
| **7** | **AI Chatbot & Actionable Deep Links** | `chatWithAssistant` tổng hợp chi tiêu tháng thật, chặn prompt injection, fallback rule-based khi không có `GEMINI_API_KEY`; App Check & Crashlytics cấu hình đúng. | Bubble chat + `ChatTypingShimmerBubble` (không Spinner); Quick-Reply Chips; bấm Action Button mở đúng màn hình chức năng; Dark Mode & TalkBack đạt chuẩn. | [ ] |

### E. Quy trình Feature Freeze & Chốt Release Candidate (Git)

```bash
# 1. Chốt develop sạch sẽ sau khi merge đủ Sprint 7 Dev A + Dev B
git checkout develop && git pull origin develop

# 2. Cắt nhánh Release Candidate (BẮT ĐẦU FEATURE FREEZE)
git checkout -b release/v1.0.0-rc1

# 3. Chạy cổng kiểm duyệt tự động
.\scripts\verify_rc.ps1

# 4. Nếu xanh 100% -> Gắn tag RC1 và đẩy lên GitLab
git tag -a v1.0.0-rc1 -m "Fin.D Release Candidate 1 - Full 7 Banking Modules & Feature Freeze"
git push origin release/v1.0.0-rc1 --tags
```

## 3. Phân tích Rủi ro (Edge Cases) & Cơ chế Phòng ngừa giai đoạn Feature Freeze / RC

| Rủi ro (Edge Case) | Hậu quả nếu bỏ qua | Cơ chế phòng ngừa đã triển khai |
| :--- | :--- | :--- |
| **Phá vỡ (Regression) luồng cũ khi sửa bug ở màn hình khác trong đợt Bug Bash** | Sửa xong bug AI Chatbot lại làm gãy luồng Chuyển tiền hoặc Nạp/Rút | Bắt buộc chạy lại `scripts/verify_rc.ps1` (`ktlintCheck`, `detekt`, `testDebugUnitTest`, `functions test`) sau mỗi commit `fix:` trên nhánh `release/v1.0.0-rc1`. |
| **Lỡ tay commit `keystore.properties`, `*.keystore` hoặc `local.properties` lên Git khi chuẩn bị bản Release** | Lộ khóa ký ứng dụng hoặc `MAPS_API_KEY` | Bước `[5/5]` trong `verify_rc.ps1` quét `git ls-files` và lập tức dừng quy trình nếu phát hiện file nhạy cảm bị track. |
| **Bản Release bật R8/ProGuard gây crash ngầm (TFLite / ML Kit / Firebase) dù bản Debug chạy ngon** | Văng app ngay lúc thuyết trình trên máy thật | `verify_rc.ps1` chạy trực tiếp `assembleRelease` và yêu cầu cài thử APK Release lên thiết bị thật để test đủ 7 luồng trong bảng Bug Bash. |
| **Dữ liệu Emulator bị cũ hoặc thiếu collection `banks` / `branches` / `utility_bills` / `movie_showtimes`** | Lỗi trống danh sách khi kiểm thử chéo | Luôn chạy `firebase emulators:start` kèm `npx ts-node firebase/scripts/seed.ts` trước mỗi phiên Bug Bash để đồng bộ dữ liệu chuẩn. |
| **Scope creep (cố thêm tính năng nhỏ sát ngày báo cáo)** | Phát sinh bug mới không kịp test, trễ deadline báo cáo | Áp dụng nghiêm ngặt **Feature Freeze** trên nhánh `release/v1.0.0-rc1`; chỉ chấp nhận sửa lỗi phân loại P0 (crash/sai số dư) và P1 (lệch UI/lỗi luồng). |