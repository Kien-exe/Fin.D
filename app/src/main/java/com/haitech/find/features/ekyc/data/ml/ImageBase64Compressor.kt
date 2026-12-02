package com.haitech.find.features.ekyc.data.ml

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Nén ảnh chụp eKYC trước khi encode Base64 lưu Firestore `ekyc_profiles`
 * (KHÔNG dùng Firebase Storage — giới hạn gói Spark, doc tối đa 1MB).
 * Resize cạnh dài <= 480px + JPEG quality 65% → base64 thường < 250KB.
 */
@Singleton
class ImageBase64Compressor
    @Inject
    constructor() {
        /**
         * @return Pair(base64 JPEG đã nén, bitmap đã resize — dùng luôn cho embedder).
         * @throws IllegalArgumentException nếu ảnh không giải mã được hoặc vẫn quá lớn.
         */
        fun compressToBase64AndBitmap(jpegBytes: ByteArray): Pair<String, Bitmap> {
            val original =
                BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size)
                    ?: throw IllegalArgumentException("Không thể giải mã ảnh chụp eKYC.")

            val scale =
                minOf(
                    1f,
                    MAX_DIMENSION_PX.toFloat() / maxOf(original.width, original.height).toFloat(),
                )
            val resized =
                if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        original,
                        (original.width * scale).toInt().coerceAtLeast(1),
                        (original.height * scale).toInt().coerceAtLeast(1),
                        true,
                    )
                } else {
                    original
                }

            val out = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            val compressedBytes = out.toByteArray()
            require(compressedBytes.size <= MAX_COMPRESSED_BYTES) {
                "Ảnh eKYC sau nén vượt quá dung lượng cho phép."
            }

            return Base64.encodeToString(compressedBytes, Base64.NO_WRAP) to resized
        }

        private companion object {
            const val MAX_DIMENSION_PX = 480
            const val JPEG_QUALITY = 65
            const val MAX_COMPRESSED_BYTES = 190_000 // base64 ~253KB — an toàn dưới giới hạn 1MB doc
        }
    }
