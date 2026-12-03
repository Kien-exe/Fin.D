package com.haitech.find.features.branchmap.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.haitech.find.core.common.UiState
import com.haitech.find.core.domain.FinDResult
import com.haitech.find.core.domain.toUiMessage
import com.haitech.find.features.branchmap.domain.contract.BranchWithDistance
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import com.haitech.find.features.branchmap.domain.contract.WalkingCandidate
import com.haitech.find.features.branchmap.domain.contract.WalkingRoute
import com.haitech.find.features.branchmap.domain.usecase.GetNearbyBranchesUseCase
import com.haitech.find.features.branchmap.domain.usecase.GetNearestWalkingRouteUseCase
import com.haitech.find.features.branchmap.domain.usecase.GetShortestWalkingPathUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Tâm TP.HCM — fallback khi không có quyền GPS. */
private val FALLBACK_CENTER = GeoPoint(10.7769, 106.7009)

/** Số chi nhánh tối đa gửi đi đối chiếu lộ trình đường bộ chi tiết. */
private const val MAX_ROUTE_CANDIDATES = 10

/** State màn Bản đồ chi nhánh: danh sách + vị trí user + chi nhánh chọn + route đi bộ. */
data class BranchMapUiState(
    val branchesState: UiState<List<BranchWithDistance>> = UiState.Loading,
    val userLocation: GeoPoint = FALLBACK_CENTER,
    val selectedBranch: BranchWithDistance? = null,
    val sheetBranch: BranchWithDistance? = null,
    val activeRoute: WalkingRoute? = null,
    val isLoadingRoute: Boolean = false,
    val permissionDeniedExplicitly: Boolean = false,
    val routeError: String? = null,
)

/**
 * Quản lý GPS + sắp xếp chi nhánh theo Haversine + tự động chọn chi nhánh có
 * đường đi bộ THỰC TẾ ngắn nhất (top-K Haversine → Distance Matrix walking)
 * mỗi khi load xong vị trí (GPS hoặc fallback).
 */
