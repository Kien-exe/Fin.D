package com.haitech.find.features.ekyc.presentation

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import com.haitech.find.core.designsystem.component.FinDButton
import com.haitech.find.core.designsystem.component.ShimmerBox
import com.haitech.find.core.designsystem.icon.FinDIcons
import com.haitech.find.core.designsystem.modifier.neoBrutalistDotField
import com.haitech.find.core.designsystem.modifier.neoBrutalistSurface
import com.haitech.find.core.designsystem.theme.FinDBrutal
import com.haitech.find.core.designsystem.theme.FinDNumericStyles
import com.haitech.find.core.designsystem.theme.FinDRadii
import com.haitech.find.core.designsystem.theme.LocalFinDColors
import com.haitech.find.features.ekyc.data.ml.LivenessFrameFeedback
import com.haitech.find.features.ekyc.data.ml.MlKitFaceLivenessAnalyzer
import com.haitech.find.features.ekyc.domain.contract.EkycMode
import com.haitech.find.features.ekyc.domain.contract.LivenessStep
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Màn eKYC / Xác thực khuôn mặt (FaceVerify) Neo-Brutalism.
 *
 * Dùng chung cho 3 chế độ [EkycMode]; FaceVerify là mode [EkycMode.HIGH_VALUE_VERIFY].
 * Giữ nguyên toàn bộ logic CameraX, ML Kit liveness, tự động chụp và upload — chỉ thay tầng UI
 * sang token màu / icon / bề mặt nét dày của design system.
 */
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
    val finD = LocalFinDColors.current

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

    // Ảnh chờ Officer xác nhận ở màn Preview (nguồn CAMERA hoặc GALLERY)
    var pendingFace by remember { mutableStateOf<PendingFaceImage?>(null) }
    val isOfficerMode = mode == EkycMode.OFFICER_ASSISTED_ENROLL

    // Photo Picker (Android 13+ không cần quyền storage); chỉ Officer được tải ảnh tĩnh
    val galleryLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            // uri == null → user bấm hủy, giữ nguyên màn camera
            if (uri == null) return@rememberLauncherForActivityResult
            val loaded = loadGalleryImage(context, uri)
            if (loaded == null) {
                viewModel.showLocalError("Không đọc được ảnh từ thư viện. Vui lòng chọn ảnh khác.")
            } else {
                pendingFace = loaded
            }
        }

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
        CameraPermissionRequiredState(
            onGrant = {
                val activity = context as? Activity
                // shouldShowRequestPermissionRationale = false sau khi user chọn
                // "Don't ask again" → không thể hỏi lại, phải mở Settings thủ công.
                if (activity != null &&
                    !ActivityCompat.shouldShowRequestPermissionRationale(
                        activity,
                        Manifest.permission.CAMERA,
                    )
                ) {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        },
                    )
                } else {
                    permissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onBack = onBack,
        )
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
    val isFrontCamera = lensFacing == CameraSelector.LENS_FACING_FRONT

    // ML Kit liveness analyzer — tự động nhận diện 3 bước, nút bấm là fallback
    val livenessAnalyzer =
        remember(viewModel) {
            MlKitFaceLivenessAnalyzer(
                currentStepProvider = { viewModel.uiState.value.currentStep },
                isFrontCamera = isFrontCamera,
                onFeedback = { feedback ->
                    when (feedback) {
                        is LivenessFrameFeedback.StepPassed ->
                            viewModel.onLivenessStepDetected(feedback.passedStep)
                        is LivenessFrameFeedback.Guidance -> viewModel.onLivenessGuidance(feedback.message)
                        LivenessFrameFeedback.NoFaceDetected ->
                            viewModel.onLivenessGuidance("Không thấy khuôn mặt trong khung")
                        LivenessFrameFeedback.MultipleFacesDetected ->
                            viewModel.onLivenessGuidance("Chỉ giữ 1 khuôn mặt trong khung")
                    }
                },
            )
        }
    DisposableEffect(livenessAnalyzer) {
        onDispose { livenessAnalyzer.close() }
    }
    val imageAnalysis =
        remember {
            ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
        }
    LaunchedEffect(imageAnalysis, livenessAnalyzer) {
        imageAnalysis.setAnalyzer(ContextCompat.getMainExecutor(context), livenessAnalyzer)
    }

    // Tự chụp khi analyzer xác nhận bước TURN_LEFT
    LaunchedEffect(uiState.autoCapturePending) {
        if (uiState.autoCapturePending) {
            viewModel.onAutoCaptureHandled()
            captureFaceJpeg(
                context = context,
                imageCapture = imageCapture,
                onCaptured = { bytes ->
                    val decoded = decodePendingFace(bytes, FaceImageSource.CAMERA)
                    if (decoded == null) {
                        viewModel.showLocalError("Không đọc được ảnh chụp. Vui lòng chụp lại.")
                    } else {
                        pendingFace = decoded
                    }
                },
                onError = { viewModel.submitCapturedFace(ByteArray(0)) },
            )
        }
    }

    val ovalBorderColor by
        animateColorAsState(
            targetValue =
                when {
                    uiState.errorMessage != null -> finD.error
                    uiState.currentStep == LivenessStep.COMPLETED -> finD.success
                    else -> Color.White
                },
            animationSpec = tween(durationMillis = 200),
            label = "ekyc_oval_border",
        )

    // Màn Preview: Officer duyệt ảnh trước khi lưu eKYC (áp dụng cả ảnh chụp lẫn ảnh thư viện)
    pendingFace?.let { pending ->
        PendingFacePreviewScreen(
            pending = pending,
            isUploading = uiState.isUploading,
            errorMessage = uiState.errorMessage,
            onRetake = { pendingFace = null },
            onPickAgain = {
                galleryLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onConfirm = {
                val bytes = pending.jpegBytes
                pendingFace = null
                viewModel.submitCapturedFace(bytes)
            },
        )
        return
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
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
                                    imageAnalysis,
                                )
                            }
                        },
                        ContextCompat.getMainExecutor(ctx),
                    )
                }
            },
        )

        // Nút quay lại góc trái trên (nét dày + bóng cứng)
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 12.dp)
                    .size(48.dp)
                    .clip(RoundedCornerShape(FinDRadii.Button))
                    .background(finD.surface)
                    .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Button))
                    .clickable(onClick = onBack)
                    .semantics { contentDescription = "Quay lại" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = FinDIcons.ArrowLeft,
                contentDescription = null,
                tint = finD.text,
                modifier = Modifier.size(24.dp),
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

        // 3. Thẻ hướng dẫn Liveness & Tiến độ
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LivenessInstructionCard(
                mode = mode,
                targetCustomerName = targetCustomerName,
                stepIndex = uiState.stepIndex,
                totalSteps = uiState.totalSteps,
                instruction = uiState.currentStep.instruction,
                guidance = uiState.livenessGuidance,
            )

            uiState.errorMessage?.let { error ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .neoBrutalistSurface(
                                backgroundColor = finD.errorBg,
                                borderColor = finD.border,
                                shadowColor = finD.shadow,
                                cornerRadius = FinDRadii.Card,
                                borderWidth = FinDBrutal.BorderWidth,
                                shadowOffset = FinDBrutal.ShadowOffsetSmall,
                            )
                            .padding(12.dp),
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = finD.error,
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
                                onCaptured = { bytes ->
                                    val decoded = decodePendingFace(bytes, FaceImageSource.CAMERA)
                                    if (decoded == null) {
                                        viewModel.showLocalError("Không đọc được ảnh chụp. Vui lòng chụp lại.")
                                    } else {
                                        pendingFace = decoded
                                    }
                                },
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

                // Officer hỗ trợ khách: cho phép tải ảnh tĩnh từ thư viện (Photo Picker)
                if (isOfficerMode && !uiState.isUploading && uiState.currentStep != LivenessStep.COMPLETED) {
                    Spacer(Modifier.height(10.dp))
                    FinDButton(
                        text = "Tải ảnh từ thư viện",
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors =
                            androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = finD.surface,
                                contentColor = finD.text,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionRequiredState(
    onGrant: () -> Unit,
    onBack: () -> Unit,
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
                        backgroundColor = finD.accentBlue,
                        borderColor = finD.border,
                        shadowColor = finD.shadow,
                        cornerRadius = FinDRadii.IconBox,
                        borderWidth = FinDBrutal.BorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffset,
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = FinDIcons.Camera,
                contentDescription = null,
                tint = finD.text,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = "Cần quyền truy cập Camera",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = finD.text,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Fin.D cần quyền Camera để quét khuôn mặt xác thực eKYC an toàn.",
            style = MaterialTheme.typography.bodyMedium,
            color = finD.textMuted,
        )
        Spacer(Modifier.height(24.dp))
        FinDButton(
            text = "Cấp quyền Camera",
            onClick = onGrant,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(FinDRadii.Button))
                    .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Quay lại",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = finD.primary,
            )
        }
    }
}

