package com.example.feature.camera

import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.core.camera.CameraXCaptureManager
import com.example.data.local.AISettingsEntity
import com.example.data.local.CameraSettingsEntity
import com.example.data.local.PhotoEntity
import com.example.ui.CameraViewfinderState
import com.example.ui.theme.LumoraBackground
import com.example.ui.theme.LumoraElevatedBorder
import com.example.ui.theme.LumoraGoldenWarning
import com.example.ui.theme.LumoraPrimaryAccent
import com.example.ui.theme.LumoraPrimaryText
import com.example.ui.theme.LumoraSecondaryAccent
import com.example.ui.theme.LumoraSecondarySurface
import com.example.ui.theme.LumoraSecondaryText
import com.example.ui.theme.LumoraSuccess
import com.example.ui.theme.LumoraSurface
import java.io.File
import java.util.Locale

@Composable
fun LumoraCameraScreen(
    cameraState: CameraViewfinderState,
    cameraSettings: CameraSettingsEntity,
    aiSettings: AISettingsEntity,
    latestPhoto: PhotoEntity?,
    isCameraPermissionGranted: Boolean,
    onRequestCameraPermission: () -> Unit,
    onToggleLens: () -> Unit,
    onSelectMode: (String) -> Unit,
    onZoomSelected: (Float) -> Unit,
    onExposureChanged: (Float) -> Unit,
    onCycleFlash: () -> Unit,
    onCycleTimer: () -> Unit,
    onToggleGrid: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onTapFocus: (Float, Float) -> Unit,
    onTriggerCapture: (suspend () -> File) -> Unit,
    onOpenLatestPhotoInEditor: (Long) -> Unit,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val captureManager = remember { CameraXCaptureManager(context) }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var showExposureSlider by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            captureManager.release()
        }
    }

    LaunchedEffect(
        isCameraPermissionGranted,
        cameraState.isFrontCamera,
        cameraSettings.aspectRatio,
        cameraSettings.flashMode
    ) {
        if (isCameraPermissionGranted) {
            captureManager.bindCameraUseCases(
                lifecycleOwner = lifecycleOwner,
                previewView = previewView,
                isFrontCamera = cameraState.isFrontCamera,
                aspectRatioStr = cameraSettings.aspectRatio,
                flashModeStr = cameraSettings.flashMode
            ) { _, _ -> }
        }
    }

    LaunchedEffect(cameraState.zoomRatio) {
        captureManager.setZoomRatio(cameraState.zoomRatio)
    }

    LaunchedEffect(cameraState.exposureEv) {
        captureManager.setExposureCompensationEv(cameraState.exposureEv)
    }

    LaunchedEffect(cameraSettings.flashMode) {
        captureManager.setFlashMode(cameraSettings.flashMode)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LumoraBackground)
            .testTag("camera_screen")
    ) {
        // 1. Top Pro HUD Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LumoraBackground.copy(alpha = 0.92f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Flash Mode button
            IconButton(
                onClick = onCycleFlash,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("camera_flash_button")
            ) {
                val flashIcon = when (cameraSettings.flashMode) {
                    "ON" -> Icons.Default.FlashOn
                    "OFF" -> Icons.Default.FlashOff
                    else -> Icons.Default.FlashAuto
                }
                Icon(
                    imageVector = flashIcon,
                    contentDescription = "Flash Mode ${cameraSettings.flashMode}",
                    tint = if (cameraSettings.flashMode == "ON") LumoraGoldenWarning else LumoraPrimaryText
                )
            }

            // Timer button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onCycleTimer() }
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .testTag("camera_timer_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = "Timer",
                    tint = if (cameraSettings.timerSeconds > 0) LumoraPrimaryAccent else LumoraPrimaryText,
                    modifier = Modifier.size(20.dp)
                )
                if (cameraSettings.timerSeconds > 0) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${cameraSettings.timerSeconds}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = LumoraPrimaryAccent
                    )
                }
            }

            // Aspect Ratio Pill
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(LumoraSecondarySurface)
                    .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(8.dp))
                    .clickable { onCycleAspectRatio() }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("camera_aspect_ratio_button")
            ) {
                Text(
                    text = cameraSettings.aspectRatio,
                    style = MaterialTheme.typography.labelMedium,
                    color = LumoraPrimaryText
                )
            }

            // Composition Grid Toggle
            IconButton(
                onClick = onToggleGrid,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("camera_grid_button")
            ) {
                Icon(
                    imageVector = Icons.Default.GridOn,
                    contentDescription = "Toggle Composition Grid",
                    tint = if (cameraSettings.gridEnabled) LumoraPrimaryAccent else LumoraSecondaryText
                )
            }

            // Exposure EV Toggle
            IconButton(
                onClick = { showExposureSlider = !showExposureSlider },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("camera_exposure_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Exposure,
                    contentDescription = "Exposure Compensation",
                    tint = if (showExposureSlider || cameraState.exposureEv != 0f) LumoraGoldenWarning else LumoraPrimaryText
                )
            }

            // Settings Access
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("camera_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Camera Settings",
                    tint = LumoraPrimaryText
                )
            }
        }

        // 2. Main Live Viewfinder Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(LumoraSurface)
                .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(20.dp))
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        captureManager.triggerTapToFocus(offset.x, offset.y)
                        onTapFocus(offset.x, offset.y)
                    }
                }
                .testTag("camera_viewfinder_box")
        ) {
            if (isCameraPermissionGranted) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                // Optical Studio Viewfinder backdrop + permission prompt if camera permission not yet granted
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFF132238),
                                    Color(0xFF1E3A3A),
                                    Color(0xFF0E161B)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = "Optical Viewfinder Standby",
                            style = MaterialTheme.typography.titleLarge,
                            color = LumoraPrimaryText
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Grant camera permission for live hardware sensor feed, or tap the shutter below to test the Natural Pro 17-stage pipeline with our Optical Reference Frame.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LumoraSecondaryText,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onRequestCameraPermission,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LumoraPrimaryAccent,
                                contentColor = LumoraBackground
                            ),
                            modifier = Modifier.testTag("viewfinder_grant_permission_button")
                        ) {
                            Text("Enable Live Camera Sensor", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Rule-of-Thirds & Golden Crosshair Composition Grid Overlay
            if (cameraSettings.gridEnabled) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val gridColor = Color.White.copy(alpha = 0.26f)
                    drawLine(gridColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 1.dp.toPx())
                    drawLine(gridColor, Offset(w * 2f / 3f, 0f), Offset(w * 2f / 3f, h), strokeWidth = 1.dp.toPx())
                    drawLine(gridColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 1.dp.toPx())
                    drawLine(gridColor, Offset(0f, h * 2f / 3f), Offset(w, h * 2f / 3f), strokeWidth = 1.dp.toPx())
                }
            }

            // Tap-to-Focus Reticle Indicator
            cameraState.focusTapPoint?.let { (fx, fy) ->
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = LumoraGoldenWarning,
                        radius = 28.dp.toPx(),
                        center = Offset(fx, fy),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    drawCircle(
                        color = LumoraGoldenWarning.copy(alpha = 0.4f),
                        radius = 4.dp.toPx(),
                        center = Offset(fx, fy)
                    )
                }
            }

            // Top Viewfinder Telemetry & AI Auto-Enhancement Indicator Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(LumoraBackground.copy(alpha = 0.78f), RoundedCornerShape(50))
                        .border(
                            1.dp,
                            if (aiSettings.autoEnhancementEnabled) LumoraSecondaryAccent.copy(alpha = 0.6f) else LumoraElevatedBorder,
                            RoundedCornerShape(50)
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = if (aiSettings.autoEnhancementEnabled) LumoraSecondaryAccent else LumoraSecondaryText,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (aiSettings.autoEnhancementEnabled) {
                            "NATURAL PRO AUTO • ${aiSettings.enhancementIntensity}%"
                        } else {
                            "RAW / UNEDITED CAPTURE"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (aiSettings.autoEnhancementEnabled) LumoraSecondaryAccent else LumoraSecondaryText
                    )
                }

                Box(
                    modifier = Modifier
                        .background(LumoraBackground.copy(alpha = 0.78f), RoundedCornerShape(8.dp))
                        .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    val evStr = String.format(Locale.US, "%+.1f EV", cameraState.exposureEv)
                    Text(
                        text = "${cameraSettings.resolution.removePrefix("MAX_")} • $evStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = LumoraPrimaryText
                    )
                }
            }

            // Timer Countdown Overlay
            if (cameraState.countdownSecondsRemaining > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${cameraState.countdownSecondsRemaining}",
                        style = MaterialTheme.typography.displayLarge,
                        color = LumoraPrimaryAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Capture Shutter Flash Animation
            androidx.compose.animation.AnimatedVisibility(
                visible = cameraState.showCaptureFlash,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.75f))
                )
            }

            // Bottom Viewfinder Overlays: Exposure Slider + Zoom Selector + Status Banner
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Status or pipeline progress pill
                val progressText = cameraState.captureProgress?.let {
                    "Step ${it.stepIndex}/${it.totalSteps}: ${it.stageName}"
                } ?: cameraState.statusBanner

                if (!progressText.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .background(LumoraSurface.copy(alpha = 0.90f), RoundedCornerShape(10.dp))
                            .border(1.dp, LumoraPrimaryAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = progressText,
                            style = MaterialTheme.typography.labelMedium,
                            color = LumoraPrimaryText
                        )
                    }
                }

                // Exposure Compensation Slider
                AnimatedVisibility(visible = showExposureSlider) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .background(LumoraSurface.copy(alpha = 0.92f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "EV %+.1f", cameraState.exposureEv),
                            style = MaterialTheme.typography.labelMedium,
                            color = LumoraGoldenWarning,
                            modifier = Modifier.width(64.dp)
                        )
                        Slider(
                            value = cameraState.exposureEv,
                            onValueChange = onExposureChanged,
                            valueRange = -2.0f..2.0f,
                            colors = SliderDefaults.colors(
                                thumbColor = LumoraGoldenWarning,
                                activeTrackColor = LumoraGoldenWarning
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("camera_ev_slider")
                        )
                    }
                }

                // Optical Zoom Pills (1x, 2x, 3x)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(LumoraBackground.copy(alpha = 0.82f), RoundedCornerShape(50))
                        .border(1.dp, LumoraElevatedBorder, RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    listOf(1.0f to "1x", 2.0f to "2x", 3.0f to "3x").forEach { (zoomVal, label) ->
                        val isSelected = kotlin.math.abs(cameraState.zoomRatio - zoomVal) < 0.15f
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) LumoraPrimaryAccent else Color.Transparent)
                                .clickable { onZoomSelected(zoomVal) }
                                .testTag("zoom_button_$label"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) LumoraBackground else LumoraPrimaryText,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // 3. Camera Mode Selector Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("NATURAL PRO", "PORTRAIT", "NIGHT", "RAW+JPEG").forEach { mode ->
                val isSelected = cameraState.cameraMode == mode
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (isSelected) LumoraSecondarySurface else Color.Transparent)
                        .border(
                            1.dp,
                            if (isSelected) LumoraPrimaryAccent else Color.Transparent,
                            RoundedCornerShape(50)
                        )
                        .clickable { onSelectMode(mode) }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("camera_mode_$mode")
                ) {
                    Text(
                        text = mode,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) LumoraPrimaryAccent else LumoraSecondaryText,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        // 4. Primary Bottom Shutter Deck (Last-Photo Thumbnail | Tactile Shutter | Lens Switch)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Last-photo thumbnail badge
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(LumoraSecondarySurface)
                    .border(1.5.dp, LumoraPrimaryAccent.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    .clickable {
                        if (latestPhoto != null) {
                            onOpenLatestPhotoInEditor(latestPhoto.id)
                        } else {
                            onOpenGallery()
                        }
                    }
                    .testTag("camera_last_photo_thumbnail"),
                contentAlignment = Alignment.Center
            ) {
                if (latestPhoto != null) {
                    val imgModel = if (latestPhoto.thumbnailUri.startsWith("/")) {
                        File(latestPhoto.thumbnailUri)
                    } else {
                        latestPhoto.thumbnailUri
                    }
                    AsyncImage(
                        model = imgModel,
                        contentDescription = "Open Latest Captured Photograph in Editor",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.PhotoLibrary,
                        contentDescription = "Open Gallery",
                        tint = LumoraSecondaryText
                    )
                }
            }

            // Main Tactile Shutter Button
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .border(3.dp, LumoraPrimaryAccent, CircleShape)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(
                        if (cameraState.isCapturing) LumoraSecondarySurface else LumoraPrimaryText
                    )
                    .clickable(enabled = !cameraState.isCapturing) {
                        onTriggerCapture {
                            captureManager.capturePhotograph(
                                playShutterSound = cameraSettings.shutterSoundEnabled,
                                cameraMode = cameraState.cameraMode
                            )
                        }
                    }
                    .testTag("camera_shutter_button"),
                contentAlignment = Alignment.Center
            ) {
                if (cameraState.isCapturing) {
                    CircularProgressIndicator(
                        color = LumoraPrimaryAccent,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(34.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, LumoraBackground.copy(alpha = 0.35f), CircleShape)
                    )
                }
            }

            // Front / Rear Camera Switch Button
            IconButton(
                onClick = onToggleLens,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(LumoraSecondarySurface)
                    .border(1.dp, LumoraElevatedBorder, CircleShape)
                    .testTag("camera_switch_lens_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Cameraswitch,
                    contentDescription = "Switch Front/Rear Camera Lens",
                    tint = LumoraPrimaryText,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}
