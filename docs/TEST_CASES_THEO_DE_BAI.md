# Fin.D — Test Case theo ĐỀ BÀI + Hướng dẫn test từng bước

> Nguồn: `FinalProject_2026_2027 (1).pdf` — Mobile Apps Development, Tôn Đức Thắng
> App: Fin.D (`com.haitech.find`) | Firebase project `find-353a4` | Region `asia-southeast1`
> Môi trường test: **Firebase Emulator** + Android Emulator / điện thoại thật
> Nguyên tắc: mỗi TC gắn với **1 mục trong Business Requirements** → test xong là có evidence chấm điểm.

---

## 0. Chuẩn bị (làm 1 lần)

### 0.1. Tài khoản & dữ liệu demo

| Vai trò | Email | Password | Ghi chú |
|---|---|---|---|
| Customer | `customer@find.vn` | `Customer@123` | TK chính — eKYC VERIFIED |
| Customer 2 | `customer2@find.vn` | `Customer2@123` | TK phụ — test 2 chiều, sai PIN |
| Officer | `officer@find.vn` | `Officer@123` | 3 tab: KH · eKYC · Lãi suất |

- **PIN giao dịch** (cả 2 customer): `123456` — customer mới do officer tạo sẽ **chưa có PIN** → app hiện màn cài đặt lần đầu (đúng thiết kế)
- **OTP**: emulator trả `devOtpCode` → app hiển thị mã ngay trong sheet
- STK nội bộ customer: CHECKING `104-004-0001` · SAVING `205-005-0002` · MORTGAGE `306-006-0003`
  (customer2: `104-004-0004` / `205-005-0005` / `306-006-0006`)
- Liên ngân hàng: VCB `0011002233` (phí 5.5k) · TCB `1900123456` (0₫) · MBB `88889999` (3.3k) · đuôi `0000` = FAILED
- Mã bill điện/nước, suất chiếu phim, gói cước: xem trong `firebase/scripts/seed.ts`

### 0.2. Khởi động hệ thống

```powershell
# Cửa sổ 1 — Emulator Suite (GIỮ terminal này chạy; --import giữ nguyên data)
cd D:\fin.d\Fin.D\firebase
firebase emulators:start --import=./emulator-data --export-on-exit=./emulator-data

# Cửa sổ 2 — CHỈ chạy khi emulator vừa start lạnh (Firestore trống)
npx ts-node scripts/seed.ts
```

```powershell
# Cửa sổ 3 — Build + cài
cd D:\fin.d\Fin.D
$env:JAVA_HOME = "D:\appproject\jbr"

# Android Emulator
.\gradlew.bat :app:installDebug "-PuseFirebaseEmulator=true"

# Điện thoại thật qua USB
.\gradlew.bat :app:installDebug "-PuseFirebaseEmulator=true" "-PfirebaseEmulatorHost=127.0.0.1"
# + adb reverse 4 port: 9099 / 8180 / 5001 / 9199
```

> ⚠️ **Không chạy `installDebug` trần** — không flag = app dùng data MOCK (bảng KH hiện tên giả).
> ⚠️ eKYC/GD ≥20tr nên test trên **điện thoại thật** (camera thật); emulator dùng webcam kém ổn định.

---

## 1. USER PROFILES — 2 vai trò, UI & quyền khác nhau

> *"support two types of users: bank customers and bank officers... different interfaces and permissions... officers create accounts for customers and modify customers' data upon customers' requests. Customers can view their banking information and modify it."*

### UP-01 · Officer tạo tài khoản KH — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Login `officer@find.vn` → tab **Khách hàng** | Bảng data THẬT: Nguyễn Văn An, Lê Minh Châu (không phải tên mock) + icon kính lúp tìm kiếm |
| 2 | Bấm **+** góc dưới phải → nhập Họ tên/Email/SĐT → Lưu | KH mới xuất hiện trong bảng, trạng thái "Chưa eKYC"; server trả **temp password** |
| 3 | Login thử bằng temp pass | Vào được app với vai trò CUSTOMER |

