package com.haitech.find.core.common

/**
 * 4 Trạng thái bắt buộc của Definition of Done (DoD):
 * 1. Loading: Skeleton Shimmer
 * 2. Empty: Message + CTA Button
 * 3. Error: Error text + Retry action
 * 4. Success: Happy Path Data
 */
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>

    data class Empty(val message: String, val ctaLabel: String? = null) : UiState<Nothing>

    data class Error(val message: String) : UiState<Nothing>

    data class Success<T>(val data: T) : UiState<T>
}
