package com.haitech.find.core.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.functions.FirebaseFunctionsException
import com.haitech.find.core.domain.FinDError
import java.io.IOException

/**
 * Map exception từ Firebase SDK sang [FinDError] chuẩn của domain.
 * Không để lộ chi tiết kỹ thuật (stacktrace, UID...) ra tầng UI.
 */
fun Throwable.toFinDError(fallbackMessage: String = "Đã có lỗi xảy ra, vui lòng thử lại"): FinDError =
    when (this) {
        is FirebaseAuthInvalidCredentialsException,
        is FirebaseAuthInvalidUserException,
        -> FinDError.Unknown(fallbackMessage)

        is FirebaseAuthUserCollisionException -> FinDError.Unknown("Email đã được sử dụng")

        is FirebaseAuthException -> FinDError.Unknown(fallbackMessage)

        is FirebaseFirestoreException ->
            when (code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    FinDError.PermissionDenied("firestore")
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED,
                -> FinDError.NetworkUnavailable
                else -> FinDError.Unknown(message ?: fallbackMessage)
            }

        is FirebaseNetworkException, is IOException -> FinDError.NetworkUnavailable

        is FirebaseFunctionsException -> toFunctionsError(fallbackMessage)

        else -> FinDError.Unknown(message?.takeIf { it.isNotBlank() && !it.matches(Regex("[A-Z_]+")) } ?: fallbackMessage)
    }

private fun FirebaseFunctionsException.toFunctionsError(fallbackMessage: String): FinDError =
    when (code) {
        FirebaseFunctionsException.Code.UNAUTHENTICATED ->
            FinDError.Unknown("Phiên đăng nhập hết hạn, vui lòng đăng nhập lại")
        FirebaseFunctionsException.Code.NOT_FOUND,
        FirebaseFunctionsException.Code.UNIMPLEMENTED,
        -> FinDError.Unknown("Dịch vụ xử lý yêu cầu hồ sơ chưa được triển khai trên Firebase")
        FirebaseFunctionsException.Code.PERMISSION_DENIED ->
            FinDError.PermissionDenied("functions")
        FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
            FinDError.OtpRateLimited
        FirebaseFunctionsException.Code.DEADLINE_EXCEEDED,
        FirebaseFunctionsException.Code.UNAVAILABLE,
        -> FinDError.NetworkUnavailable
        else -> {
            // Ưu tiên message tiếng Việt từ server (HttpsError); nếu message
            // chỉ là mã kỹ thuật (INTERNAL, NOT_FOUND...) thì dùng fallback.
            val serverMessage = message?.trim()?.takeIf { it.isNotEmpty() && !it.matches(Regex("[A-Z_]+")) }
            FinDError.Unknown(serverMessage ?: fallbackMessage)
        }
    }
