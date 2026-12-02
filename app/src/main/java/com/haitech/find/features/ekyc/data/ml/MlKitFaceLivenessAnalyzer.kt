package com.haitech.find.features.ekyc.data.ml

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.haitech.find.features.ekyc.domain.contract.LivenessStep
import kotlin.math.abs

/** Feedback từ bộ phân tích liveness trên từng frame camera. */
sealed interface LivenessFrameFeedback {
    data object NoFaceDetected : LivenessFrameFeedback

    data object MultipleFacesDetected : LivenessFrameFeedback

    /** Bước liveness vừa được phát hiện đạt — UI/VM tự chuyển bước. */
    data class StepPassed(
        val passedStep: LivenessStep,
        val face: Face,
    ) : LivenessFrameFeedback

    /** Gợi ý hướng dẫn hiển thị cho user (mặt chưa thẳng, chưa chớp mắt...). */
    data class Guidance(
        val message: String,
    ) : LivenessFrameFeedback
}

/**
 * ImageAnalysis.Analyzer dùng ML Kit Face Detection (CLASSIFICATION_MODE_ALL
 * để đọc xác suất mở mắt + góc quay đầu Euler Y) làm state machine liveness:
 * - Nhìn thẳng: |yaw| <= 12°, đúng 1 mặt, 2 mắt mở.
 * - Chớp mắt: OPEN -> CLOSED -> OPEN (chống ảnh tĩnh giả mạo).
 * - Quay trái: yaw >= 18° (camera trước mirror) hoặc <= -18° (camera sau).
 */
class MlKitFaceLivenessAnalyzer(
    private val currentStepProvider: () -> LivenessStep,
    private val isFrontCamera: Boolean,
    private val onFeedback: (LivenessFrameFeedback) -> Unit,
) : ImageAnalysis.Analyzer {
    private val detector =
        FaceDetection.getClient(
            FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                .setMinFaceSize(0.28f)
                .build(),
        )

    // State machine chống ảnh tĩnh giả mạo bước chớp mắt (OPEN -> CLOSED -> OPEN)
    private var sawEyesClosed = false

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage =
            imageProxy.image ?: run {
                imageProxy.close()
                return
            }
        val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

        detector
            .process(inputImage)
            .addOnSuccessListener { faces -> evaluateFaces(faces) }
            .addOnCompleteListener { imageProxy.close() }
    }

    private fun evaluateFaces(faces: List<Face>) {
        if (faces.isEmpty()) {
            onFeedback(LivenessFrameFeedback.NoFaceDetected)
            return
        }
        if (faces.size > 1) {
            onFeedback(LivenessFrameFeedback.MultipleFacesDetected)
            return
        }

        val face = faces.first()
        val yaw = face.headEulerAngleY
        val leftEye = face.leftEyeOpenProbability ?: 1f
        val rightEye = face.rightEyeOpenProbability ?: 1f

        when (val step = currentStepProvider()) {
            LivenessStep.LOOK_STRAIGHT -> {
                if (abs(yaw) <= MAX_YAW_DEGREES && leftEye >= EYE_OPEN_THRESHOLD && rightEye >= EYE_OPEN_THRESHOLD) {
                    onFeedback(LivenessFrameFeedback.StepPassed(step, face))
                } else {
                    onFeedback(LivenessFrameFeedback.Guidance("Giữ khuôn mặt nhìn thẳng vào khung oval"))
                }
            }

            LivenessStep.BLINK_EYES -> {
                if (leftEye <= EYE_CLOSED_THRESHOLD && rightEye <= EYE_CLOSED_THRESHOLD) {
                    sawEyesClosed = true
                } else if (sawEyesClosed && leftEye >= EYE_OPEN_THRESHOLD && rightEye >= EYE_OPEN_THRESHOLD) {
                    sawEyesClosed = false
                    onFeedback(LivenessFrameFeedback.StepPassed(step, face))
                } else {
                    onFeedback(LivenessFrameFeedback.Guidance("Vui lòng chớp mắt tự nhiên"))
                }
            }

            LivenessStep.TURN_LEFT -> {
                // Camera trước bị mirror nên quay trái tương ứng góc yaw dương hoặc âm tùy cảm biến
                val turnedLeft = if (isFrontCamera) yaw >= TURN_YAW_DEGREES else yaw <= -TURN_YAW_DEGREES
                if (turnedLeft) {
                    onFeedback(LivenessFrameFeedback.StepPassed(step, face))
                } else {
                    onFeedback(LivenessFrameFeedback.Guidance("Từ từ quay nhẹ đầu sang trái"))
                }
            }

            LivenessStep.COMPLETED -> Unit
        }
    }

    fun close() {
        detector.close()
        sawEyesClosed = false
    }

    private companion object {
        const val MAX_YAW_DEGREES = 12f
        const val TURN_YAW_DEGREES = 18f
        const val EYE_OPEN_THRESHOLD = 0.65f
        const val EYE_CLOSED_THRESHOLD = 0.25f
    }
}
