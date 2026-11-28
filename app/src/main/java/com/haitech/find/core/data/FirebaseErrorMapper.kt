package com.haitech.find.core.data

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestoreException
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

        is FirebaseAuthException -> FinDError.Unknown(message ?: fallbackMessage)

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

        else -> FinDError.Unknown(message ?: fallbackMessage)
    }
