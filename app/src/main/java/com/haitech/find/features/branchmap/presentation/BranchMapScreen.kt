package com.haitech.find.features.branchmap.presentation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.haitech.find.R
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.FinDStateHandler
import com.haitech.find.core.designsystem.component.FinDToastHost
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.component.ToastData
import com.haitech.find.core.designsystem.component.ToastType
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.branchmap.domain.calculator.DistanceCalculator
import com.haitech.find.features.branchmap.domain.contract.BranchWithDistance
import com.haitech.find.features.branchmap.domain.contract.GeoPoint
import com.haitech.find.features.branchmap.domain.contract.WalkingRoute

/**
 * Màn Bản đồ chi nhánh Neo-Brutalism: Google Map + marker Fin.D, thẻ đường đi bộ (Polyline),
 * dải quick-card chi nhánh, overlay chi tiết theo phong cách viền nét dày / bóng cứng.
 * Giữ nguyên toàn bộ logic quyền GPS, camera 220ms, marker & route.
 */
@Composable
fun BranchMapScreen(viewModel: BranchMapViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val finD = LocalFinDColors.current
    val uiState by viewModel.uiState.collectAsState()

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions(),
        ) { permissions ->
            val granted =
                permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            hasLocationPermission = granted
            if (!granted) {
                viewModel.onLocationPermissionDenied()
            }
        }

    // Lấy vị trí hiện tại bằng FusedLocationProviderClient khi đã có quyền
    LaunchedEffect(hasLocationPermission) {
        if (!hasLocationPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
            return@LaunchedEffect
        }
        val fusedClient = LocationServices.getFusedLocationProviderClient(context)
        runCatching {
            fusedClient
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        viewModel.onUserLocationUpdated(GeoPoint(loc.latitude, loc.longitude))
                    } else {
                        viewModel.onUseFallbackCenterLocation()
                    }
                }.addOnFailureListener { viewModel.onUseFallbackCenterLocation() }
        }.onFailure { viewModel.onUseFallbackCenterLocation() }
    }

    // Error State riêng khi từ chối quyền GPS nhưng người dùng muốn bật lại
    if (!hasLocationPermission && uiState.permissionDeniedExplicitly) {
        LocationPermissionRequiredState(
            onGrant = {
                permissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
            onUseFallback = viewModel::onUseFallbackCenterLocation,
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(finD.bg)) {
        FinDStateHandler(
            state = uiState.branchesState,
            onRetry = viewModel::retryLoadBranches,
            loadingContent = { BranchMapLoading() },
            successContent = { sortedBranches ->
                val userLatLng = LatLng(uiState.userLocation.latitude, uiState.userLocation.longitude)
                val cameraPositionState =
                    rememberCameraPositionState {
                        position = CameraPosition.fromLatLngZoom(userLatLng, 14.5f)
                    }

                LaunchedEffect(uiState.selectedBranch) {
                    uiState.selectedBranch?.let { target ->
                        cameraPositionState.animate(
                            CameraUpdateFactory.newLatLngZoom(
                                LatLng(target.branch.location.latitude, target.branch.location.longitude),
                                15.5f,
                            ),
                            // durationMs = 220: chuẩn animation camera 150-250ms
                            durationMs = 220,
                        )
                    }
                }

                val nearestBranchId =
                    uiState.activeRoute?.targetBranchId ?: sortedBranches.firstOrNull()?.branch?.id

                Box(modifier = Modifier.fillMaxSize()) {
                    GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraPositionState,
                        properties = MapProperties(isMyLocationEnabled = hasLocationPermission),
                        uiSettings =
                            MapUiSettings(
                                myLocationButtonEnabled = hasLocationPermission,
                                zoomControlsEnabled = false,
                            ),
                    ) {
                        // Marker vị trí người dùng
                        Marker(
                            state = MarkerState(position = userLatLng),
                            title = stringResource(R.string.map_marker_your_location),
                            icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE),
                        )

                        // Marker các chi nhánh Fin.D
                        sortedBranches.forEach { item ->
                            val isNearest = item.branch.id == nearestBranchId
                            Marker(
                                state =
                                    MarkerState(
                                        position =
                                            LatLng(
                                                item.branch.location.latitude,
                                                item.branch.location.longitude,
                                            ),
                                    ),
                                title = item.branch.name,
                                snippet = DistanceCalculator.formatDistance(item.distanceMeters),
                                icon =
                                    BitmapDescriptorFactory.defaultMarker(
                                        if (isNearest) {
                                            BitmapDescriptorFactory.HUE_GREEN
                                        } else {
                                            BitmapDescriptorFactory.HUE_RED
                                        },
                                    ),
                                onClick = {
                                    viewModel.onSelectBranch(item)
                                    false
                                },
                            )
                        }

                        // Vẽ đường đi bộ ngắn nhất (Polyline)
                        uiState.activeRoute?.let { route ->
                            Polyline(
                                points = route.polylinePoints.map { LatLng(it.latitude, it.longitude) },
                                color = finD.primary,
                                width = 12f,
                            )
                        }
                    }

                    // Header + thẻ nổi đường đi bộ ngắn nhất
                    Column(
                        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    ) {
                        BranchMapTopBar(branchCount = sortedBranches.size)
                        AnimatedVisibility(
                            visible = uiState.activeRoute != null,
                            enter = fadeIn(tween(200)),
                            exit = fadeOut(tween(200)),
                        ) {
                            uiState.activeRoute?.let { route ->
                                RouteSummaryCard(
                                    route = route,
                                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
                                )
                            }
                        }
                    }

                    // Dải thẻ danh sách chi nhánh đã sắp xếp gần -> xa ở đáy bản đồ
                    LazyRow(
                        modifier =
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 16.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(sortedBranches, key = { it.branch.id }) { item ->
                            BranchQuickCard(
                                item = item,
                                isNearest = item.branch.id == nearestBranchId,
                                onClick = { viewModel.onSelectBranch(item) },
                            )
                        }
                    }
                }
            },
        )

        // Overlay chi tiết chi nhánh (Neo-Brutalism, không dùng ModalBottomSheet của M3)
        uiState.sheetBranch?.let { selected ->
            BranchDetailOverlay(
                item = selected,
                activeRoute = uiState.activeRoute?.takeIf { it.targetBranchId == selected.branch.id },
                isLoadingRoute = uiState.isLoadingRoute,
                onRequestWalkingRoute = { viewModel.loadWalkingRouteTo(selected) },
                onDismiss = viewModel::dismissBranchSheet,
            )
        }

        uiState.routeError?.let { message ->
            FinDToastHost(
                toastData = ToastData(message = message, type = ToastType.ERROR),
                onDismiss = viewModel::clearRouteError,
            )
        }
    }
}

