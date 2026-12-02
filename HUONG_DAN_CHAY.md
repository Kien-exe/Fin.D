# Fin.D — Hướng dẫn chạy ứng dụng

> Mobile Banking App (Android, Jetpack Compose + Hilt + Firebase).
> Package: `com.haitech.find` | Firebase project: `find-353a4` | Region Functions: `asia-southeast1`.

---

## 1. Yêu cầu môi trường

| Công cụ | Version / Ghi chú |
|---|---|
| JDK | `D:\appproject\jbr` (JetBrains Runtime 17) — **bắt buộc set `JAVA_HOME`** |
| Android SDK | compileSdk 34, build-tools qua Android Studio |
| Node.js | ≥ 18 (khuyến nghị 20) cho Firebase Functions/Emulator |
| Firebase CLI | `npm i -g firebase-tools`, đã `firebase login` |
| Thiết bị | Emulator Android hoặc điện thoại thật (API 26+) |

Set JAVA_HOME trước mọi lệnh Gradle (PowerShell):

```powershell
$env:JAVA_HOME = "D:\appproject\jbr"
```

---

## 2. Chế độ A — Chạy nhanh với dữ liệu Fake (không cần backend)

Phù hợp xem UI, không gọi Cloud Functions/Firestore thật.

```powershell
$env:JAVA_HOME = "D:\appproject\jbr"
.\gradlew.bat installDebug
```

- Mặc định `USE_FIREBASE_EMULATOR=false` → `RepositoryModule` bind toàn bộ `Fake*RepositoryImpl`.
- Lưu ý: các chức năng **giao dịch tiền thật** (Nạp/Rút/Chuyển tiền) vẫn gọi Cloud Functions → sẽ lỗi nếu không có backend. Chế độ này chỉ nên dùng để duyệt UI.

---

## 3. Chế độ B — Firebase Emulator (khuyến nghị để demo/E2E)

Đây là cách duy nhất chạy được **toàn bộ 7 module nghiệp vụ** vì Cloud Functions không deploy được trên Spark plan.

### Bước 1 — Khởi động Emulator Suite

```powershell
cd firebase
firebase emulators:start
```

Cổng mặc định: Auth `9099`, Functions `5001`, Firestore `8180`, Storage `9199`, UI `http://localhost:4000`.

### Bước 2 — Seed dữ liệu mẫu

```powershell
cd firebase
npx ts-node scripts/seed.ts
```

Seed gồm: 2 user, 3 tài khoản, 10 giao dịch, **6 chi nhánh TP.HCM**, lãi suất, 6 hóa đơn tiện ích, 2 suất chiếu phim, danh sách ngân hàng.

> ⚠️ Emulator wipe data mỗi lần restart → **luôn chạy lại `seed.ts`** sau khi start emulator.

### Bước 3 — Cài app trỏ Emulator

```powershell
cd ..
$env:JAVA_HOME = "D:\appproject\jbr"
.\gradlew.bat installDebug -PuseFirebaseEmulator=true
```

`BuildConfig.USE_FIREBASE_EMULATOR=true` → app trỏ `10.0.2.2` (loopback của máy host) và bind `Firebase*RepositoryImpl`.

### Tài khoản demo

| Vai trò | Email | Mật khẩu |
|---|---|---|
| Customer | `customer@find.vn` | `Customer@123` |
| Bank Officer | `officer@find.vn` | `Officer@123` |

OTP 2FA trên Emulator: Cloud Function trả `devOtpCode` → app hiển thị mã OTP ngay trong sheet (không cần SMS/email thật).

---

## 4. API Keys tùy chọn (`local.properties` — đã gitignore)

```properties
MAPS_API_KEY=            # Bắt buộc để bản đồ chi nhánh load tile (Google Cloud → Maps SDK for Android)
GOOGLE_MAPS_SERVER_KEY=  # Directions API thật cho đường đi bộ; để trống → fallback tuyến mô phỏng
```

`local.properties` mẫu:

```properties
MAPS_API_KEY=AIza...
GOOGLE_MAPS_SERVER_KEY=AIza...
```

> App **không crash** khi thiếu key — bản đồ chỉ hiện nền trống, đường đi bộ dùng fallback mô phỏng (góc L, 80m/phút).

### `GEMINI_API_KEY` (tùy chọn, cho AI Chatbot thật)

```powershell
cd firebase
$env:GEMINI_API_KEY = "AIza..."   # set trước khi start emulator
firebase emulators:start
```

Không có key → `chatWithAssistant` tự fallback **rule-based** (vẫn trả số liệu tài chính tháng thật + deep links).

---

## 5. Build bản Release (ký thật)

Cần `keystore.properties` + `fin.d-release.keystore` ở **root project** (cả hai đã gitignore — copy thủ công khi clone máy khác):

```properties
# keystore.properties
storeFile=fin.d-release.keystore
storePassword=****
keyAlias=find-release
keyPassword=****
```

```powershell
$env:JAVA_HOME = "D:\appproject\jbr"
.\gradlew.bat assembleRelease
# APK: app\build\outputs\apk\release\app-release.apk
```

- R8/ProGuard + resource shrinking bật; rules TFLite/MLKit/Firebase đã khai báo trong `proguard-rules.pro`.
- Crashlytics tự upload mapping file (cần `google-services.json`).

---

## 6. Cổng kiểm duyệt RC (`verify_rc.ps1`)

```powershell
.\scripts\verify_rc.ps1
```

Chạy tuần tự: `ktlintCheck` + `detekt` → `testDebugUnitTest` → `assembleRelease` (fallback `assembleDebug` nếu thiếu keystore) → `functions build + vitest` → quét file nhạy cảm bị track Git. Bắt buộc xanh 100% trước mọi commit `fix:` trên nhánh RC.

---

## 7. Test tự động

```powershell
# Android unit tests + lint + static analysis
$env:JAVA_HOME = "D:\appproject\jbr"
.\gradlew.bat testDebugUnitTest ktlintCheck detekt

# Cloud Functions: typecheck + negative/security tests
cd firebase\functions
npm run build
npm test        # vitest: security.negative + rc.e2e.smoke (9 tests)
```

---

## 8. Xử lý sự cố nhanh

| Triệu chứng | Cách xử lý |
|---|---|
| App **crash ngay khi mở** (`INVALID_REFRESH_TOKEN`) | `adb shell pm clear com.haitech.find` → xóa session cũ → login lại |
| Emulator đã restart, login báo lỗi | Chạy lại `npx ts-node scripts/seed.ts` |
| Bản đồ trắng / không có tile | Điền `MAPS_API_KEY` vào `local.properties` |
| Đường đi bộ không có tuyến thật | Bình thường khi thiếu `GOOGLE_MAPS_SERVER_KEY` (fallback mô phỏng) |
| AI Chat trả lời "offline"/lỗi | Đang dùng rule-based fallback — kiểm tra emulator đã start + `seed.ts` đã chạy |
| `assembleRelease` báo thiếu keystore | Kiểm tra `keystore.properties` + `fin.d-release.keystore` ở **root** (không phải `app/`) |
| Gradle lỗi JAVA_HOME | `$env:JAVA_HOME = "D:\appproject\jbr"` trước khi chạy |

---

## 9. Cấu trúc repo nhanh

```
Fin.D/
├── app/                  # Android app (Compose, Hilt, 7 feature modules)
├── firebase/
│   ├── functions/src/    # Cloud Functions (transfer, OTP, eKYC, payment, utilities, map, ai)
│   ├── scripts/seed.ts   # Seed dữ liệu demo cho Emulator
│   ├── firestore.rules   # RBAC security rules
│   └── firestore.indexes.json
├── docs/BUG_BASH_RC1_CHECKLIST.md
├── scripts/verify_rc.ps1 # Cổng kiểm duyệt RC 1 lệnh
└── keystore.properties   # gitignored — release signing
```