@Composable
private fun LivenessInstructionCard(
    mode: EkycMode,
    targetCustomerName: String?,
    stepIndex: Int,
    totalSteps: Int,
    instruction: String,
    guidance: String?,
) {
    val finD = LocalFinDColors.current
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
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(FinDRadii.IconBox))
                        .background(finD.accentSky)
                        .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.IconBox)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FinDIcons.Camera,
                    contentDescription = null,
                    tint = finD.text,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = modeTitle(mode),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Black,
                    color = finD.text,
                )
                if (mode == EkycMode.OFFICER_ASSISTED_ENROLL && !targetCustomerName.isNullOrBlank()) {
                    Text(
                        text = "Officer hỗ trợ: $targetCustomerName",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = finD.textMuted,
                    )
                }
            }
            Text(
                text = "${stepIndex + 1}/$totalSteps",
                style = FinDNumericStyles.HeadingNumber,
                color = finD.primary,
            )
        }

        LivenessProgressSegments(stepIndex = stepIndex, totalSteps = totalSteps)

        Text(
            text = instruction,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = finD.text,
        )
        guidance?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelMedium,
                color = finD.textMuted,
            )
        }
    }
}

/** Thanh tiến độ liveness dạng đoạn nét dày (Neo-Brutalism — không dùng LinearProgressIndicator). */
@Composable
private fun LivenessProgressSegments(
    stepIndex: Int,
    totalSteps: Int,
) {
    val finD = LocalFinDColors.current
    Row(
        modifier = Modifier.fillMaxWidth().height(10.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        repeat(totalSteps.coerceAtLeast(1)) { index ->
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .clip(RoundedCornerShape(FinDRadii.Badge))
                        .background(if (index <= stepIndex) finD.primary else finD.surfaceAlt)
                        .border(FinDBrutal.BadgeBorderWidth, finD.border, RoundedCornerShape(FinDRadii.Badge)),
            )
        }
    }
}