@HiltViewModel
class BranchMapViewModel
    @Inject
    constructor(
        private val getNearbyBranchesUseCase: GetNearbyBranchesUseCase,
        private val getShortestWalkingPathUseCase: GetShortestWalkingPathUseCase,
        private val getNearestWalkingRouteUseCase: GetNearestWalkingRouteUseCase,
    ) : ViewModel() {
        private val _uiState = MutableStateFlow(BranchMapUiState())
        val uiState: StateFlow<BranchMapUiState> = _uiState.asStateFlow()

        private var routeJob: Job? = null

        init {
            loadBranchesAndNearestRoute(FALLBACK_CENTER)
        }

        /** GPS trả về vị trí thật → tính lại khoảng cách + route tới chi nhánh gần mới. */
        fun onUserLocationUpdated(location: GeoPoint) {
            _uiState.update { it.copy(userLocation = location, permissionDeniedExplicitly = false) }
            loadBranchesAndNearestRoute(location)
        }

        /** User từ chối quyền → fallback tâm TP.HCM, vẫn xem được bản đồ. */
        fun onUseFallbackCenterLocation() {
            _uiState.update {
                it.copy(userLocation = FALLBACK_CENTER, permissionDeniedExplicitly = false)
            }
            loadBranchesAndNearestRoute(FALLBACK_CENTER)
        }

        fun onLocationPermissionDenied() {
            _uiState.update { it.copy(permissionDeniedExplicitly = true) }
        }

        fun retryLoadBranches() {
            loadBranchesAndNearestRoute(_uiState.value.userLocation)
        }

        private fun loadBranchesAndNearestRoute(origin: GeoPoint) {
            viewModelScope.launch {
                _uiState.update { it.copy(branchesState = UiState.Loading) }
                when (val result = getNearbyBranchesUseCase(origin)) {
                    is FinDResult.Success -> {
                        val sorted = result.data
                        if (sorted.isEmpty()) {
                            _uiState.update {
                                it.copy(branchesState = UiState.Empty("Chưa có dữ liệu chi nhánh Fin.D."))
                            }
                        } else {
                            _uiState.update {
                                it.copy(branchesState = UiState.Success(sorted))
                            }
                            // So đường đi bộ THỰC TẾ trên top-K gần nhất (Haversine chỉ là bước lọc)
                            loadNearestWalkingRoute(sorted)
                        }
                    }
                    is FinDResult.Failure ->
                        _uiState.update {
                            it.copy(
                                branchesState = UiState.Error(result.error.toUiMessage()),
                                routeError = result.error.toUiMessage(),
                            )
                        }
                }
            }
        }

        /**
         * Tự động chọn chi nhánh có đường đi bộ ngắn nhất THỰC TẾ: lọc top-[MAX_ROUTE_CANDIDATES]
         * theo Haversine rồi để server so Distance Matrix mode=walking.
         * Lỗi → fallback route tới chi nhánh Haversine gần nhất (không làm hỏng UX).
         */
        private fun loadNearestWalkingRoute(sorted: List<BranchWithDistance>) {
            routeJob?.cancel()
            _uiState.update { it.copy(isLoadingRoute = true, activeRoute = null, routeError = null) }
            routeJob =
                viewModelScope.launch {
                    val candidates =
                        sorted
                            .take(MAX_ROUTE_CANDIDATES)
                            .map { item ->
                                WalkingCandidate(
                                    branchId = item.branch.id,
                                    location = item.branch.location,
                                )
                            }
                    when (
                        val result =
                            getNearestWalkingRouteUseCase(
                                origin = _uiState.value.userLocation,
                                candidates = candidates,
                            )
                    ) {
                        is FinDResult.Success -> {
                            val route = result.data
                            val updatedBranches =
                                sorted
                                    .map { item ->
                                        if (item.branch.id == route.targetBranchId && route.distanceMeters > 0) {
                                            item.copy(distanceMeters = route.distanceMeters)
                                        } else {
                                            item
                                        }
                                    }.sortedBy { it.distanceMeters }
                            val winner =
                                updatedBranches.firstOrNull { it.branch.id == route.targetBranchId }
                                    ?: updatedBranches.first()
                            _uiState.update {
                                it.copy(
                                    branchesState = UiState.Success(updatedBranches),
                                    isLoadingRoute = false,
                                    activeRoute = route,
                                    selectedBranch = winner,
                                    sheetBranch = null,
                                )
                            }
                        }
                        is FinDResult.Failure -> loadWalkingRouteTo(sorted.first())
                    }
                }
        }

        /** Chọn chi nhánh → mở Bottom Sheet; route chỉ tính khi bấm "Dẫn đường". */
        fun onSelectBranch(item: BranchWithDistance) {
            _uiState.update { it.copy(selectedBranch = item, sheetBranch = item, routeError = null) }
        }

        fun dismissBranchSheet() {
            _uiState.update { it.copy(sheetBranch = null) }
        }

        fun loadWalkingRouteTo(item: BranchWithDistance) {
            routeJob?.cancel()
            _uiState.update { it.copy(isLoadingRoute = true, activeRoute = null, routeError = null) }
            routeJob =
                viewModelScope.launch {
                    when (
                        val result =
                            getShortestWalkingPathUseCase(
                                origin = _uiState.value.userLocation,
                                destination = item.branch.location,
                                targetBranchId = item.branch.id,
                            )
                    ) {
                        is FinDResult.Success ->
                            _uiState.update {
                                it.copy(
                                    isLoadingRoute = false,
                                    activeRoute = result.data,
                                    // Route xong → đóng sheet để lộ polyline + thẻ nổi
                                    sheetBranch = null,
                                )
                            }
                        is FinDResult.Failure ->
                            _uiState.update {
                                it.copy(
                                    isLoadingRoute = false,
                                    routeError = result.error.toUiMessage(),
                                )
                            }
                    }
                }
        }

        fun clearRouteError() {
            _uiState.update { it.copy(routeError = null) }
        }
    }
