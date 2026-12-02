package com.haitech.find.core.designsystem.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Bộ icon nét dày đơn sắc — chuyển thể 1:1 từ các SVG `ph-icon` trong `change ui.html`.
 *
 * Đặc tả đường nét (`.ph-icon`): `stroke-width: 2.25`, `stroke-linecap: round`,
 * `stroke-linejoin: round`, `fill: none`, `stroke: currentColor`.
 *
 * Tất cả icon chỉ dùng MỘT màu (đơn sắc) và được tô màu khi hiển thị qua tham số `tint`
 * của `Icon(...)`. KHÔNG dùng Emoji hay icon đa sắc.
 */
object FinDIcons {
    val Eye: ImageVector =
        brutalIcon(
            name = "FinD.Eye",
            paths =
                listOf(
                    "M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7-10-7-10-7Z",
                    "M12 12m-3 0a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
                ),
        )

    val EyeOff: ImageVector =
        brutalIcon(
            name = "FinD.EyeOff",
            paths =
                listOf(
                    "M9.88 9.88a3 3 0 1 0 4.24 4.24",
                    "M10.73 5.08A10.43 10.43 0 0 1 12 5c6.5 0 10 7 10 7a13.16 13.16 0 0 1-1.67 2.68",
                    "M6.61 6.61A13.53 13.53 0 0 0 2 12s3.5 7 10 7a9.74 9.74 0 0 0 5.39-1.61",
                    "m2 2 20 20",
                ),
        )

    /** Mũi tên quay lại (tự lật hướng theo RTL). */
    val ArrowLeft: ImageVector =
        brutalIcon(
            name = "FinD.ArrowLeft",
            autoMirror = true,
            paths = listOf("m15 18-6-6 6-6"),
        )

    /** Dấu tích — dùng cho trạng thái thành công. */
    val Check: ImageVector =
        brutalIcon(
            name = "FinD.Check",
            paths = listOf("m5 12 5 5L20 7"),
        )

    val CheckCircle: ImageVector =
        brutalIcon(
            name = "FinD.CheckCircle",
            paths =
                listOf(
                    "M12 12m-9 0a9 9 0 1 0 18 0a9 9 0 1 0-18 0",
                    "m8.5 12 2.5 2.5 4.5-5",
                ),
        )

    val AlertCircle: ImageVector =
        brutalIcon(
            name = "FinD.AlertCircle",
            paths =
                listOf(
                    "M12 12m-9 0a9 9 0 1 0 18 0a9 9 0 1 0-18 0",
                    "M12 8h.01",
                    "M12 12v4",
                ),
        )

    val AlertTriangle: ImageVector =
        brutalIcon(
            name = "FinD.AlertTriangle",
            paths =
                listOf(
                    "M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0Z",
                    "M12 9v4",
                    "M12 17h.01",
                ),
        )

    /** Hộp thư/khay trống — dùng cho trạng thái rỗng. */
    val Inbox: ImageVector =
        brutalIcon(
            name = "FinD.Inbox",
            paths =
                listOf(
                    "M6 2 3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4Z",
                    "M3 6h18",
                    "M16 10a4 4 0 0 1-8 0",
                ),
        )

    /** Mũi tên sang phải (tự lật hướng theo RTL). */
    val ArrowRight: ImageVector =
        brutalIcon(
            name = "FinD.ArrowRight",
            autoMirror = true,
            paths = listOf("M5 12h14", "m13 6 6 6-6 6"),
        )

    /** Phong bì email — dùng cho ô nhập Email đăng nhập. */
    val Mail: ImageVector =
        brutalIcon(
            name = "FinD.Mail",
            paths =
                listOf(
                    "M5 5h14a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2Z",
                    "m3 7 9 6 9-6",
                ),
        )

    /** Ổ khoá — dùng cho ô nhập Mật khẩu. */
    val Lock: ImageVector =
        brutalIcon(
            name = "FinD.Lock",
            paths =
                listOf(
                    "M7 11h10a2 2 0 0 1 2 2v6a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-6a2 2 0 0 1 2-2Z",
                    "M8 11V7a4 4 0 0 1 8 0v4",
                ),
        )

    /** Toà nhà ngân hàng — dùng cho logo chip màn hình đăng nhập. */
    val Bank: ImageVector =
        brutalIcon(
            name = "FinD.Bank",
            paths =
                listOf(
                    "M3 21h18",
                    "M4 10h16",
                    "M5 6l7-3 7 3",
                    "M6 10v8",
                    "M10 10v8",
                    "M14 10v8",
                    "M18 10v8",
                ),
        )

