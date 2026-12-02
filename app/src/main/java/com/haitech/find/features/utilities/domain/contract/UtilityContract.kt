package com.haitech.find.features.utilities.domain.contract

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money

enum class UtilityCategory(
    val title: String,
    val inputLabel: String,
    val isPresetAmount: Boolean,
) {
    ELECTRICITY("Hóa đơn Điện", "Mã khách hàng EVN (VD: PE01001234)", false),
    WATER("Hóa đơn Nước", "Mã danh bộ nước (VD: WA098765)", false),
    MOBILE_TOPUP("Nạp tiền điện thoại", "Số điện thoại (VD: 0901234567)", true),
    FLIGHT_TICKET("Đặt vé máy bay", "Mã đặt chỗ / Tuyến bay", true),

    // Sprint 6 Dev B: vé phim phải tra cứu suất chiếu + chọn ghế → không còn preset
    MOVIE_TICKET("Vé xem phim", "Mã suất chiếu (VD: SHOW_CGV_001)", false),
    HOTEL_BOOKING("Đặt phòng khách sạn", "Mã đặt phòng khách sạn", true),
    ECOMMERCE("Thanh toán E-commerce", "Mã đơn hàng sàn TMĐT", false),
}

/** Nhà mạng di động hợp lệ cho nạp thẻ — khớp whitelist server payUtilityWithOtp. */
enum class MobileCarrier(
    val code: String,
    val displayName: String,
) {
    VIETTEL("VIETTEL", "Viettel"),
    MOBIFONE("MOBIFONE", "Mobifone"),
    VINAPHONE("VINAPHONE", "Vinaphone"),
}

data class BillInquiryResult(
    val category: UtilityCategory,
    val customerCode: String,
    val providerName: String,
    val customerName: String,
    val billingPeriod: String,
    val amount: Money,
    // Chỉ có với MOVIE_TICKET: giá 1 vé + sơ đồ ghế còn trống/đã đặt
    val ticketPriceVnd: Long? = null,
    val availableSeats: List<String> = emptyList(),
    val bookedSeats: List<String> = emptyList(),
)

data class UtilityPayRequest(
    val fromAccountId: String,
    val category: UtilityCategory,
    val customerCode: String,
    val providerName: String,
    val amount: Money,
    val otpCode: String,
    val idempotencyKey: String,
    // Bắt buộc khi MOVIE_TICKET (server khóa ghế nguyên tử); rỗng với nhóm khác
    val selectedSeats: List<String> = emptyList(),
)

/** Biên lai tiện ích do payUtilityWithOtp trả về — hiển thị trên UtilityReceiptScreen. */
data class UtilityReceiptData(
    val txId: String,
    val category: UtilityCategory,
    val providerName: String,
    val customerCode: String,
    val referenceCode: String,
    val amount: Money,
    val fromAccountNumber: String,
    val seats: List<String> = emptyList(),
    val timestampMs: Long,
)

interface UtilityRepository {
    suspend fun inquireBill(
        category: UtilityCategory,
        customerCode: String,
    ): FinDResult<BillInquiryResult>

    /** Trả về biên lai đầy đủ sau khi giao dịch nguyên tử + OTP thành công. */
    suspend fun payUtility(request: UtilityPayRequest): FinDResult<UtilityReceiptData>
}
