# Fin.D — Brand Guidelines (Bộ nhận diện Thương hiệu)

## 1. Định vị

- **Tên ngân hàng / Ứng dụng:** **Fin.D** (*Finance Digital — Ngân hàng số thế hệ mới*).
- **Tagline:** *Fast. Transparent. Secure.*

## 2. Logo

### Logo Mark

Hình khối chữ **D** cách điệu từ tấm khiên bảo mật (FinTech Security), kết hợp đường cắt nghiêng chữ **F** màu xanh ngọc bích (`#059669`) biểu trưng cho dòng tiền thông suốt và tăng trưởng.

- File vector: [`ic_find_logo_mark.xml`](../app/src/main/res/drawable/ic_find_logo_mark.xml) — vẽ toàn bộ nét trong vùng an toàn (**safe-zone** tọa độ `34..74` trên khung `108x108dp`).
- Nền Adaptive Icon: [`ic_find_logo_bg.xml`](../app/src/main/res/drawable/ic_find_logo_bg.xml) — Deep Navy Gradient.

### Wordmark

- `Fin` — font **Inter** Bold.
- `.D` — font **JetBrains Mono** Bold, `fontFeatureSettings = "tnum"`, màu Emerald.

### Composable

- [`FinDLogo.kt`](../app/src/main/java/com/haitech/find/core/designsystem/component/FinDLogo.kt) — tham số `isDarkSurface` tự chuyển chữ `Fin` sang màu trắng trên nền tối, giữ điểm nhấn `.D` màu Emerald.

## 3. Hệ màu chuẩn

| Vai trò | Tên | Hex |
| :--- | :--- | :--- |
| Primary | Trust Navy | `#0F172A` |
| Accent | Growth Emerald | `#059669` |
| Surface Light | — | `#F8FAFC` |
| Surface Dark | — | `#1E293B` |

Ánh xạ trong code: `FinDNavyPrimary` (`#0F172A`), `FinDEmeraldAccent` (`#059669`), `FinDBackground` (`#F8FAFC`), `NavySurface` (`#1E293B`) — xem [`Color.kt`](../app/src/main/java/com/haitech/find/core/designsystem/theme/Color.kt).

## 4. Typography

- `Inter` — văn bản đọc.
- `JetBrains Mono` (`fontFeatureSettings = "tnum"`) — toàn bộ số liệu tài chính và chữ `.D` trên wordmark.

Xem [`Type.kt`](../app/src/main/java/com/haitech/find/core/designsystem/theme/Type.kt).

## 5. Lưu ý kỹ thuật

- Logo dùng chung vùng an toàn để không bị cắt viền trên Adaptive Icon của các hãng (Samsung, Xiaomi, Pixel).
- Khi đặt logo trên nền Dark Navy, đặt `isDarkSurface = true` để đảm bảo độ tương phản.