private fun modeTitle(mode: EkycMode): String =
    when (mode) {
        EkycMode.CUSTOMER_SELF_ENROLL -> "Đăng ký eKYC khuôn mặt"
        EkycMode.HIGH_VALUE_VERIFY -> "Xác thực khuôn mặt (GD giá trị cao)"
        EkycMode.OFFICER_ASSISTED_ENROLL -> "eKYC hỗ trợ tại quầy"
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

// =====================================================================================
// Ảnh eKYC chờ xác nhận — dùng chung cho ảnh CameraX lẫn ảnh thư viện (Officer)
// =====================================================================================

private enum class FaceImageSource { CAMERA, GALLERY }

/** Ảnh JPEG chờ duyệt: bytes gốc để submit + bitmap đã sample cho preview. */
private data class PendingFaceImage(
    val jpegBytes: ByteArray,
    val previewBitmap: Bitmap,
    val source: FaceImageSource,
)

/** Decode ảnh CameraX JPEG → bitmap preview (sample xuống <= [MAX_PREVIEW_DIMENSION]). */
private fun decodePendingFace(
    jpegBytes: ByteArray,
    source: FaceImageSource,
): PendingFaceImage? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) > MAX_PREVIEW_DIMENSION) {
        sample *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    val bitmap =
        BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.size, opts) ?: return null
    return PendingFaceImage(jpegBytes = jpegBytes, previewBitmap = bitmap, source = source)
}

/**
 * Đọc ảnh từ Photo Picker Uri → JPEG bytes (sample + nén sẵn) để tái sử dụng
 * nguyên pipeline `submitCapturedFace` (compress → embedding → upload).
 * Trả null nếu ảnh lỗi/không giải mã được.
 */
