package com.haitech.find.features.ekyc.domain

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Kho chia sẻ token xác thực khuôn mặt (verifyHighValueFace) giữa
 * EkycCameraViewModel (HIGH_VALUE_VERIFY) và TransferViewModel.
 * Token dùng 1 lần, TTL ~3 phút phía server — consume() xóa ngay khi đọc.
 */
@Singleton
class FaceVerifyTokenStore
    @Inject
    constructor() {
        private var token: String? = null
        private var expiresAtMs: Long = 0L

        fun store(
            faceVerifyToken: String,
            expiresAtEpochMs: Long,
        ) {
            token = faceVerifyToken
            expiresAtMs = expiresAtEpochMs
        }

        /** Đọc token còn hạn (trừ buffer 5s an toàn); null nếu chưa có/đã hết hạn. Không xóa. */
        fun peek(): String? = token?.takeIf { System.currentTimeMillis() < expiresAtMs - EXPIRY_BUFFER_MS }

        /** Đọc + xóa token (dùng 1 lần). */
        fun consume(): String? = peek().also { token = null }

        fun clear() {
            token = null
            expiresAtMs = 0L
        }

        private companion object {
            const val EXPIRY_BUFFER_MS = 5_000L
        }
    }
