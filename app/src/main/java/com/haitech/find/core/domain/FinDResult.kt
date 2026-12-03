package com.haitech.find.core.domain

/**
 * Hợp đồng lỗi chuẩn FinTech dùng chung cho toàn app.
 *
 * Chốt cứng ngay từ đầu để Dev A (UI) và Dev B (Firebase/Functions) dùng chung
 * mã lỗi, tránh lệch ngữ nghĩa giữa các tầng.
 */
sealed interface FinDError {
    data object NetworkUnavailable : FinDError

    data object UnauthorizedRole : FinDError

    data object InsufficientBalance : FinDError

    data object InvalidOrExpiredOtp : FinDError

    data object InvalidTransactionPin : FinDError

    data object OtpRateLimited : FinDError

    data object EkycRequired : FinDError

    data object DuplicateTransaction : FinDError

    data class PermissionDenied(val permission: String) : FinDError

    data class Unknown(val message: String) : FinDError
}

/**
 * Kết quả chuẩn hóa cho mọi thao tác domain: `Success` hoặc `Failure(FinDError)`.
 */
sealed interface FinDResult<out T> {
    data class Success<T>(val data: T) : FinDResult<T>

    data class Failure(val error: FinDError) : FinDResult<Nothing>
}

/** Chuyển [FinDError] thành thông điệp tiếng Việt thân thiện để hiển thị cho người dùng cuối. */
fun FinDError.toUiMessage(): String =
    when (this) {
        FinDError.NetworkUnavailable -> "Mạng không khả dụng"
        FinDError.UnauthorizedRole -> "Bạn không có quyền thực hiện thao tác này"
        FinDError.InsufficientBalance -> "Số dư không đủ để thực hiện giao dịch"
        FinDError.InvalidOrExpiredOtp -> "Mã OTP không hợp lệ hoặc đã hết hạn"
        FinDError.InvalidTransactionPin -> "Mã PIN giao dịch không đúng"
        FinDError.OtpRateLimited -> "Bạn đã yêu cầu OTP quá nhiều lần, vui lòng thử lại sau"
        FinDError.EkycRequired -> "Bạn cần hoàn tất eKYC để tiếp tục"
        FinDError.DuplicateTransaction -> "Giao dịch trùng lặp đã bị chặn"
        is FinDError.PermissionDenied -> "Bạn không có quyền: $permission"
        is FinDError.Unknown -> message
    }