@Composable
private fun BranchMapLoading() {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShimmerBox(Modifier.fillMaxWidth().height(64.dp))
        ShimmerBox(Modifier.fillMaxWidth().weight(1f))
        ShimmerBox(Modifier.fillMaxWidth().height(96.dp))
    }
}

@Composable
private fun LocationPermissionRequiredState(
    onGrant: () -> Unit,
    onUseFallback: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .neoBrutalistDotField(dotColor = finD.dot, backgroundColor = finD.bg)
                .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier =
                Modifier
                    .size(72.dp)
                    .neoBrutalistSurface(
                        backgroundColor = finD.accentCoral,
                        borderColor = finD.border,
                        shadowColor = finD.shadow,
                        cornerRadius = FinDRadii.IconBox,
                        borderWidth = FinDBrutal.BorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffset,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = FinDIcons.MapPinOff,
                contentDescription = null,
                tint = finD.text,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = stringResource(R.string.map_permission_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.map_permission_message),
            style = MaterialTheme.typography.bodyMedium,
            color = finD.textMuted,
        )
        Spacer(Modifier.height(24.dp))
        FinDButton(
            text = stringResource(R.string.map_grant_location),
            onClick = onGrant,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        NeoTextButton(
            text = stringResource(R.string.map_view_fallback),
            onClick = onUseFallback,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun BranchMapTopBar(branchCount: Int) {
    val finD = LocalFinDColors.current
    Column(modifier = Modifier.fillMaxWidth().background(finD.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(36.dp)
                        .neoBrutalistSurface(
                            backgroundColor = finD.accentSky,
                            borderColor = finD.border,
                            shadowColor = finD.shadow,
                            cornerRadius = FinDRadii.IconBox,
                            borderWidth = FinDBrutal.BorderWidth,
                            shadowOffset = FinDBrutal.ShadowOffsetSmall,
                        ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FinDIcons.MapPin,
                    contentDescription = null,
                    tint = finD.text,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.map_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = finD.text,
                )
                Text(
                    text = stringResource(R.string.map_branch_count, branchCount.toString()),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = finD.textMuted,
                )
            }
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(FinDRadii.Badge))
                        .background(finD.accentMint)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text = "$branchCount",
                    style = FinDNumericStyles.MetaNumber,
                    color = finD.text,
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(FinDBrutal.BorderWidth).background(finD.border))
    }
}

@Composable
private fun RouteSummaryCard(
    route: WalkingRoute,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffsetSmall,
                )
                .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .neoBrutalistSurface(
                        backgroundColor = finD.accentMint,
                        borderColor = finD.border,
                        shadowColor = finD.shadow,
                        cornerRadius = FinDRadii.IconBox,
                        borderWidth = FinDBrutal.BorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffsetSmall,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = FinDIcons.Navigation,
                contentDescription = null,
                tint = finD.text,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.map_shortest_walk),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = finD.textMuted,
            )
            Text(
                text =
                    stringResource(
                        R.string.map_route_summary,
                        route.durationMinutes.toString(),
                        DistanceCalculator.formatDistance(route.distanceMeters),
                    ),
                style = FinDNumericStyles.AmountMedium,
                color = finD.successText,
            )
        }
    }
}