### UP-02 · Officer sửa dữ liệu KH theo yêu cầu — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Bấm vào dòng KH trong bảng | Mở form **edit** (không phải form tạo) |
| 2 | Sửa SĐT → Lưu kèm lý do | Thành công; kiểm tra `audit_logs` trong Emulator UI (ai/khi nào/field nào/lý do) |

### UP-03 · Customer xem & sửa thông tin của mình — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Customer → tab **Hồ sơ** | Hero card + "Thông tin liên hệ" + "Thông tin định danh" |
| 2 | Chỉnh sửa → sửa Họ tên/SĐT/Địa chỉ → Lưu | Thành công; Email chỉ đọc |
| 3 | Quan sát phần định danh | Badge "Cần NV hỗ trợ" — customer **không tự sửa** mã KH/eKYC |

### UP-04 · Tìm kiếm KH (officer) — P1

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Officer → icon kính lúp cạnh "FinDDataTable" | Ô tìm kiếm hiện ra |
| 2 | Gõ "nguyen" / "chau" / "0901" | Lọc theo tên/email/SĐT, **không phân biệt dấu**; không có kết quả → báo rõ |

### UP-05 · Phân quyền chéo RBAC — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | So sánh 2 scaffold | Customer: 4 tab (Trang chủ/Tiện ích/Bản đồ/AI). Officer: 3 tab (KH/eKYC/Lãi suất) — hoàn toàn khác |
| 2 | Customer cố ghi `role`/`ekycStatus`/`balance` trực tiếp Firestore | `firestore.rules` **chặn** — chỉ Cloud Functions mới ghi được |

---

## 2. SECURITY REQUIREMENTS — Đăng nhập, eKYC, 2FA

> *"login screen... eKYC to identify customers... officers support biometric data... image used to verify high-value activities. All transactions must pass 2FA (OTP)..."*

### SEC-01 · Đăng nhập — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Sai password | "Email hoặc mật khẩu không đúng", không crash |
| 2 | Đúng customer / officer | Vào đúng scaffold |
| 3 | Quên mật khẩu → email bất kỳ | **Luôn báo thành công** (chống dò email), cooldown 60s |
| 4 | Logout → login lại | Session cũ xóa sạch |

### SEC-02 · eKYC enroll + officer duyệt — P0 ⭐ (điện thoại thật)

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Customer UNVERIFIED → Profile → thẻ eKYC → "Chụp ảnh eKYC" | Xin quyền camera |
| 2 | Từ chối quyền | Error State + nút "Cấp quyền" → Settings |
| 3 | Quét 3 bước liveness (nhìn thẳng → chớp mắt → quay trái) | Tự capture đúng 1 lần; progress sáng dần, không đứng im |
| 4 | Upload xong | Hồ sơ → **PENDING**, ảnh lưu Firestore (đã nén <250KB) |
| 5 | Officer → tab **eKYC** → thấy queue PENDING kèm ảnh → **Duyệt** | `ekycStatus` → VERIFIED; customer profile hiện "Đã xác thực", ẩn nút chụp |
| 6 | Customer đã VERIFIED → Profile/Dashboard | Chỉ hiện badge "Đã xác thực"; quick action eKYC vẫn dùng được cho verify GD lớn |

### SEC-03 · Xác thực sinh trắc học cho GD giá trị cao — P0 ⭐

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Chuyển **≥ 20.000.000₫** | Bắt buộc màn quét mặt (camera trước, 3 bước liveness) → quét xong **TỰ ĐỘNG** mở OTP sheet |
| 2 | Customer chưa VERIFIED mà chuyển ≥20tr | Bị chặn, yêu cầu eKYC trước |
| 3 | Quét xong nhưng token hết hạn (>3 phút) / dùng lại | Server từ chối — token single-use, mark `used` |
| 4 | (Máy có vân tay/mặt) trước OTP mọi GD | Hiện BiometricPrompt; hủy → không đi tiếp |

