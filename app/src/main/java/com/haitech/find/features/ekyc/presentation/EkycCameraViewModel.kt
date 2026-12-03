package com.haitech.find.features.ekyc.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.auth.domain.usecase.GetCurrentUserUseCase
import com.haitech.find.features.ekyc.data.ml.ImageBase64Compressor
import com.haitech.find.features.ekyc.data.ml.MobileFaceNetEmbedder
import com.haitech.find.features.ekyc.domain.FaceVerifyTokenStore
import com.haitech.find.features.ekyc.domain.contract.EkycMode
import com.haitech.find.features.ekyc.domain.contract.EkycSubmission
import com.haitech.find.features.ekyc.domain.contract.LivenessStep
import com.haitech.find.features.ekyc.domain.usecase.SubmitEkycFaceUseCase
import com.haitech.find.features.ekyc.domain.usecase.VerifyHighValueFaceUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

// Các bước user phải thực hiện (COMPLETED là trạng thái kết thúc, không tính)
private val LIVENESS_STEPS =
    listOf(
        LivenessStep.LOOK_STRAIGHT,
        LivenessStep.BLINK_EYES,
        LivenessStep.TURN_LEFT,
    )

/** State màn camera eKYC: bước liveness hiện tại + tiến độ + upload. */
data class EkycCameraUiState(
    val mode: EkycMode = EkycMode.CUSTOMER_SELF_ENROLL,
    val currentStep: LivenessStep = LivenessStep.LOOK_STRAIGHT,
    val stepIndex: Int = 0,
    val totalSteps: Int = LIVENESS_STEPS.size,
    val livenessGuidance: String? = null,
    val autoCapturePending: Boolean = false,
    val isUploading: Boolean = false,
    val isCompleted: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Quản lý flow liveness (ML Kit analyzer tự động nhận diện, nút bấm là fallback
 * thủ công) → chụp JPEG → trích xuất embedding MobileFaceNet → submit:
 * - Enroll modes → `submitEkycFaceUseCase` (enrollEkycProfile).
 * - HIGH_VALUE_VERIFY → `verifyHighValueFaceUseCase` → lưu token vào
 *   [FaceVerifyTokenStore] cho TransferViewModel dùng ở initiateTransfer.
 */
@HiltViewModel
class EkycCameraViewModel
    @Inject
    constructor(
        private val submitEkycFaceUseCase: SubmitEkycFaceUseCase,
        private val verifyHighValueFaceUseCase: VerifyHighValueFaceUseCase,
        private val getCurrentUserUseCase: GetCurrentUserUseCase,
        private val embedder: MobileFaceNetEmbedder,
        private val imageCompressor: ImageBase64Compressor,
        private val faceVerifyTokenStore: FaceVerifyTokenStore,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(EkycCameraUiState())
        val uiState: StateFlow<EkycCameraUiState> = _uiState.asStateFlow()

        private var targetCustomerUid: String = ""
        private var initialized = false

        // One-shot: TURN_LEFT chỉ auto-capture 1 lần — tránh analyzer detect lặp
        // trong lúc takePicture → spam capture → UI đơ. Retry qua nút thủ công.
        private var autoCaptureConsumed = false

        fun initSession(
            customerUid: String?,
            mode: EkycMode,
        ) {
            if (initialized) return
            initialized = true
            targetCustomerUid = customerUid.orEmpty()
            autoCaptureConsumed = false
            _uiState.update { it.copy(mode = mode) }
            if (targetCustomerUid.isBlank()) {
                viewModelScope.launch {
                    targetCustomerUid = getCurrentUserUseCase().first()?.uid.orEmpty()
                }
            }
        }

        /** Sang bước liveness tiếp theo (LOOK_STRAIGHT → BLINK_EYES → TURN_LEFT). */
        fun advanceLivenessStep() {
            val state = _uiState.value
            if (state.isUploading || state.isCompleted) return
            val nextIndex = (state.stepIndex + 1).coerceAtMost(LivenessStep.TURN_LEFT.ordinal)
            _uiState.update {
                it.copy(
                    stepIndex = nextIndex,
                    currentStep = LIVENESS_STEPS[nextIndex],
                    errorMessage = null,
                    livenessGuidance = null,
                )
            }
        }

        /** Feedback từ MlKitFaceLivenessAnalyzer — tự động chuyển bước khi khớp. */
        fun onLivenessStepDetected(step: LivenessStep) {
            val state = _uiState.value
            if (state.isUploading || state.isCompleted || step != state.currentStep) return
            if (step == LivenessStep.TURN_LEFT) {
                // Bước cuối: yêu cầu màn hình tự chụp ảnh — chỉ 1 lần duy nhất
                // (analyzer vẫn detect TURN_LEFT mỗi frame trong lúc chụp)
                if (autoCaptureConsumed) return
                autoCaptureConsumed = true
                _uiState.update { it.copy(autoCapturePending = true, livenessGuidance = null) }
            } else {
                advanceLivenessStep()
            }
        }

        fun onLivenessGuidance(message: String) {
            _uiState.update { it.copy(livenessGuidance = message) }
        }

        /** Báo lỗi cục bộ từ tầng UI (vd: ảnh thư viện không đọc được) — không qua repository. */
        fun showLocalError(message: String) {
            _uiState.update { it.copy(errorMessage = message, livenessGuidance = null) }
        }

        fun onAutoCaptureHandled() {
            _uiState.update { it.copy(autoCapturePending = false) }
        }

        /** Gọi sau khi chụp xong ảnh JPEG ở bước TURN_LEFT. */
        fun submitCapturedFace(imageBytes: ByteArray) {
            val state = _uiState.value
            if (state.isUploading || state.isCompleted) return
            if (imageBytes.isEmpty()) {
                _uiState.update { it.copy(errorMessage = "Không chụp được ảnh. Vui lòng thử lại.") }
                return
            }
            viewModelScope.launch {
                // Đảm bảo uid đã resolve xong (trường hợp customer tự enroll)
                if (targetCustomerUid.isBlank()) {
                    targetCustomerUid = getCurrentUserUseCase().first()?.uid.orEmpty()
                }
                _uiState.update { it.copy(isUploading = true, errorMessage = null) }

                // Nén ảnh <=480px JPEG 65% (base64 <250KB cho Firestore) + trích xuất
                // embedding 192 chiều từ bitmap đã resize — model TFLite có thể thiếu
                // trên bản build thiếu asset
                val compressed =
                    runCatching {
                        imageCompressor.compressToBase64AndBitmap(imageBytes)
                    }.getOrElse { e ->
                        _uiState.update {
                            it.copy(
                                isUploading = false,
                                errorMessage = "Không xử lý được ảnh chụp: ${e.message ?: "lỗi nén ảnh"}",
                            )
                        }
                        return@launch
                    }
                val (faceImageBase64, faceBitmap) = compressed
                val embedding =
                    runCatching {
                        embedder.extractNormalizedEmbedding(faceBitmap).toList()
                    }.getOrElse { e ->
                        _uiState.update {
                            it.copy(
                                isUploading = false,
                                errorMessage = "Không trích xuất được khuôn mặt: ${e.message ?: "lỗi model"}",
                            )
                        }
                        return@launch
                    }

                if (state.mode == EkycMode.HIGH_VALUE_VERIFY) {
                    verifyForHighValue(embedding)
                } else {
                    submitEnrollment(state, faceImageBase64, embedding)
                }
            }
        }

        private suspend fun submitEnrollment(
            state: EkycCameraUiState,
            faceImageBase64: String,
            embedding: List<Float>,
        ) {
            val submission =
                EkycSubmission(
                    targetCustomerUid = targetCustomerUid,
                    mode = state.mode,
                    faceImageBase64 = faceImageBase64,
                    embedding = embedding,
                    passedLivenessSteps = LIVENESS_STEPS.subList(0, state.stepIndex + 1),
                )
            when (val result = submitEkycFaceUseCase(submission)) {
                is FinDResult.Success ->
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            isCompleted = true,
                            currentStep = LivenessStep.COMPLETED,
                        )
                    }
                is FinDResult.Failure ->
                    _uiState.update {
                        it.copy(isUploading = false, errorMessage = result.error.toUiMessage())
                    }
            }
        }

        private suspend fun verifyForHighValue(probeEmbedding: List<Float>) {
            when (val result = verifyHighValueFaceUseCase(probeEmbedding)) {
                is FinDResult.Success -> {
                    faceVerifyTokenStore.store(result.data.faceVerifyToken, result.data.expiresAtEpochMs)
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            isCompleted = true,
                            currentStep = LivenessStep.COMPLETED,
                        )
                    }
                }
                is FinDResult.Failure ->
                    _uiState.update {
                        it.copy(isUploading = false, errorMessage = result.error.toUiMessage())
                    }
            }
        }
    }
