package com.haitech.find.features.ekyc.data.ml

import android.content.Context
import android.graphics.Bitmap
import com.haitech.find.features.ekyc.domain.matcher.FaceEmbeddingMatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Trích xuất embedding 192 chiều từ ảnh khuôn mặt bằng model MobileFaceNet
 * (TFLite, input 112x112 RGB float32 chuẩn hóa (x-127.5)/128).
 *
 * Model đặt tại `app/src/main/assets/mobilefacenet.tflite` và được cấu hình
 * `noCompress` trong build.gradle để `assets.openFd()` hoạt động trên Release.
 */
@Singleton
class MobileFaceNetEmbedder
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val interpreter: Interpreter by lazy {
            val options = Interpreter.Options().apply { setNumThreads(4) }
            Interpreter(loadModelFile(), options)
        }

        /**
         * @param faceBitmap Ảnh mặt (tự resize về 112x112 bên trong).
         * @return Embedding 192 chiều đã L2-normalize.
         * @throws IllegalStateException nếu thiếu asset `mobilefacenet.tflite`.
         */
        fun extractNormalizedEmbedding(faceBitmap: Bitmap): FloatArray {
            val resized = Bitmap.createScaledBitmap(faceBitmap, INPUT_SIZE, INPUT_SIZE, true)
            val inputBuffer = convertBitmapToFloatBuffer(resized)
            val output = Array(1) { FloatArray(EMBEDDING_DIM) }
            interpreter.run(inputBuffer, output)
            return FaceEmbeddingMatcher.l2Normalize(output[0])
        }

        private fun convertBitmapToFloatBuffer(bitmap: Bitmap): ByteBuffer {
            val byteBuffer = ByteBuffer.allocateDirect(4 * INPUT_SIZE * INPUT_SIZE * 3)
            byteBuffer.order(ByteOrder.nativeOrder())
            val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
            bitmap.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)

            for (pixel in pixels) {
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                byteBuffer.putFloat((r - IMAGE_MEAN) / IMAGE_STD)
                byteBuffer.putFloat((g - IMAGE_MEAN) / IMAGE_STD)
                byteBuffer.putFloat((b - IMAGE_MEAN) / IMAGE_STD)
            }
            byteBuffer.rewind()
            return byteBuffer
        }

        private fun loadModelFile(): MappedByteBuffer {
            val fileDescriptor =
                try {
                    context.assets.openFd(MODEL_ASSET_NAME)
                } catch (e: IOException) {
                    throw IllegalStateException(
                        "Thiếu model $MODEL_ASSET_NAME trong assets — cần bổ sung file MobileFaceNet TFLite.",
                        e,
                    )
                }
            FileInputStream(fileDescriptor.fileDescriptor).use { inputStream ->
                val fileChannel = inputStream.channel
                return fileChannel.map(
                    FileChannel.MapMode.READ_ONLY,
                    fileDescriptor.startOffset,
                    fileDescriptor.declaredLength,
                )
            }
        }

        private companion object {
            const val MODEL_ASSET_NAME = "mobilefacenet.tflite"
            const val INPUT_SIZE = 112
            const val EMBEDDING_DIM = 192
            const val IMAGE_MEAN = 127.5f
            const val IMAGE_STD = 128.0f
        }
    }
