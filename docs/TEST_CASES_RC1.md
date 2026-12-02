# Fin.D — Bộ Test Case Bug Bash RC1 (Manual E2E)

> Phiên bản: RC1 (`1.0.0-rc1`) | Môi trường: Firebase Emulator + AVD/thiết bị thật
> Chuẩn bị trước mỗi phiên test:
> ```powershell
> cd D:\fin.d\Fin.D\firebase
> firebase emulators:start          # terminal 1
> npx ts-node scripts/seed.ts       # terminal 2 (khi emulator đã sẵn sàng)
> ```
> Build app: `./gradlew installDebug -PuseFirebaseEmulator=true` (JAVA_HOME=`D:\appproject\jbr`)
>
> **Tài khoản demo:** Customer `customer@find.vn` / `Customer@123` · Officer `officer@find.vn` / `Officer@123`
> **Quy ước:** P0 = crash/sai số dư (blocker) · P1 = lỗi luồng/lệch UI · P2 = polish.
> Cột **Kết quả**: tick khi PASS, ghi BUG-xxx khi FAIL (kèm logcat/screenshot).

---

## TC-01 · Auth & Phân quyền (RBAC)

| ID | Ưu tiên | Tiền điều kiện | Các bước | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|---|
| TC-01.1 | P0 | App đã cài | Nhập sai email/password → Đăng nhập | Báo "Email hoặc mật khẩu không đúng", không crash | [ ] |
| TC-01.2 | P0 | — | Đăng nhập `customer@find.vn` / `Customer@123` | Vào CustomerScaffold 4 tab (Trang chủ, Tiện ích, Bản đồ, AI) | [ ] |
| TC-01.3 | P0 | — | Đăng nhập `officer@find.vn` / `Officer@123` | Vào OfficerScaffold (dashboard/queue), không thấy tab customer | [ ] |
| TC-01.4 | P1 | Đã login customer | Bấm Đăng xuất → đăng nhập lại | Về màn login sạch, session cũ xóa | [ ] |
| TC-01.5 | P0 | Emulator vừa restart (token cũ vô hiệu) | Mở lại app khi còn session cũ | **Không crash** — tự signOut về màn login (fix INVALID_REFRESH_TOKEN) | [ ] |
| TC-01.6 | P1 | — | Quên mật khẩu với email bất kỳ | Luôn báo thành công (chống user enumeration), không lộ email tồn tại | [ ] |

## TC-02 · Tài khoản & Số dư

| ID | Ưu tiên | Tiền điều kiện | Các bước | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|---|
| TC-02.1 | P0 | Login customer | Mở Trang chủ | Thấy 3 loại TK: CHECKING 25.500.000₫ / SAVING 180.000.000₫ / MORTGAGE 1.250.000.000₫ | [ ] |
| TC-02.2 | P1 | — | Bấm icon ẩn/hiện số dư | Số tiền ↔ `••••••`, không lộ số | [ ] |
| TC-02.3 | P1 | — | Quan sát font số tiền | JetBrains Mono / tabular-nums, không nhảy layout khi số thay đổi | [ ] |
| TC-02.4 | P1 | Tắt mạng máy ảo | Mở app | Skeleton Loading (không Spinner vô hạn); có OfflineBanner khi mất mạng | [ ] |

## TC-03 · Chuyển tiền + OTP 2FA + eKYC