@Composable
private fun BranchQuickCard(
    item: BranchWithDistance,
    isNearest: Boolean,
    onClick: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Column(
        modifier =
            Modifier
                .width(230.dp)
                .neoBrutalistSurface(
                    backgroundColor = finD.surface,
                    borderColor = finD.border,
                    shadowColor = finD.shadow,
                    cornerRadius = FinDRadii.Card,
                    borderWidth = FinDBrutal.BorderWidth,
                    shadowOffset = FinDBrutal.ShadowOffsetSmall,
                )
                .clickable(onClick = onClick)
                .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Box(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(FinDRadii.Badge))
                        .background(if (isNearest) finD.accentMint else finD.surfaceAlt)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
            ) {
                Text(
                    text =
                        if (isNearest) {
                            stringResource(R.string.map_nearest)
                        } else {
                            stringResource(R.string.map_branch_label)
                        },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Black,
                    color = finD.text,
                )
            }
            Text(
                text = DistanceCalculator.formatDistance(item.distanceMeters),
                style = FinDNumericStyles.MetaNumber,
                color = finD.successText,
            )
        }
        Text(
            text = item.branch.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black,
            color = finD.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = item.branch.address,
            style = MaterialTheme.typography.labelSmall,
            color = finD.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun BranchDetailOverlay(
    item: BranchWithDistance,
    activeRoute: WalkingRoute?,
    isLoadingRoute: Boolean,
    onRequestWalkingRoute: () -> Unit,
    onDismiss: () -> Unit,
) {
    val finD = LocalFinDColors.current
    AnimatedVisibility(
        visible = true,
        enter = fadeIn(tween(180)),
        exit = fadeOut(tween(180)),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(finD.shadow.copy(alpha = 0.45f))
                    .clickable(onClick = onDismiss),
        )
    }
    AnimatedVisibility(
        visible = true,
        enter = slideInVertically(tween(220)) { it },
        exit = slideOutVertically(tween(220)) { it },
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomCenter) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .neoBrutalistSurface(
                            backgroundColor = finD.surface,
                            borderColor = finD.border,
                            shadowColor = finD.shadow,
                            cornerRadius = FinDRadii.HeroCard,
                            borderWidth = FinDBrutal.BorderWidth,
                            shadowOffset = FinDBrutal.ShadowOffset,
                        )
                        .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = item.branch.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    color = finD.text,
                )
                Text(
                    text = item.branch.address,
                    style = MaterialTheme.typography.bodyMedium,
                    color = finD.textMuted,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = stringResource(R.string.map_open_hours, item.branch.openHours),
                        style = MaterialTheme.typography.labelSmall,
                        color = finD.textMuted,
                    )
                    Text(
                        text = DistanceCalculator.formatDistance(item.distanceMeters),
                        style = FinDNumericStyles.BodyNumber,
                        color = finD.successText,
                    )
                }
                Text(
                    text = stringResource(R.string.map_hotline, item.branch.phone),
                    style = FinDNumericStyles.MetaNumber,
                    color = finD.text,
                )

                if (isLoadingRoute) {
                    ShimmerBox(Modifier.fillMaxWidth().height(50.dp))
                } else {
                    activeRoute?.let { route ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(FinDRadii.CardSmall))
                                    .background(finD.accentMint)
                                    .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = FinDIcons.Navigation,
                                contentDescription = null,
                                tint = finD.text,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text =
                                    stringResource(
                                        R.string.map_walking_info,
                                        route.durationMinutes.toString(),
                                        DistanceCalculator.formatDistance(route.distanceMeters),
                                    ),
                                style = FinDNumericStyles.AmountMedium,
                                color = finD.text,
                            )
                        }
                    }
                    FinDButton(
                        text = stringResource(R.string.map_navigate_walk),
                        onClick = onRequestWalkingRoute,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                NeoTextButton(
                    text = stringResource(R.string.common_close),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Nút dạng chữ Neo-Brutalism (thay TextButton của M3) — đảm bảo touch target >= 48.dp. */
@Composable
private fun NeoTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val finD = LocalFinDColors.current
    Box(
        modifier =
            modifier
                .height(48.dp)
                .clip(RoundedCornerShape(FinDRadii.Button))
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = finD.primary,
        )
    }
}
