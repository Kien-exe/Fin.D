package com.haitech.find.features.ekyc.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.auth.domain.usecase.GetCurrentUserUseCase
import com.haitech.find.features.ekyc.domain.contract.EkycMode
import com.haitech.find.features.ekyc.domain.contract.EkycSubmission
import com.haitech.find.features.ekyc.domain.contract.LivenessStep
import com.haitech.find.features.ekyc.domain.usecase.SubmitEkycFaceUseCase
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
    val isUploading: Boolean = false,
    val isCompleted: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Quản lý flow liveness 3 bước (Nhìn thẳng → Chớp mắt → Quay trái) rồi chụp
 * và submit khuôn mặt. `targetCustomerUid` rỗng → tự resolve uid user hiện tại
 * (luồng customer tự enroll).
 */
@HiltViewModel
class EkycCameraViewModel
    @Inject
    constructor(
        private val submitEkycFaceUseCase: SubmitEkycFaceUseCase,
        private val getCurrentUserUseCase: GetCurrentUserUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(EkycCameraUiState())
        val uiState: StateFlow<EkycCameraUiState> = _uiState.asStateFlow()

        private var targetCustomerUid: String = ""
        private var initialized = false

        fun initSession(
            customerUid: String?,
            mode: EkycMode,
        ) {
            if (initialized) return
            initialized = true
            targetCustomerUid = customerUid.orEmpty()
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
                )
            }
        }

        /** Gọi sau khi chụp xong ảnh ở bước TURN_LEFT. */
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
                val submission =
                    EkycSubmission(
                        targetCustomerUid = targetCustomerUid,
                        mode = state.mode,
                        imageBytes = imageBytes,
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
                            it.copy(
                                isUploading = false,
                                errorMessage = result.error.toUiMessage(),
                            )
                        }
                }
            }
        }
    }