| ID | Ưu tiên | Tiền điều kiện | Các bước | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|---|
| TC-03.1 | P0 | Login customer | Chuyển nội bộ: TK nguồn CHECKING → TK đích SAVING, 500.000₫ | Nhập OTP 6 số → thành công, số dư trừ/cộng đúng | [ ] |
| TC-03.2 | P0 | — | Nhập sai OTP | Shake + báo lỗi inline; nhập đúng → thành công | [ ] |
| TC-03.3 | P0 | — | Bấm gửi lại OTP liên tục | Đếm ngược 60s khóa nút resend; sai 5 lần → khóa phiên | [ ] |
| TC-03.4 | P0 | — | Chuyển cho chính mình | Bị chặn với thông báo rõ ràng | [ ] |
| TC-03.5 | P0 | — | Chuyển vượt số dư TK nguồn | Bị chặn, không trừ tiền | [ ] |
| TC-03.6 | P1 | — | Chuyển liên ngân hàng (chọn bank từ seed) | Tính phí đúng bảng (VCB 5.5k / TCB 0 / MBB 3.3k / <500k miễn phí), hiện phí trước confirm | [ ] |
| TC-03.7 | P0 | — | Chuyển ≥ 20.000.000₫ | Bắt buộc qua màn quét mặt eKYC trước OTP; quét xong **tự động** mở OTP sheet | [ ] |
| TC-03.8 | P1 | — | Sau chuyển khoản thành công → xem biên lai → bấm back | `TransferReceiptScreen` xóa backstack — không quay lại form cũ | [ ] |
| TC-03.9 | P0 | — | Double-tap nút Xác nhận OTP thật nhanh | Chỉ ghi nhận 1 giao dịch (idempotencyKey) | [ ] |

## TC-04 · eKYC (ML Kit + Face)

| ID | Ưu tiên | Tiền điều kiện | Các bước | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|---|
| TC-04.1 | P0 | Login customer, mở eKYC | Từ chối quyền Camera | Error State + nút "Cấp quyền" dẫn tới Settings | [ ] |
| TC-04.2 | P0 | — | Quét mặt qua 3 bước liveness (chớp/mở miệng/quay đầu) | Tự capture khi đủ bước, không cần bấm | [ ] |
| TC-04.3 | P0 | — | Dùng mặt khác (không phải người enroll) | Bị từ chối "không khớp", không cấp faceVerifyToken | [ ] |
| TC-04.4 | P1 | — | Kiểm tra ảnh gửi lên Firestore (Emulator UI) | `faceImageBase64` < ~250KB (đã nén 480px JPEG) | [ ] |
| TC-04.5 | P1 | — | Officer mở màn xác minh eKYC | Dùng camera sau, thấy queue đơn PENDING | [ ] |

## TC-05 · Payment Gateway (Nạp tiền qua cổng)

| ID | Ưu tiên | Tiền điều kiện | Các bước | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|---|
| TC-05.1 | P0 | Login customer | Mở Gateway Top-up → nhập số tiền + chọn TK | Thấy phí rõ ràng (font tnum), tổng tiền đúng | [ ] |
| TC-05.2 | P0 | — | Double-tap "Tiếp tục" | Chỉ tạo 1 OTP session (chống double-submit) | [ ] |
| TC-05.3 | P0 | — | Nhập OTP đúng → tạo phiên thanh toán | Session chuyển PENDING → (sandbox/emulator auto) SUCCESS, số dư cộng đúng, idempotent | [ ] |
| TC-05.4 | P0 | — | Nhập sai OTP | Báo lỗi OTP, không tạo session; OTP đúng mới đi tiếp | [ ] |
| TC-05.5 | P1 | Session PENDING | Mở `PaymentResultScreen` | Hiển thị đủ SUCCESS/PENDING/FAILED; nút "Mở trang thanh toán" chỉ hiện với URL https thật | [ ] |
| TC-05.6 | P1 | — | Bấm "Thử lại" / "Về trang chủ" | Backstack sạch, quay về form mới / HOME | [ ] |

## TC-06 · Tiện ích (Utilities) & Bản đồ