> ⚠️ **Giới hạn kiến trúc (ghi vào báo cáo)**: `verifyHighValueFace` so sánh embedding client gửi với embedding đã enroll — chưa face-match server-side. Trade-off chấp nhận được cho đồ án.

### SEC-04 · 2FA OTP mọi giao dịch tiền — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Mọi luồng tiền (chuyển khoản, tiện ích, nạp cổng, rút/nạp) | Bắt buộc OTP 6 số trước khi trừ/cộng tiền |
| 2 | Sai OTP | Báo lỗi; **`otp_sessions.attempts` tăng trong Firestore** — sai 5 lần khóa phiên |
| 3 | Resend OTP | Cooldown 60s; cùng `idempotencyKey` → không trừ tiền kép |
| 4 | Double-tap xác nhận | Chỉ ghi nhận **1 giao dịch** |

### SEC-05 · Mã PIN giao dịch — P0 ⭐ (tính năng thêm, tăng điểm Security)

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Profile → "Mã PIN giao dịch" → đặt PIN + nhập lại | Lưu hash SHA-256+salt server-side (không plaintext) |
| 2 | Chuyển tiền → sau biometric → sheet nhập PIN | Đúng PIN mới tới OTP |
| 3 | Sai PIN | Shake + "không đúng"; **sai 5 lần → khóa 15 phút** |
| 4 | Resend OTP | Không phải nhập lại PIN |
| 5 | Chưa cài PIN mà chuyển tiền | Bị chặn, hướng dẫn vào Profile cài trước |

### SEC-06 · Audit trail — P1

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Officer tạo/sửa KH, duyệt eKYC | `audit_logs` ghi đủ: ai, action, target, lý do, timestamp |
| 2 | `firestore.rules` | Mọi collection tiền `write:false` phía client — chỉ Cloud Functions ghi |

---

## 3. ACCOUNT MANAGEMENT — Quản lý tài khoản

> *"view information about accounts... three types: checking, saving, mortgage... different view... profitable rates and profits per month of saving... officers modify profitable rates... mortgage monthly/every two weeks... transactional history... deposit or withdraw"*

### AC-01 · 3 loại TK, view khác nhau — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Dashboard customer | CHECKING (số dư) + SAVING (lãi suất % + lợi nhuận/tháng) + MORTGAGE (số tiền trả hàng tháng + kỳ hạn) — mỗi loại 1 card khác nhau |
| 2 | Bấm vào từng TK | Màn detail riêng theo loại (SavingDetailScreen có profit projection) |

### AC-02 · Số dư + lịch sử GD — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Icon mắt ẩn/hiện số dư | `••••••`, font JetBrains Mono tnum không nhảy layout |
| 2 | Sau mỗi giao dịch | Số dư cập nhật realtime; lịch sử hiện GD mới nhất đúng amount/direction |
| 3 | Lọc lịch sử theo tháng | Chatbot action "lịch sử tháng này" → filter đúng |

### AC-03 · Officer chỉnh lãi suất tiết kiệm — P0 ⭐

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Officer → tab **Lãi suất** (icon %) | Màn OfficerInterestRateScreen hiện rate hiện tại |
| 2 | Sửa % lãi → Lưu | Callable `updateInterestRate` → rate mới áp dụng |
| 3 | Customer mở lại SAVING | Thấy lãi suất + lợi nhuận/tháng **theo rate mới** |

### AC-04 · Nạp / Rút tiền — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Deposit/Withdraw → chọn TK → số tiền → xác nhận | Qua đủ lớp: biometric → PIN → OTP → số dư cập nhật đúng |
| 2 | Rút vượt số dư | Bị chặn trước khi trừ |

---

## 4. TRANSACTION MANAGEMENT — Giao dịch

