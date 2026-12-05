package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.common.configureAppCheck
import com.example.feature.camera.LumoraCameraScreen
import com.example.feature.editor.LumoraPhotoEditorScreen
import com.example.feature.gallery.LumoraGalleryScreen
import com.example.feature.onboarding.LumoraOnboardingScreen
import com.example.feature.onboarding.LumoraSplashScreen
import com.example.feature.settings.LumoraSettingsScreen
import com.example.feature.studio.LumoraAIStudioScreen
import com.example.ui.LumoraDestination
import com.example.ui.LumoraViewModel
import com.example.ui.theme.LumoraBackground
import com.example.ui.theme.LumoraCameraTheme
import com.example.ui.theme.LumoraPrimaryAccent
import com.example.ui.theme.LumoraPrimaryText
import com.example.ui.theme.LumoraSecondarySurface
import com.example.ui.theme.LumoraSecondaryText
import com.example.ui.theme.LumoraSurface

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // CRITICAL STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            LumoraCameraTheme {
                LumoraCameraAppShell()
            }
        }
    }
}

@Composable
fun LumoraCameraAppShell(
    viewModel: LumoraViewModel = viewModel(
        factory = LumoraViewModel.provideFactory(LocalContext.current)
    )
) {
    val context = LocalContext.current
    val currentDest by viewModel.currentDestination.collectAsStateWithLifecycle()
    val allPhotos by viewModel.allPhotos.collectAsStateWithLifecycle()
    val cameraSettings by viewModel.cameraSettings.collectAsStateWithLifecycle()
    val aiSettings by viewModel.aiSettings.collectAsStateWithLifecycle()
    val cameraState by viewModel.cameraState.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val hardwareProfiles by viewModel.hardwareProfiles.collectAsStateWithLifecycle()
    val availableStorageMb by viewModel.availableStorageMb.collectAsStateWithLifecycle()

    val studioTargetBitmap by viewModel.studioTargetBitmap.collectAsStateWithLifecycle()
    val studioEnhancedPreview by viewModel.studioEnhancedPreview.collectAsStateWithLifecycle()
    val studioSceneState by viewModel.studioSceneState.collectAsStateWithLifecycle()
    val studioCritiqueState by viewModel.studioCritiqueState.collectAsStateWithLifecycle()
    val creativeLabState by viewModel.creativeLabState.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    // BackHandler for secondary screens returning cleanly to the primary Camera viewfinder
    if (currentDest != LumoraDestination.CAMERA &&
        currentDest != LumoraDestination.SPLASH &&
        currentDest != LumoraDestination.ONBOARDING
    ) {
        BackHandler {
            viewModel.navigateTo(LumoraDestination.CAMERA)
        }
    }

    val showBottomBar = currentDest != LumoraDestination.SPLASH &&
        currentDest != LumoraDestination.ONBOARDING

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = LumoraBackground,
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = LumoraSurface,
                    contentColor = LumoraPrimaryText
                ) {
                    val navItems = listOf(
                        Triple(LumoraDestination.CAMERA, Icons.Default.CameraAlt, "nav_camera"),
                        Triple(LumoraDestination.GALLERY, Icons.Default.PhotoLibrary, "nav_gallery"),
                        Triple(LumoraDestination.EDITOR, Icons.Default.Tune, "nav_editor"),
                        Triple(LumoraDestination.STUDIO, Icons.Default.AutoAwesome, "nav_studio"),
                        Triple(LumoraDestination.SETTINGS, Icons.Default.Settings, "nav_settings")
                    )

                    navItems.forEach { (dest, icon, tag) ->
                        NavigationBarItem(
                            selected = currentDest == dest,
                            onClick = { viewModel.navigateTo(dest) },
                            icon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = dest.label
                                )
                            },
                            label = { Text(dest.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = LumoraBackground,
                                selectedTextColor = LumoraPrimaryAccent,
                                indicatorColor = LumoraPrimaryAccent,
                                unselectedIconColor = LumoraSecondaryText,
                                unselectedTextColor = LumoraSecondaryText
                            ),
                            modifier = Modifier.testTag(tag)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentDest) {
                LumoraDestination.SPLASH -> {
                    LumoraSplashScreen()
                }
                LumoraDestination.ONBOARDING -> {
                    LumoraOnboardingScreen(
                        isCameraPermissionGranted = hasCameraPermission,
                        onRequestCameraPermission = {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onFinishOnboarding = { cloudConsent ->
                            viewModel.completeOnboarding(cloudConsent)
                        }
                    )
                }
                LumoraDestination.CAMERA -> {
                    LumoraCameraScreen(
                        cameraState = cameraState,
                        cameraSettings = cameraSettings,
                        aiSettings = aiSettings,
                        latestPhoto = allPhotos.firstOrNull(),
                        isCameraPermissionGranted = hasCameraPermission,
                        onRequestCameraPermission = {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onToggleLens = viewModel::toggleCameraLens,
                        onSelectMode = viewModel::selectCameraMode,
                        onZoomSelected = viewModel::setCameraZoom,
                        onExposureChanged = viewModel::setExposureCompensation,
                        onCycleFlash = viewModel::cycleFlashMode,
                        onCycleTimer = viewModel::cycleTimerSeconds,
                        onToggleGrid = viewModel::toggleCompositionGrid,
                        onCycleAspectRatio = viewModel::cycleAspectRatio,
                        onTapFocus = viewModel::recordTapFocusPoint,
                        onTriggerCapture = viewModel::triggerShutterWithTimer,
                        onOpenLatestPhotoInEditor = { photoId ->
                            viewModel.loadPhotoIntoEditor(photoId, navigateToEditor = true)
                        },
                        onOpenGallery = { viewModel.navigateTo(LumoraDestination.GALLERY) },
                        onOpenSettings = { viewModel.navigateTo(LumoraDestination.SETTINGS) }
                    )
                }
                LumoraDestination.GALLERY -> {
                    LumoraGalleryScreen(
                        photos = allPhotos,
                        onSelectPhotoForEditor = { photoId ->
                            viewModel.loadPhotoIntoEditor(photoId, navigateToEditor = true)
                        },
                        onToggleFavourite = viewModel::togglePhotoFavourite,
                        onDeletePhoto = viewModel::deletePhoto,
                        onNavigateToCamera = { viewModel.navigateTo(LumoraDestination.CAMERA) }
                    )
                }
                LumoraDestination.EDITOR -> {
                    LumoraPhotoEditorScreen(
                        editorState = editorState,
                        onSplitFractionChange = viewModel::updateSplitSlider,
                        onHoldOriginalChange = viewModel::setHoldOriginalOnly,
                        onIntensityChange = { viewModel.updateEditorIntensity(it) },
                        onApplyPreset = viewModel::applyEditorProfilePreset,
                        onResetToOriginal = viewModel::resetEditorToOriginal,
                        onUndo = viewModel::undoEdit,
                        onRedo = viewModel::redoEdit,
                        onSaveAndExport = viewModel::saveAndExportEditorPhoto,
                        onSharePhoto = { viewModel.shareActivePhotograph(context) },
                        onLaunchAiStudio = { viewModel.navigateTo(LumoraDestination.STUDIO) }
                    )
                }
                LumoraDestination.STUDIO -> {
                    LumoraAIStudioScreen(
                        aiSettings = aiSettings,
                        studioTargetBitmap = studioTargetBitmap,
                        studioEnhancedPreview = studioEnhancedPreview,
                        studioSceneState = studioSceneState,
                        studioCritiqueState = studioCritiqueState,
                        creativeLabState = creativeLabState,
                        onToggleCloudConsent = { enabled ->
                            viewModel.updateAISetting { it.copy(cloudAnalysisEnabled = enabled) }
                        },
                        onImportPhotoUri = viewModel::importExternalPhotoUriForStudio,
                        onRunLocalAnalysis = { viewModel.runLocalSceneAnalysisInStudio() },
                        onRunCloudGeminiSceneAnalysis = viewModel::runCloudGeminiSceneAnalysisInStudio,
                        onRunHighThinkingCritique = viewModel::runHighThinkingPhotographicCritique,
                        onGenerateCreativeImage = viewModel::generateOrRemixInCreativeLab,
                        onSaveCreativeResultToGallery = viewModel::saveCreativeLabResultToGallery,
                        onOpenInEditor = { viewModel.navigateTo(LumoraDestination.EDITOR) }
                    )
                }
                LumoraDestination.SETTINGS -> {
                    LumoraSettingsScreen(
                        cameraSettings = cameraSettings,
                        aiSettings = aiSettings,
                        hardwareProfiles = hardwareProfiles,
                        availableStorageMb = availableStorageMb,
                        photoCount = allPhotos.size,
                        onUpdateCameraSettings = viewModel::updateCameraSetting,
                        onUpdateAISettings = viewModel::updateAISetting
                    )
                }
            }
        }
    }
}
