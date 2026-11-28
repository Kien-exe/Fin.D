package com.haitech.find.features.ekyc.presentation

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.theme.FinDEmeraldAccent
import com.haitech.find.core.designsystem.theme.FinDNavyPrimary
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.features.ekyc.domain.contract.EkycMode
import com.haitech.find.features.ekyc.domain.contract.LivenessStep
import java.io.File

@Composable
fun EkycCameraScreen(
    targetCustomerUid: String,
    targetCustomerName: String?,
    mode: EkycMode,
    onCompleted: () -> Unit,
    onBack: () -> Unit,
    viewModel: EkycCameraViewModel = hiltViewModel(),
) {
    val context = LocalContext.current

    @Suppress("DEPRECATION") // LocalLifecycleOwner ở compose.ui vẫn ổn định cho CameraX bind
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val uiState by viewModel.uiState.collectAsState()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission(),
        ) { granted -> hasCameraPermission = granted }

    LaunchedEffect(Unit) {
        viewModel.initSession(targetCustomerUid.ifBlank { null }, mode)
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LaunchedEffect(uiState.isCompleted) {
        if (uiState.isCompleted) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onCompleted()
        }
    }

    // Error State khi người dùng từ chối quyền Camera
    if (!hasCameraPermission) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(FinDNavyPrimary)
                    .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "Cần quyền truy cập Camera",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Fin.D cần quyền Camera để quét khuôn mặt xác thực eKYC an toàn.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(20.dp))
            FinDButton(
                text = "Cấp quyền Camera",
                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.TextButton(onClick = onBack) {
                Text("Quay lại", color = Color.White)
            }
        }
        return
    }

    val imageCapture = remember { ImageCapture.Builder().build() }
    // Officer hỗ trợ khách tại quầy dùng camera sau; khách tự quét dùng camera trước
    val lensFacing =
        if (mode == EkycMode.OFFICER_ASSISTED_ENROLL) {
            CameraSelector.LENS_FACING_BACK
        } else {
            CameraSelector.LENS_FACING_FRONT
        }

    val ovalBorderColor by
        animateColorAsState(
            targetValue =
                when {
                    uiState.errorMessage != null -> MaterialTheme.colorScheme.error
                    uiState.currentStep == LivenessStep.COMPLETED -> FinDEmeraldAccent
                    else -> Color.White
                },
            animationSpec = tween(durationMillis = 200),
            label = "ekyc_oval_border",
        )

    Box(modifier = Modifier.fillMaxSize().background(FinDNavyPrimary)) {
        // 1. CameraX Preview
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).also { previewView ->
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener(
                        {
                            val provider = cameraProviderFuture.get()
                            val preview =
                                Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }
                            val selector =
                                CameraSelector.Builder().requireLensFacing(lensFacing).build()
                            runCatching {
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    selector,
                                    preview,
                                    imageCapture,
                                )
                            }
                        },
                        ContextCompat.getMainExecutor(ctx),
                    )
                }
            },
        )

        // Nút quay lại góc trái trên
        IconButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.TopStart).padding(start = 8.dp, top = 8.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Quay lại",
                tint = Color.White,
                modifier =
                    Modifier
                        .background(color = Color.Black.copy(alpha = 0.45f), shape = CircleShape)
                        .padding(4.dp),
            )
        }

        // 2. Lớp phủ mờ + Khung Oval cắt trong suốt ở giữa
        Canvas(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
        ) {
            drawRect(color = Color.Black.copy(alpha = 0.62f))
            val ovalWidth = size.width * 0.68f
            val ovalHeight = ovalWidth * 1.32f
            val topLeft = Offset((size.width - ovalWidth) / 2f, size.height * 0.18f)

            drawOval(
                color = Color.Transparent,
                topLeft = topLeft,
                size = Size(ovalWidth, ovalHeight),
                blendMode = BlendMode.Clear,
            )
            drawOval(
                color = ovalBorderColor,
                topLeft = topLeft,
                size = Size(ovalWidth, ovalHeight),
                style = Stroke(width = 3.dp.toPx()),
            )
        }

        // 3. Thanh hướng dẫn Liveness & Tiến độ
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = 36.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (mode == EkycMode.OFFICER_ASSISTED_ENROLL && !targetCustomerName.isNullOrBlank()) {
                Surface(color = FinDEmeraldAccent, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = "Officer hỗ trợ eKYC: $targetCustomerName",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Text(
                text = "Bước ${uiState.stepIndex + 1}/${uiState.totalSteps}",
                style = FinDNumericStyles.MetaNumber,
                color = Color.White.copy(alpha = 0.85f),
            )
            Text(
                text = uiState.currentStep.instruction,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
        }

        // 4. Vùng thao tác dưới cùng
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            uiState.errorMessage?.let { error ->
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (uiState.isUploading) {
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(52.dp))
            } else if (uiState.currentStep != LivenessStep.COMPLETED) {
                FinDButton(
                    text =
                        when (uiState.currentStep) {
                            LivenessStep.LOOK_STRAIGHT -> "Xác nhận: Đã nhìn thẳng"
                            LivenessStep.BLINK_EYES -> "Xác nhận: Đã chớp mắt"
                            LivenessStep.TURN_LEFT -> "Xác nhận & Chụp ảnh eKYC"
                            LivenessStep.COMPLETED -> "Hoàn tất"
                        },
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (uiState.currentStep == LivenessStep.TURN_LEFT) {
                            captureFaceJpeg(
                                context = context,
                                imageCapture = imageCapture,
                                onCaptured = viewModel::submitCapturedFace,
                                onError = {
                                    // ViewModel tự validate bytes rỗng → hiện lỗi inline
                                    viewModel.submitCapturedFace(ByteArray(0))
                                },
                            )
                        } else {
                            viewModel.advanceLivenessStep()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/**
 * Chụp ảnh JPEG vào file cache rồi đọc bytes — ảnh thật sự dùng được
 * (khác với ImageProxy YUV thô của callback onCaptureSuccess).
 */
private fun captureFaceJpeg(
    context: Context,
    imageCapture: ImageCapture,
    onCaptured: (ByteArray) -> Unit,
    onError: () -> Unit,
) {
    val photoFile = File(context.cacheDir, "ekyc_face_${System.currentTimeMillis()}.jpg")
    val options =
        ImageCapture.OutputFileOptions.Builder(photoFile).build()
    imageCapture.takePicture(
        options,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                val bytes = photoFile.readBytes()
                photoFile.delete()
                onCaptured(bytes)
            }

            override fun onError(exception: ImageCaptureException) {
                photoFile.delete()
                onError()
            }
        },
    )
}