> *"verify if a transaction is allowed and valid before persisting... transfers to same bank or different banks... integrated with payment services such as VNPay or Stripe"*

### TR-01 · Chuyển khoản nội bộ — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | CHECKING → SAVING 500k | biometric → PIN → OTP → thành công, số dư đúng |
| 2 | Sai OTP / sai PIN / vượt số dư / tự chuyển | Đều bị chặn với thông báo rõ |
| 3 | Biên lai → Back | Không quay lại form cũ (backstack sạch) |

### TR-02 · Chuyển liên ngân hàng + phí — P1

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | VCB 1tr | Phí 5.500₫ hiện trước confirm |
| 2 | TCB | Phí 0₫ · MBB | Phí 3.300₫ · <500k | Miễn phí |
| 3 | STK đuôi `0000` | FAILED (mô phỏng bank từ chối) |

### TR-03 · Payment gateway (VNPay/Stripe-equivalent) — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Nạp tiền qua cổng → nhập amount + TK | Thấy phí + tổng (font tnum) |
| 2 | Double-tap tiếp tục | Chỉ 1 OTP session |
| 3 | OTP đúng | Session PENDING → SUCCESS, số dư cộng đúng, idempotent |
| 4 | Sai OTP | Counter `attempts` tăng (đã fix), không tạo session |
| 5 | Màn kết quả | Nút "Mở trang thanh toán" **chỉ hiện URL https://** (đã fix chặn http) |

### TR-04 · Validate trước khi persist — P1

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Amount âm/0, STK sai định dạng, TK không tồn tại | Cloud Function reject `invalid-argument`, không ghi DB |
| 2 | Check `transactions` trong Emulator UI | Mọi GD đều có `idempotencyKey`, `otpSessionId`, trạng thái rõ ràng |

---

## 5. UTILITIES — Tiện ích

> *"pay electricity and water bills... deposit to phone account... buy flight tickets, movie tickets, book hotel rooms or pay e-commerce"*

### UT-01 · Điện & nước — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Tiện ích → Điện/Nước → mã KH từ seed | Tra cứu bill đúng số tiền |
| 2 | Thanh toán + OTP | Trừ tiền, bill → PAID |
| 3 | Trả lần 2 | Bị chặn (đã PAID) |

### UT-02 · Nạp điện thoại — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Tiện ích → Điện thoại → SĐT + nhà mạng + mệnh giá | OTP → trừ đúng số tiền |

### UT-03 · Vé phim / máy bay / khách sạn / TMĐT — P1

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Tiện ích → Vé phim → suất chiếu → chọn ghế | Ghế SOLD bị disable; thanh toán → SOLD; biên lai có mã vé/ghế |
| 2 | Các category còn lại (FLIGHT/HOTEL/ECOMMERCE) | Mở được flow tương ứng (placeholder/checkout) — không crash |

---

## 6. NAVIGATION — Bản đồ & chỉ đường

> *"locate their location... view of users on the map and locations of all nearby bank offices... intelligent recommendations for the shortest walking path"*

### NV-01 · Bản đồ chi nhánh — P1

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Tab Bản đồ | 6 marker chi nhánh, sắp xếp gần→xa theo GPS (fallback Q.1 nếu từ chối quyền) |
| 2 | Bấm chi nhánh → "Dẫn đường đi bộ" | Polyline + sheet khoảng cách/thời gian; route tính lại theo vị trí mới |
| 3 | Thiếu `MAPS_API_KEY` | Không crash; tile trắng (ghi nhận, điền key để demo đẹp) |

---

## 7. AI CHATBOT

> *"intelligent chatbot... answers with links to the requested activities: pay phone services, monthly bills, view transactions"*

### AI-01 · Chat + action deep link — P0

