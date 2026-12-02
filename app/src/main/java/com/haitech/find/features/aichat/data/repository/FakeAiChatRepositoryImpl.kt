package com.haitech.find.features.aichat.data.repository

import com.haitech.find.core.domain.FinDResult
import com.haitech.find.features.aichat.domain.contract.AiChatRepository
import com.haitech.find.features.aichat.domain.contract.AiReplyPayload
import com.haitech.find.features.aichat.domain.contract.ChatAction
import com.haitech.find.features.aichat.domain.contract.ChatMessage
import com.haitech.find.features.utilities.domain.contract.UtilityCategory
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mock AI Chatbot cho Dev A (chờ Dev B nối Cloud Function Gemini).
 * Matching theo keyword tiếng Việt → trả lời mẫu kèm Actionable Deep Links thật.
 */
@Singleton
class FakeAiChatRepositoryImpl
    @Inject
    constructor() : AiChatRepository {
        override suspend fun sendMessage(
            message: String,
            history: List<ChatMessage>,
        ): FinDResult<AiReplyPayload> {
            // Giả lập độ trễ "đang suy nghĩ" của AI
            delay(REPLY_DELAY_MS)
            return FinDResult.Success(replyFor(message.lowercase()))
        }

        private fun replyFor(text: String): AiReplyPayload =
            intentMatchers
                .firstOrNull { (keywords, _) -> keywords.any(text::contains) }
                ?.second?.invoke(text)
                ?: replyFallback()

        private val intentMatchers: List<Pair<List<String>, (String) -> AiReplyPayload>> =
            listOf(
                listOf("điện thoại", "nạp tiền", "topup", "sđt") to { replyTopup() },
                listOf("hóa đơn", "tiền điện", "tiền nước") to { replyBill(it) },
                listOf("lịch sử", "giao dịch") to { replyHistory() },
                listOf("chuyển tiền", "chuyển khoản", "gửi tiền") to { replyTransfer() },
                listOf("chi nhánh", "bản đồ", "atm") to { replyBranchMap() },
                listOf("ekyc", "xác minh", "khuôn mặt", "định danh") to { replyEkyc() },
                listOf("số dư", "tài khoản", "còn bao nhiêu") to { replyBalance() },
            )

        private fun replyTopup() =
            AiReplyPayload(
                text =
                    "Bạn có thể nạp tiền điện thoại nhanh qua mục Tiện ích. " +
                        "Chọn nhà mạng (VIETTEL/MOBIFONE/VINAPHONE), nhập số điện thoại và mệnh giá — " +
                        "giao dịch được bảo vệ bởi OTP 6 số.",
                actions =
                    listOf(
                        ChatAction.OpenUtility("Nạp tiền điện thoại", UtilityCategory.MOBILE_TOPUP),
                    ),
                suggestedQuickReplies =
                    listOf(
                        "Thanh toán hóa đơn điện tháng này",
                        "Xem lịch sử giao dịch tháng này",
                    ),
            )

        private fun replyBill(text: String) =
            if (text.contains("nước")) {
                AiReplyPayload(
                    text =
                        "Để thanh toán tiền nước, tôi đã mở sẵn mục Hóa đơn nước cho bạn. " +
                            "Nhập mã khách hàng, tra cứu số tiền rồi xác nhận bằng OTP.",
                    actions =
                        listOf(
                            ChatAction.OpenUtility("Thanh toán hóa đơn nước", UtilityCategory.WATER),
                        ),
                )
            } else {
                AiReplyPayload(
                    text =
                        "Bạn có thể thanh toán hóa đơn điện ngay tại đây. " +
                            "Nhập mã khách hàng để tra cứu số tiền kỳ này — hệ thống tự chặn " +
                            "trường hợp hóa đơn đã được thanh toán.",
                    actions =
                        listOf(
                            ChatAction.OpenUtility("Thanh toán hóa đơn điện", UtilityCategory.ELECTRICITY),
                        ),
                    suggestedQuickReplies =
                        listOf("Nạp điện thoại 100k", "Xem lịch sử giao dịch tháng này"),
                )
            }

        private fun replyHistory() =
            AiReplyPayload(
                text =
                    "Đây là lịch sử giao dịch của bạn. Bạn có thể lọc theo loại " +
                        "(Chuyển tiền, Nạp/Rút, Tiện ích...) để xem nhanh.",
                actions =
                    listOf(
                        ChatAction.OpenTransactionHistory("Xem lịch sử giao dịch"),
                    ),
                suggestedQuickReplies = listOf("Thanh toán hóa đơn điện tháng này", "Tìm chi nhánh gần nhất"),
            )

        private fun replyTransfer() =
            AiReplyPayload(
                text =
                    "Chuyển tiền nội bộ Fin.D miễn phí, liên ngân hàng có biểu phí minh bạch. " +
                        "Giao dịch từ 20 triệu trở lên yêu cầu xác thực khuôn mặt (eKYC).",
                actions = listOf(ChatAction.OpenTransfer("Chuyển tiền ngay")),
                suggestedQuickReplies = listOf("Tìm chi nhánh gần nhất", "Xem lịch sử giao dịch tháng này"),
            )

        private fun replyBranchMap() =
            AiReplyPayload(
                text =
                    "Fin.D có 6 chi nhánh tại TP.HCM. Bản đồ sẽ tự sắp xếp theo khoảng cách " +
                        "và chỉ đường đi bộ ngắn nhất tới chi nhánh gần bạn nhất.",
                actions = listOf(ChatAction.OpenBranchMap("Xem bản đồ chi nhánh")),
            )

        private fun replyEkyc() =
            AiReplyPayload(
                text =
                    "eKYC giúp bạn mở khóa hạn mức chuyển tiền cao và bảo mật giao dịch. " +
                        "Quá trình chỉ mất khoảng 1 phút với chụp ảnh khuôn mặt trực tiếp.",
                actions = listOf(ChatAction.OpenEkyc("Thực hiện eKYC ngay")),
                suggestedQuickReplies = listOf("Chuyển tiền", "Xem lịch sử giao dịch tháng này"),
            )

        private fun replyBalance() =
            AiReplyPayload(
                text =
                    "Bạn có thể xem số dư tức thì tại tab Tài khoản. " +
                        "Hãy kiểm tra tab Tài khoản để nắm bắt đầy đủ số dư các loại tài khoản " +
                        "(Thanh toán, Tiết kiệm, Vay mua nhà).",
                actions = emptyList(),
                suggestedQuickReplies =
                    listOf("Xem lịch sử giao dịch tháng này", "Nạp điện thoại 100k"),
            )

        private fun replyFallback() =
            AiReplyPayload(
                text =
                    "Tôi là trợ lý tài chính Fin.D AI. Bạn có thể hỏi tôi về số dư, " +
                        "hóa đơn, nạp điện thoại, chuyển tiền hoặc tìm chi nhánh gần nhất.",
                actions = emptyList(),
                suggestedQuickReplies =
                    listOf(
                        "Nạp điện thoại 100k",
                        "Thanh toán hóa đơn điện tháng này",
                        "Xem lịch sử giao dịch tháng này",
                        "Tìm chi nhánh gần nhất",
                    ),
            )

        private companion object {
            const val REPLY_DELAY_MS = 900L
        }
    }
