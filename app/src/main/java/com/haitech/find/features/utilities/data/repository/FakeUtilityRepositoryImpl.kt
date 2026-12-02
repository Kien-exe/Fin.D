package com.haitech.find.features.utilities.data.repository

import com.haitech.find.core.domain.FinDError
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.Money
import com.haitech.find.features.utilities.domain.contract.BillInquiryResult
import com.haitech.find.features.utilities.domain.contract.UtilityCategory
import com.haitech.find.features.utilities.domain.contract.UtilityPayRequest
import com.haitech.find.features.utilities.domain.contract.UtilityReceiptData
import com.haitech.find.features.utilities.domain.contract.UtilityRepository
import kotlinx.coroutines.delay
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs

/**
 * Fake repo Sprint 6 Dev A/B — tra cứu hóa đơn deterministic + suất chiếu phim
 * mock + thanh toán trả về [UtilityReceiptData]. Dev B nối Cloud Function
 * `inquireUtilityBill` / `payUtilityWithOtp` (OTP + idempotency server-side).
 */
class FakeUtilityRepositoryImpl
    @Inject
    constructor() : UtilityRepository {
        private val showtimes =
            mapOf(
                "SHOW_CGV_001" to
                    MovieShow(
                        cinemaName = "CGV Vincom Center",
                        movieTitle = "Địa Đạo Tuyệt Chủng",
                        showtimeLabel = "Suất 19:30 - Rạp 3",
                        ticketPriceVnd = 85_000L,
                        allSeats = listOf("A1", "A2", "A3", "A4", "B1", "B2", "B3", "B4", "C1", "C2", "C3", "C4"),
                        bookedSeats = listOf("A1", "B2"),
                    ),
                "SHOW_GALAXY_002" to
                    MovieShow(
                        cinemaName = "Galaxy Nguyễn Du",
                        movieTitle = "Mai",
                        showtimeLabel = "Suất 20:00 - Rạp IMAX",
                        ticketPriceVnd = 120_000L,
                        allSeats = listOf("D1", "D2", "D3", "D4", "D5", "E1", "E2", "E3", "E4", "E5"),
                        bookedSeats = listOf("D3"),
                    ),
            )

        override suspend fun inquireBill(
            category: UtilityCategory,
            customerCode: String,
        ): FinDResult<BillInquiryResult> {
            delay(NETWORK_DELAY_MS)
            val cleanCode = customerCode.trim().uppercase()
            if (cleanCode.isBlank()) {
                return FinDResult.Failure(FinDError.Unknown("Mã tra cứu không được để trống"))
            }

            // Vé phim: trả về suất chiếu + sơ đồ ghế (giống inquireUtilityBill MOVIE_TICKET)
            if (category == UtilityCategory.MOVIE_TICKET) {
                return inquireMovieShowtime(cleanCode)
            }

            // Mã mô phỏng "không tồn tại" / "đã thanh toán" để demo error path
            if (cleanCode.endsWith("404")) {
                return FinDResult.Failure(FinDError.Unknown("Không tìm thấy hóa đơn cho mã $cleanCode"))
            }
            if (cleanCode.endsWith("PAID")) {
                return FinDResult.Failure(FinDError.Unknown("Hóa đơn kỳ này đã được thanh toán trước đó."))
            }
            // Số tiền deterministic theo hash mã — ổn định giữa các lần tra cứu
            val amountVnd = 120_000L + (abs(cleanCode.hashCode()) % 18 + 1) * 55_000L
            return FinDResult.Success(
                BillInquiryResult(
                    category = category,
                    customerCode = cleanCode,
                    providerName = providerNameOf(category, cleanCode),
                    customerName = "NGUYỄN VĂN A",
                    billingPeriod = billingPeriodOf(),
                    amount = Money(amountVnd),
                ),
            )
        }

        override suspend fun payUtility(request: UtilityPayRequest): FinDResult<UtilityReceiptData> {
            delay(NETWORK_DELAY_MS)
            // MOVIE_TICKET: giả lập kiểm tra ghế trùng như server
            if (request.category == UtilityCategory.MOVIE_TICKET) {
                val show = showtimes[request.customerCode.trim().uppercase()]
                val conflict = request.selectedSeats.firstOrNull { it in (show?.bookedSeats ?: emptyList()) }
                if (conflict != null) {
                    return FinDResult.Failure(
                        FinDError.Unknown("Ghế $conflict vừa có người đặt. Vui lòng chọn ghế khác."),
                    )
                }
            }
            return FinDResult.Success(
                UtilityReceiptData(
                    txId = "UTX-${UUID.randomUUID().toString().take(8).uppercase()}",
                    category = request.category,
                    providerName = request.providerName,
                    customerCode = request.customerCode.trim().uppercase(),
                    referenceCode = referenceCodeOf(request),
                    amount = request.amount,
                    fromAccountNumber = request.fromAccountId,
                    seats = request.selectedSeats,
                    timestampMs = System.currentTimeMillis(),
                ),
            )
        }

        private fun inquireMovieShowtime(cleanCode: String): FinDResult<BillInquiryResult> {
            val show =
                showtimes[cleanCode]
                    ?: return FinDResult.Failure(FinDError.Unknown("Không tìm thấy suất chiếu phim."))
            return FinDResult.Success(
                BillInquiryResult(
                    category = UtilityCategory.MOVIE_TICKET,
                    customerCode = cleanCode,
                    providerName = show.cinemaName,
                    customerName = show.movieTitle,
                    billingPeriod = show.showtimeLabel,
                    amount = Money(show.ticketPriceVnd),
                    ticketPriceVnd = show.ticketPriceVnd,
                    availableSeats = show.allSeats - show.bookedSeats.toSet(),
                    bookedSeats = show.bookedSeats,
                ),
            )
        }

        private fun referenceCodeOf(request: UtilityPayRequest): String =
            when (request.category) {
                UtilityCategory.MOBILE_TOPUP ->
                    "TOPUP-${request.providerName.uppercase()}-${request.customerCode.takeLast(4)}"
                UtilityCategory.MOVIE_TICKET ->
                    "MOV-${request.selectedSeats.joinToString("-")}-${UUID.randomUUID().toString().take(4).uppercase()}"
                else -> "UTL-${UUID.randomUUID().toString().take(8).uppercase()}"
            }

        private fun providerNameOf(
            category: UtilityCategory,
            customerCode: String,
        ): String =
            when (category) {
                UtilityCategory.ELECTRICITY -> "EVN HCMC — Kỳ ${customerCode.take(2)}"
                UtilityCategory.WATER -> "SAWACO — Kỳ ${customerCode.take(2)}"
                UtilityCategory.MOBILE_TOPUP -> carrierDisplayOf(customerCode)
                UtilityCategory.FLIGHT_TICKET -> "Vietnam Airlines"
                UtilityCategory.MOVIE_TICKET -> "CGV Cinema"
                UtilityCategory.HOTEL_BOOKING -> "Agoda / Booking.com"
                UtilityCategory.ECOMMERCE -> "Sàn TMĐT (Shopee/Tiki/Lazada)"
            }

        private fun carrierDisplayOf(phone: String): String =
            when (phone.take(3)) {
                "032", "033", "034", "035", "036", "037", "038", "039" -> "Viettel"
                "070", "076", "077", "078", "079", "081", "082", "083", "084", "085" -> "Mobifone"
                "089", "090", "091", "092", "093", "094", "095", "096", "097", "098" -> "Vinaphone"
                else -> "Nhà mạng di động"
            }

        private fun billingPeriodOf(): String {
            val now = java.util.Calendar.getInstance()
            val month = now.get(java.util.Calendar.MONTH) + 1
            val year = now.get(java.util.Calendar.YEAR)
            return "%02d/%d".format(month, year)
        }

        private data class MovieShow(
            val cinemaName: String,
            val movieTitle: String,
            val showtimeLabel: String,
            val ticketPriceVnd: Long,
            val allSeats: List<String>,
            val bookedSeats: List<String>,
        )

        private companion object {
            const val NETWORK_DELAY_MS = 800L
        }
    }