    /** Vân tay — dùng cho hành động đăng nhập/mở khoá sinh trắc học. */
    val Fingerprint: ImageVector =
        brutalIcon(
            name = "FinD.Fingerprint",
            paths =
                listOf(
                    "M12 10a2 2 0 0 0-2 2c0 1.02-.1 2.51-.26 4",
                    "M14 13.12c0 2.38 0 6.38-1 8.88",
                    "M17.29 21.02c.12-.6.43-2.3.5-3.02",
                    "M2 12a10 10 0 0 1 18-6",
                    "M2 16h.01",
                    "M21.8 16c.2-2 .131-5.354 0-6",
                    "M5 19.5C5.5 18 6 15 6 12a6 6 0 0 1 .34-2",
                    "M8.65 22c.21-.66.45-1.32.57-2",
                    "M9 6.8a6 6 0 0 1 9 5.2v2",
                ),
        )

    /** Phím xoá lùi — dùng cho bàn phím số màn hình khoá app. */
    val Backspace: ImageVector =
        brutalIcon(
            name = "FinD.Backspace",
            paths =
                listOf(
                    "M20 5H9l-7 7 7 7h11a2 2 0 0 0 2-2V7a2 2 0 0 0-2-2Z",
                    "m18 9-6 6",
                    "m12 9 6 6",
                ),
        )

    /** Hai mũi tên ngược chiều (lên/xuống) — hành động "Chuyển tiền". */
    val SwapVertical: ImageVector =
        brutalIcon(
            name = "FinD.SwapVertical",
            paths =
                listOf(
                    "M7 16V4m0 0-4 4m4-4 4 4",
                    "M17 8v12m0 0 4-4m-4 4-4-4",
                ),
        )

    /** Đồng hồ — mục "Lịch sử giao dịch". */
    val Clock: ImageVector =
        brutalIcon(
            name = "FinD.Clock",
            paths =
                listOf(
                    "M12 12m-9 0a9 9 0 1 0 18 0a9 9 0 1 0-18 0",
                    "M12 7v5l3 2",
                ),
        )

    /** Thẻ ngân hàng — TK thanh toán / nạp cổng. */
    val CreditCard: ImageVector =
        brutalIcon(
            name = "FinD.CreditCard",
            paths =
                listOf(
                    "M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2Z",
                    "M2 10h20",
                    "M6 15h4",
                ),
        )

    /** Khiên kèm dấu tích — trạng thái/nút eKYC. */
    val ShieldCheck: ImageVector =
        brutalIcon(
            name = "FinD.ShieldCheck",
            paths =
                listOf(
                    "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10Z",
                    "m9 12 2 2 4-4",
                ),
        )

    /** Heo đất — tài khoản tiết kiệm (Saving). */
    val PiggyBank: ImageVector =
        brutalIcon(
            name = "FinD.PiggyBank",
            paths =
                listOf(
                    "M19 5c-1.5 0-2.8 1.4-3 2-3.5-1.5-11-.3-11 5 0 1.8 0 3 2 4.5V20h4v-2h3v2h4v-4c1-.5 1.7-1 2-2h2v-4h-2c0-1-.5-1.5-1-2V5Z",
                ),
        )

    /** Ngôi nhà — khoản vay trả góp (Mortgage). */
    val Home: ImageVector =
        brutalIcon(
            name = "FinD.Home",
            paths =
                listOf(
                    "M3 10.5 12 3l9 7.5V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1Z",
                ),
        )

    /** Chân dung người dùng — avatar hồ sơ. */
    val User: ImageVector =
        brutalIcon(
            name = "FinD.User",
            paths =
                listOf(
                    "M12 8m-4 0a4 4 0 1 0 8 0a4 4 0 1 0-8 0",
                    "M4 20a8 8 0 0 1 16 0",
                ),
        )

    /** Đăng xuất — cửa ra kèm mũi tên. */
    val Logout: ImageVector =
        brutalIcon(
            name = "FinD.Logout",
            paths =
                listOf(
                    "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4",
                    "M16 17l5-5-5-5M21 12H9",
                ),
        )

    /** Kính lúp — ô tìm kiếm danh mục Tiện ích. */
    val Search: ImageVector =
        brutalIcon(
            name = "FinD.Search",
            paths =
                listOf(
                    "M11 11m-7 0a7 7 0 1 0 14 0a7 7 0 1 0-14 0",
                    "m20 20-3.5-3.5",
                ),
        )

    /** Điện thoại — danh mục "Điện thoại" (nạp tiền/data). */
    val Smartphone: ImageVector =
        brutalIcon(
            name = "FinD.Smartphone",
            paths =
                listOf(
                    "M8 2h8a2 2 0 0 1 2 2v16a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2Z",
                    "M12 18h.01",
                ),
        )

    /** Tia chớp — danh mục "Hóa đơn điện" (EVN). */
    val Bolt: ImageVector =
        brutalIcon(
            name = "FinD.Bolt",
            paths = listOf("M13 2 3 14h9l-1 8 10-12h-9l1-8Z"),
        )