private fun loadGalleryImage(
    context: Context,
    uri: Uri,
): PendingFaceImage? =
    runCatching {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) > MAX_GALLERY_DIMENSION) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded =
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null

        val out = ByteArrayOutputStream()
        decoded.compress(Bitmap.CompressFormat.JPEG, GALLERY_JPEG_QUALITY, out)
        PendingFaceImage(
            jpegBytes = out.toByteArray(),
            previewBitmap = decoded,
            source = FaceImageSource.GALLERY,
        )
    }.getOrNull()

/** Màn Preview duyệt ảnh eKYC — Neo-Brutalism, nhãn nguồn + Chọn lại/Chụp lại/Xác nhận. */
@Composable
private fun PendingFacePreviewScreen(
    pending: PendingFaceImage,
    isUploading: Boolean,
    errorMessage: String?,
    onRetake: () -> Unit,
    onPickAgain: () -> Unit,
    onConfirm: () -> Unit,
) {
    val finD = LocalFinDColors.current
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        Image(
            bitmap = pending.previewBitmap.asImageBitmap(),
            contentDescription = "Ảnh eKYC chờ xác nhận",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )

        // Nút quay lại
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 12.dp, top = 12.dp)
                    .size(48.dp)
                    .clip(RoundedCornerShape(FinDRadii.Button))
                    .background(finD.surface)
                    .border(FinDBrutal.BorderWidth, finD.border, RoundedCornerShape(FinDRadii.Button))
                    .clickable(onClick = onRetake)
                    .semantics { contentDescription = "Quay lại chụp/chọn lại" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = FinDIcons.ArrowLeft,
                contentDescription = null,
                tint = finD.text,
                modifier = Modifier.size(24.dp),
            )
        }

        // Nhãn nguồn ảnh — góc trên phải
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 12.dp, top = 12.dp)
                    .neoBrutalistSurface(
                        backgroundColor = finD.accentSoft,
                        borderColor = finD.border,
                        shadowColor = finD.shadow,
                        cornerRadius = FinDRadii.Badge,
                        borderWidth = FinDBrutal.BadgeBorderWidth,
                        shadowOffset = FinDBrutal.ShadowOffsetSmall,
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text =
                    if (pending.source == FaceImageSource.GALLERY) {
                        "Ảnh tải lên từ thư viện"
                    } else {
                        "Ảnh chụp trực tiếp"
                    },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = finD.text,
            )
        }

        // Card hành động dưới cùng
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            errorMessage?.let { error ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .neoBrutalistSurface(
                                backgroundColor = finD.errorBg,
                                borderColor = finD.border,
                                shadowColor = finD.shadow,
                                cornerRadius = FinDRadii.Card,
                                borderWidth = FinDBrutal.BorderWidth,
                                shadowOffset = FinDBrutal.ShadowOffsetSmall,
                            )
                            .padding(12.dp),
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = finD.error,
                    )
                }
            }

            // Ảnh từ thư viện (Officer): Chọn ảnh khác / Chụp ảnh trực tiếp.
            // Ảnh Camera: nút "Chụp lại" đã bỏ — mũi tên quay lại góc trái trên
            // làm cùng việc onRetake, tránh trùng nút.
            if (pending.source == FaceImageSource.GALLERY) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FinDButton(
                        text = "Chọn ảnh khác",
                        onClick = onPickAgain,
                        modifier = Modifier.weight(1f),
                        enabled = !isUploading,
                        colors =
                            androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = finD.surface,
                                contentColor = finD.text,
                            ),
                    )
                    FinDButton(
                        text = "Chụp ảnh trực tiếp",
                        onClick = onRetake,
                        modifier = Modifier.weight(1f),
                        enabled = !isUploading,
                        colors =
                            androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = finD.surfaceAlt,
                                contentColor = finD.text,
                            ),
                    )
                }
            }

            FinDButton(
                text = "Xác nhận lưu eKYC",
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isUploading,
                isLoading = isUploading,
            )
        }
    }
}

private const val MAX_PREVIEW_DIMENSION = 1024
private const val MAX_GALLERY_DIMENSION = 1600
private const val GALLERY_JPEG_QUALITY = 88