| Bước | Thao tác | Kết quả mong đợi |
|---|---|---|
| 1 | Tab AI → "tôi có bao nhiêu tiền" | Trả **số dư thật** từ Firestore (rule-based fallback khi không có GEMINI_API_KEY) |
| 2 | "nạp điện thoại giúp tôi" / "thanh toán hóa đơn điện" | Reply kèm Action Button → mở đúng màn Tiện ích |
| 3 | "lịch sử giao dịch tháng này" | Tóm tắt thu/chi tháng thật + nút xem lịch sử |
| 4 | "chi nhánh gần nhất" / "chuyển tiền" / "ekyc" | Action điều hướng đúng route |
| 5 | Chờ reply / double-tap gửi / tắt mạng | Shimmer typing, chống double-send, offline báo lỗi rõ |

> 💡 Thiết kế an toàn: chatbot **chỉ đọc** dữ liệu tổng hợp + trả deep link — không tự thực hiện GD bỏ qua OTP (đúng security requirement).

---

## 8. TECHNICAL REQUIREMENTS

| Yêu cầu đề | Trạng thái | Evidence |
|---|---|---|
| Android app | ✅ | Jetpack Compose + Hilt, minSdk 26 |
| Cloud database | ✅ | **Firebase Firestore** (cloud, không phải SQLite local) + Auth + Functions + Storage |
| Deploy Google Play | ⚠️ | Chưa deploy — cần tài khoản Play Console ($25) + ký release. Có `keystore.properties` + `assembleRelease` sẵn; nếu không kịp thì ghi vào báo cáo là hạn chế |
| Project report | 📄 | Cần viết: Analysis & Design (class/ERD/use case), Implementation, UI — dùng `docs/` + ERD_V1.md làm nền |
| Demo video | 🎬 | Quay màn hình theo kịch bản §10 |

---

## 9. Kịch bản demo 15 phút (theo đúng thứ tự đề)

1. **User profiles**: officer login → tạo KH mới → customer login → tự sửa SĐT → officer sửa lại kèm lý do → chỉ `audit_logs`
2. **Security**: login sai → đúng → quên MK (luôn báo thành công) → customer2 quét eKYC → officer duyệt → chuyển 20tr quét mặt → OTP
3. **PIN giao dịch**: Profile cài PIN `123456` → chuyển tiền thấy lớp PIN → sai 5 lần khóa
4. **Account mgmt**: Dashboard 3 loại TK → SAVING xem lãi/lợi nhuận → officer tab Lãi suất đổi rate → customer thấy rate mới → nạp/rút
5. **Transaction**: chuyển nội bộ 500k (biometric→PIN→OTP→biên lai) → liên ngân hàng VCB thấy phí → STK `0000` FAILED
6. **Utilities**: tra bill điện → trả → trả lại bị chặn → nạp thẻ
7. **Navigation**: bản đồ 6 chi nhánh → dẫn đường đi bộ
8. **Chatbot**: "tôi có bao nhiêu tiền" → số dư thật → bấm action mở chuyển tiền

---

## 10. Xử lý sự cố nhanh

| Triệu chứng | Nguyên nhân | Fix |
|---|---|---|
| "Mạng không khả dụng" / mọi call fail | Điện thoại mất `adb reverse` / emulator chết | Check `adb reverse --list`; restart emulator suite |
| Bảng KH hiện tên lạ (Trần Thị Mai…) | APK **không flag** → data mock | Build lại `-PuseFirebaseEmulator=true` |
| `INSTALL_FAILED_USER_RESTRICTED` | Phone chặn install USB | Bật "Install via USB" / xác nhận popup |
| "No connected devices" | adb stale | `adb kill-server && adb start-server` |
| Crash `INVALID_REFRESH_TOKEN` | Emulator restart → token cũ | `adb shell pm clear com.haitech.find` |
| OTP không hiện | Functions emulator chưa load | Check port 5001 |
| eKYC progress đứng im | APK cũ trước fix | Cài bản mới nhất |
| Thẻ eKYC đã VERIFIED vẫn hiện nút chụp | APK cũ | Bản mới chỉ hiện badge |