    /** Giọt nước — danh mục "Hóa đơn nước". */
    val WaterDrop: ImageVector =
        brutalIcon(
            name = "FinD.WaterDrop",
            paths = listOf("M12 2.69 17.66 8.35a8 8 0 1 1-11.31 0Z"),
        )

    /** Máy bay — danh mục "Vé máy bay". */
    val Plane: ImageVector =
        brutalIcon(
            name = "FinD.Plane",
            paths =
                listOf(
                    "M17.8 19.2 16 11l3.5-3.5C21 6 21.5 4 21 3c-1-.5-3 0-4.5 1.5L13 8 4.8 6.2c-.5-.1-.9.1-1.1.5l-.3.5" +
                        "c-.2.5-.1 1 .3 1.3L9 12l-2 3H4l-1 1 3 2 2 3 1-1v-3l3-2 3.5 5.3c.3.4.8.5 1.3.3l.5-.2c.4-.3.6-.7.5-1.2Z",
                ),
        )

    /** Toà nhà khách sạn — danh mục "Khách sạn". */
    val Hotel: ImageVector =
        brutalIcon(
            name = "FinD.Hotel",
            paths =
                listOf(
                    "M3 21h18",
                    "M5 21V5a2 2 0 0 1 2-2h10a2 2 0 0 1 2 2v16",
                    "M9 7h2M13 7h2M9 11h2M13 11h2",
                    "M9 21v-5h6v5",
                ),
        )

    /** Cuộn phim — danh mục "Vé xem phim". */
    val Movie: ImageVector =
        brutalIcon(
            name = "FinD.Movie",
            paths =
                listOf(
                    "M4 5h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2Z",
                    "M7 5v14M17 5v14",
                    "M2 9.5h5M17 9.5h5M2 14.5h5M17 14.5h5",
                ),
        )

    /** Túi mua sắm — danh mục "Mua sắm / TMĐT". */
    val ShoppingBag: ImageVector =
        brutalIcon(
            name = "FinD.ShoppingBag",
            paths =
                listOf(
                    "M6 2 3 6v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V6l-3-4Z",
                    "M3 6h18",
                    "M16 10a4 4 0 0 1-8 0",
                ),
        )

    /** Robot — đầu màn AI Chat "Trợ lý Fin.D". */
    val Robot: ImageVector =
        brutalIcon(
            name = "FinD.Robot",
            paths =
                listOf(
                    "M5 8h14a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-8a2 2 0 0 1 2-2Z",
                    "M12 8V4M8 4h8",
                    "M9 13h.01M15 13h.01M9 17h6",
                ),
        )

    /** Máy bay giấy — nút gửi tin nhắn AI Chat. */
    val Send: ImageVector =
        brutalIcon(
            name = "FinD.Send",
            paths =
                listOf(
                    "M22 2 11 13",
                    "M22 2l-7 20-4-9-9-4 20-7Z",
                ),
        )

    /** Camera — xác thực eKYC / quyền truy cập camera. */
    val Camera: ImageVector =
        brutalIcon(
            name = "FinD.Camera",
            paths =
                listOf(
                    "M23 19a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4l2-3h6l2 3h4a2 2 0 0 1 2 2Z",
                    "M12 13m-4 0a4 4 0 1 0 8 0a4 4 0 1 0-8 0",
                ),
        )

    /** Ghim bản đồ — chi nhánh Fin.D trên bản đồ. */
    val MapPin: ImageVector =
        brutalIcon(
            name = "FinD.MapPin",
            paths =
                listOf(
                    "M20 10c0 4.99-5.54 10.19-7.4 11.8a1 1 0 0 1-1.2 0C9.54 20.19 4 14.99 4 10a8 8 0 0 1 16 0Z",
                    "M12 10m-3 0a3 3 0 1 0 6 0a3 3 0 1 0-6 0",
                ),
        )

    /** Ghim bản đồ gạch chéo — trạng thái chưa có quyền vị trí. */
    val MapPinOff: ImageVector =
        brutalIcon(
            name = "FinD.MapPinOff",
            paths =
                listOf(
                    "M12.75 7.09a3 3 0 0 1 2.16 2.16",
                    "M17.07 17.07c-1.63 2.17-3.53 3.91-4.47 4.73a1 1 0 0 1-1.2 0C9.54 20.19 4 14.99 4 10a8 8 0 0 1 1.43-4.57",
                    "M8.48 2.82A8 8 0 0 1 20 10c0 1.18-.31 2.38-.81 3.53",
                    "M9.13 9.13a3 3 0 0 0 3.74 3.74",
                    "m2 2 20 20",
                ),
        )

    /** Mũi tên điều hướng — thẻ đường đi bộ ngắn nhất. */
    val Navigation: ImageVector =
        brutalIcon(
            name = "FinD.Navigation",
            paths = listOf("M3 11 22 2l-9 19-2-8-8-2Z"),
        )