| ID | Ưu tiên | Tiền điều kiện | Các bước | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|---|
| TC-06.1 | P0 | Login customer | Tab Tiện ích → chọn "Điện thoại" → nhập SĐT | Tra cứu được nhà mạng (VIETTEL/MOBIFONE/VINAPHONE), chọn mệnh giá | [ ] |
| TC-06.2 | P0 | — | Thanh toán điện/nước có trong `utility_bills` seed | OTP → trừ tiền + bill chuyển PAID; **trả lần 2 bị chặn** | [ ] |
| TC-06.3 | P0 | — | Mua vé phim: chọn suất chiếu → chọn ghế | Ghế đã khóa bởi giao dịch khác bị disable; thanh toán xong ghế chuyển SOLD | [ ] |
| TC-06.4 | P0 | — | Resend OTP khi thanh toán tiện ích | `idempotencyKey` giữ nguyên (chống trừ tiền kép khi retry) | [ ] |
| TC-06.5 | P1 | — | Sau thanh toán → màn biên lai | Hiện mã biên lai/vé, ghế, tnum; "Về trang chủ" xóa sạch session + backstack | [ ] |
| TC-06.6 | P0 | Login customer | Tab Bản đồ | Marker 6 chi nhánh, sắp xếp gần → xa theo GPS (fallback Q.1 nếu từ chối) | [ ] |
| TC-06.7 | P1 | — | Bấm 1 chi nhánh → "Dẫn đường đi bộ" | Polyline + sheet hiện khoảng cách/thời gian; route tự tính lại mỗi lần load vị trí | [ ] |
| TC-06.8 | P1 | — | Từ chối quyền GPS | Error State + fallback tọa độ Q.1, không crash | [ ] |
| TC-06.9 | P2 | — | `MAPS_API_KEY` trống | App không crash; ghi nhận tile không load (cần key thật) | [ ] |

## TC-07 · AI Chatbot (Tab 4)

| ID | Ưu tiên | Tiền điều kiện | Các bước | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|---|
| TC-07.1 | P0 | Login customer | Mở tab AI → hỏi "tôi có bao nhiêu tiền" | Bot trả số dư thật từ Firestore (rule-based fallback) | [ ] |
| TC-07.2 | P0 | — | Hỏi "nạp điện thoại giúp tôi" | Reply kèm Action Button → bấm mở đúng màn Tiện ích | [ ] |
| TC-07.3 | P0 | — | Bấm lần lượt các Action: lịch sử GD, chuyển tiền, bản đồ, eKYC | Điều hướng đúng route, không crash | [ ] |
| TC-07.4 | P1 | — | Quan sát khi đang chờ reply | `ChatTypingShimmerBubble` (không Spinner); quick replies ẩn khi typing | [ ] |
| TC-07.5 | P1 | — | Gửi tin khi đang typing / double-tap gửi | Chống double-send; tin lỗi có nút retry | [ ] |
| TC-07.6 | P1 | — | Tắt mạng → gửi tin | OfflineBanner + báo lỗi, tin được đánh dấu failed | [ ] |
| TC-07.7 | P2 | — | Dark mode + TalkBack | Contrast WCAG AA; TalkBack đọc được vai trò tin nhắn/nút action | [ ] |

## TC-08 · Cross-cutting (Chạy cuối)

| ID | Ưu tiên | Các bước | Kết quả mong đợi | Kết quả |
|---|---|---|---|---|
| TC-08.1 | P0 | Đổi font scale lớn (Settings → Display) + màn nhỏ | Không vỡ layout, nút action chat `min 48dp`/`max 300dp` | [ ] |
| TC-08.2 | P1 | Bật Dark Mode toàn app | Theme nhất quán, bubble chat/surfaceVariant đúng màu | [ ] |
| TC-08.3 | P1 | Kill app giữa chừng (recents → vuốt) → mở lại | Về đúng màn, không mất session (trừ token hết hạn → login) | [ ] |
| TC-08.4 | P0 | Chạy `scripts\verify_rc.ps1` | Xanh 100% cả 5 bước | [ ] |

---

## Mẫu ghi bug

```
BUG-xxx | TC-xx.x | Mức P0/P1/P2 | Thiết bị/AVD | Build
Mô tả: ... | Bước tái hiện: ... | Kết quả mong đợi: ... | Logcat/screenshot: ...
```

> Sau khi fix mỗi bug: chạy lại `verify_rc.ps1` + re-test TC liên quan trước khi tick PASS.