    /** Dấu cộng — nút tạo mới (Officer tạo khách hàng). */
    val Plus: ImageVector =
        brutalIcon(
            name = "FinD.Plus",
            paths = listOf("M12 5v14", "M5 12h14"),
        )

    /** Ảnh/Thư viện — nút tải ảnh eKYC từ gallery. */
    val Image: ImageVector =
        brutalIcon(
            name = "FinD.Image",
            paths =
                listOf(
                    "M5 3h14a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2Z",
                    "M9 9m-2 0a2 2 0 1 0 4 0a2 2 0 1 0-4 0",
                    "m21 15-3.5-3.5a1.5 1.5 0 0 0-2.12 0L6 20",
                ),
        )

    /** Xoay lại/chụp lại — nút retake trong màn preview eKYC. */
    val RotateCcw: ImageVector =
        brutalIcon(
            name = "FinD.RotateCcw",
            paths =
                listOf(
                    "M3 12a9 9 0 1 0 3-6.7",
                    "M3 4v5h5",
                ),
        )

    /** Dấu nhân (X) — đóng / bỏ chọn / từ chối. */
    val Close: ImageVector =
        brutalIcon(
            name = "FinD.Close",
            paths = listOf("M18 6 6 18", "m6 6 12 12"),
        )

    /** Ký hiệu phần trăm — điều chỉnh lãi suất tiết kiệm. */
    val Percent: ImageVector =
        brutalIcon(
            name = "FinD.Percent",
            paths =
                listOf(
                    "M19 5 5 19",
                    "M6.5 6.5m-2.5 0a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0",
                    "M17.5 17.5m-2.5 0a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0-5 0",
                ),
        )

    /** Nhóm người dùng — thống kê số khách hàng của Officer. */
    val Users: ImageVector =
        brutalIcon(
            name = "FinD.Users",
            paths =
                listOf(
                    "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
                    "M9 7m-4 0a4 4 0 1 0 8 0a4 4 0 1 0-8 0",
                    "M22 21v-2a4 4 0 0 0-3-3.87",
                    "M16 3.13a4 4 0 0 1 0 7.75",
                ),
        )

    /** Người dùng kèm dấu cộng — hành động tạo tài khoản khách hàng. */
    val UserPlus: ImageVector =
        brutalIcon(
            name = "FinD.UserPlus",
            paths =
                listOf(
                    "M9 8m-4 0a4 4 0 1 0 8 0a4 4 0 1 0-8 0",
                    "M2 20a7 7 0 0 1 14 0",
                    "M19 8v6",
                    "M16 11h6",
                ),
        )

    /** Mặt trời — chế độ giao diện Sáng (Light). */
    val Sun: ImageVector =
        brutalIcon(
            name = "FinD.Sun",
            paths =
                listOf(
                    "M12 12m-4 0a4 4 0 1 0 8 0a4 4 0 1 0-8 0",
                    "M12 2v2",
                    "M12 20v2",
                    "M4.93 4.93l1.41 1.41",
                    "M17.66 17.66l1.41 1.41",
                    "M2 12h2",
                    "M20 12h2",
                    "M6.34 17.66l-1.41 1.41",
                    "M19.07 4.93l-1.41 1.41",
                ),
        )

    /** Vầng trăng khuyết — chế độ giao diện Tối (Dark). */
    val Moon: ImageVector =
        brutalIcon(
            name = "FinD.Moon",
            paths = listOf("M21 12.79A9 9 0 1 1 11.21 3 7 7 0 0 0 21 12.79Z"),
        )

    /** Quả địa cầu — lựa chọn ngôn ngữ. */
    val Globe: ImageVector =
        brutalIcon(
            name = "FinD.Globe",
            paths =
                listOf(
                    "M12 12m-9 0a9 9 0 1 0 18 0a9 9 0 1 0-18 0",
                    "M3 12h18",
                    "M12 3a15 15 0 0 1 0 18a15 15 0 0 1 0-18Z",
                ),
        )
}

/** Độ dày nét chuẩn của bộ icon: `stroke-width: 2.25` (theo `.ph-icon`). */
private const val ICON_STROKE_WIDTH = 2.25f

/**
 * Tạo [ImageVector] đơn sắc fill:none, stroke 2.25, linecap/linejoin tròn — đúng chuẩn `.ph-icon`.
 * Màu nét được đặt mặc định là đen và luôn bị ghi đè bởi `tint` khi render qua `Icon(...)`.
 */
private fun brutalIcon(
    name: String,
    paths: List<String>,
    autoMirror: Boolean = false,
): ImageVector {
    val builder =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = autoMirror,
        )
    paths.forEach { path ->
        builder.addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = ICON_STROKE_WIDTH,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }
    return builder.build()
}
