package com.example.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.ai.CreativeAspectRatio
import com.example.core.ai.CreativeImageModel
import com.example.core.ai.CreativeImageSize
import com.example.core.ai.LocalSceneAnalysisReport
import com.example.core.camera.CameraHardwareProfile
import com.example.core.processing.PipelineProgress
import com.example.data.local.AISettingsEntity
import com.example.data.local.CameraSettingsEntity
import com.example.data.local.EditHistoryEntity
import com.example.data.local.LumoraDatabase
import com.example.data.local.PhotoEntity
import com.example.data.repository.LumoraRepository
import com.example.domain.entity.EnhancementParameters
import com.example.feature.editor.EditorSnapshot
import com.example.feature.editor.PhotoEditorUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class LumoraDestination(val route: String, val label: String) {
    SPLASH("splash", "Splash"),
    ONBOARDING("onboarding", "Onboarding"),
    CAMERA("camera", "Camera"),
    GALLERY("gallery", "Gallery"),
    EDITOR("editor", "Editor"),
    STUDIO("studio", "AI Studio"),
    SETTINGS("settings", "Settings")
}

sealed interface StudioSceneUiState {
    data object Idle : StudioSceneUiState
    data object AnalyzingLocal : StudioSceneUiState
    data object AnalyzingCloudGemini : StudioSceneUiState
    data class Success(
        val sourceLabel: String,
        val parameters: EnhancementParameters,
        val localReport: LocalSceneAnalysisReport?
    ) : StudioSceneUiState
    data class Error(val message: String) : StudioSceneUiState
}

sealed interface StudioCritiqueUiState {
    data object Idle : StudioCritiqueUiState
    data object Thinking : StudioCritiqueUiState
    data class Streaming(val partialText: String) : StudioCritiqueUiState
    data class Success(val fullCritique: String) : StudioCritiqueUiState
    data class Error(val message: String) : StudioCritiqueUiState
}

sealed interface CreativeLabUiState {
    data object Idle : CreativeLabUiState
    data object Generating : CreativeLabUiState
    data class Success(val bitmap: Bitmap, val promptUsed: String) : CreativeLabUiState
    data class Error(val message: String) : CreativeLabUiState
}

data class CameraViewfinderState(
    val isFrontCamera: Boolean = false,
    val cameraMode: String = "NATURAL PRO", // NATURAL PRO, PORTRAIT, NIGHT, RAW+JPEG
    val exposureEv: Float = 0.0f,
    val zoomRatio: Float = 1.0f,
    val isCapturing: Boolean = false,
    val countdownSecondsRemaining: Int = 0,
    val showCaptureFlash: Boolean = false,
    val focusTapPoint: Pair<Float, Float>? = null,
    val captureProgress: PipelineProgress? = null,
    val statusBanner: String? = null,
    val hardwareReady: Boolean = true
)

class LumoraViewModel(
    private val appContext: Context,
    private val repository: LumoraRepository
) : ViewModel() {

    val allPhotos: StateFlow<List<PhotoEntity>> = repository.allPhotosFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cameraSettings: StateFlow<CameraSettingsEntity> = repository.cameraSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CameraSettingsEntity())

    val aiSettings: StateFlow<AISettingsEntity> = repository.aiSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AISettingsEntity())

    private val _currentDestination = MutableStateFlow(LumoraDestination.SPLASH)
    val currentDestination: StateFlow<LumoraDestination> = _currentDestination.asStateFlow()

    private val _cameraState = MutableStateFlow(CameraViewfinderState())
    val cameraState: StateFlow<CameraViewfinderState> = _cameraState.asStateFlow()

    private val _editorState = MutableStateFlow(PhotoEditorUiState())
    val editorState: StateFlow<PhotoEditorUiState> = _editorState.asStateFlow()

    private val _hardwareProfiles = MutableStateFlow<List<CameraHardwareProfile>>(emptyList())
    val hardwareProfiles: StateFlow<List<CameraHardwareProfile>> = _hardwareProfiles.asStateFlow()

    private val _availableStorageMb = MutableStateFlow(1024L)
    val availableStorageMb: StateFlow<Long> = _availableStorageMb.asStateFlow()

    // AI Studio states
    private val _studioTargetBitmap = MutableStateFlow<Bitmap?>(null)
    val studioTargetBitmap: StateFlow<Bitmap?> = _studioTargetBitmap.asStateFlow()

    private val _studioEnhancedPreview = MutableStateFlow<Bitmap?>(null)
    val studioEnhancedPreview: StateFlow<Bitmap?> = _studioEnhancedPreview.asStateFlow()

    private val _studioSceneState = MutableStateFlow<StudioSceneUiState>(StudioSceneUiState.Idle)
    val studioSceneState: StateFlow<StudioSceneUiState> = _studioSceneState.asStateFlow()

    private val _studioCritiqueState = MutableStateFlow<StudioCritiqueUiState>(StudioCritiqueUiState.Idle)
    val studioCritiqueState: StateFlow<StudioCritiqueUiState> = _studioCritiqueState.asStateFlow()

    private val _creativeLabState = MutableStateFlow<CreativeLabUiState>(CreativeLabUiState.Idle)
    val creativeLabState: StateFlow<CreativeLabUiState> = _creativeLabState.asStateFlow()

    private var activeEditorJob: Job? = null

    init {
        viewModelScope.launch {
            _hardwareProfiles.value = repository.queryHardwareCapabilities()
            _availableStorageMb.value = repository.storageExporter.getAvailableStorageMb()
            repository.ensureSeededSamplePhotos()

            val currentAi = repository.getAISettings()
            delay(900L) // Minimal splash transition
            _currentDestination.value = if (currentAi.onboardingCompleted) {
                LumoraDestination.CAMERA
            } else {
                LumoraDestination.ONBOARDING
            }

            // Initialize default photo in Editor & AI Studio once seeded
            val initialPhotos = repository.allPhotosFlow.stateIn(viewModelScope).value
            initialPhotos.firstOrNull()?.let { firstPhoto ->
                loadPhotoIntoEditor(firstPhoto.id, navigateToEditor = false)
            }
        }
    }

    fun navigateTo(destination: LumoraDestination) {
        if (destination == LumoraDestination.EDITOR && _editorState.value.photoEntity == null) {
            allPhotos.value.firstOrNull()?.let { loadPhotoIntoEditor(it.id, navigateToEditor = true) }
                ?: run { _currentDestination.value = destination }
        } else {
            _currentDestination.value = destination
        }
    }

    fun completeOnboarding(enableCloudConsent: Boolean) {
        viewModelScope.launch {
            val current = repository.getAISettings()
            repository.saveAISettings(
                current.copy(
                    onboardingCompleted = true,
                    cloudAnalysisEnabled = enableCloudConsent
                )
            )
            _currentDestination.value = LumoraDestination.CAMERA
        }
    }

    // --- Camera Controls ---
    fun toggleCameraLens() {
        _cameraState.update { it.copy(isFrontCamera = !it.isFrontCamera) }
    }

    fun selectCameraMode(mode: String) {
        _cameraState.update { it.copy(cameraMode = mode) }
    }

    fun setCameraZoom(zoom: Float) {
        _cameraState.update { it.copy(zoomRatio = zoom) }
        viewModelScope.launch {
            val current = repository.getCameraSettings()
            repository.saveCameraSettings(current.copy(zoom = zoom))
        }
    }

    fun setExposureCompensation(ev: Float) {
        _cameraState.update { it.copy(exposureEv = ev.coerceIn(-2.0f, 2.0f)) }
    }

    fun cycleFlashMode() {
        viewModelScope.launch {
            val current = repository.getCameraSettings()
            val next = when (current.flashMode) {
                "AUTO" -> "ON"
                "ON" -> "OFF"
                else -> "AUTO"
            }
            repository.saveCameraSettings(current.copy(flashMode = next))
        }
    }

    fun cycleTimerSeconds() {
        viewModelScope.launch {
            val current = repository.getCameraSettings()
            val next = when (current.timerSeconds) {
                0 -> 3
                3 -> 10
                else -> 0
            }
            repository.saveCameraSettings(current.copy(timerSeconds = next))
        }
    }

    fun toggleCompositionGrid() {
        viewModelScope.launch {
            val current = repository.getCameraSettings()
            repository.saveCameraSettings(current.copy(gridEnabled = !current.gridEnabled))
        }
    }

    fun cycleAspectRatio() {
        viewModelScope.launch {
            val current = repository.getCameraSettings()
            val next = when (current.aspectRatio) {
                "4:3" -> "16:9"
                "16:9" -> "1:1"
                else -> "4:3"
            }
            repository.saveCameraSettings(current.copy(aspectRatio = next))
        }
    }

    fun recordTapFocusPoint(x: Float, y: Float) {
        viewModelScope.updateFocusIndicator(x, y)
    }

    private fun kotlinx.coroutines.CoroutineScope.updateFocusIndicator(x: Float, y: Float) {
        launch {
            _cameraState.update { it.copy(focusTapPoint = Pair(x, y)) }
            delay(1400L)
            _cameraState.update { it.copy(focusTapPoint = null) }
        }
    }

    fun onCapturedFileReady(capturedFile: File) {
        viewModelScope.launch {
            _cameraState.update {
                it.copy(
                    isCapturing = true,
                    showCaptureFlash = true,
                    statusBanner = "Natural Pro Pipeline processing..."
                )
            }
            delay(140L)
            _cameraState.update { it.copy(showCaptureFlash = false) }

            val result = repository.processAndStoreCapturedPhoto(
                capturedOriginalFile = capturedFile,
                title = "Lumora ${_cameraState.value.cameraMode} Capture"
            ) { progress ->
                _cameraState.update { it.copy(captureProgress = progress) }
            }

            result.onSuccess { savedEntity ->
                _availableStorageMb.value = repository.storageExporter.getAvailableStorageMb()
                _cameraState.update {
                    it.copy(
                        isCapturing = false,
                        captureProgress = null,
                        statusBanner = "Saved Original + Natural Pro (${savedEntity.width}x${savedEntity.height})"
                    )
                }
                loadPhotoIntoEditor(savedEntity.id, navigateToEditor = false)
            }.onFailure { err ->
                _cameraState.update {
                    it.copy(
                        isCapturing = false,
                        captureProgress = null,
                        statusBanner = "Capture error: ${err.localizedMessage ?: "Failed"}"
                    )
                }
            }
        }
    }

    fun triggerShutterWithTimer(executeCapture: suspend () -> File) {
        if (_cameraState.value.isCapturing) return
        viewModelScope.launch {
            val timerSec = cameraSettings.value.timerSeconds
            if (timerSec > 0) {
                for (sec in timerSec downTo 1) {
                    _cameraState.update { it.copy(countdownSecondsRemaining = sec) }
                    delay(1000L)
                }
                _cameraState.update { it.copy(countdownSecondsRemaining = 0) }
            }
            _cameraState.update { it.copy(isCapturing = true) }
            val capturedFile = executeCapture()
            onCapturedFileReady(capturedFile)
        }
    }

    // --- Photo Editor & Before/After Engine ---
    fun loadPhotoIntoEditor(photoId: Long, navigateToEditor: Boolean = true) {
        activeEditorJob?.cancel()
        activeEditorJob = viewModelScope.launch {
            val entity = repository.getPhotoById(photoId) ?: return@launch
            if (navigateToEditor) {
                _currentDestination.value = LumoraDestination.EDITOR
            }
            _editorState.update {
                it.copy(
                    photoEntity = entity,
                    isProcessing = true,
                    statusMessage = null,
                    errorMessage = null
                )
            }

            val origDecoded = repository.imageDecoder.decodeWithProfile(entity.originalUri, maxDimension = 1600)
            if (origDecoded == null) {
                _editorState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = "Unable to decode original photograph."
                    )
                }
                return@launch
            }
            val (origBitmap, _) = origDecoded
            val localAnalysis = repository.localSceneAnalyzer.analyzeBitmapLocally(origBitmap)

            val historyList = repository.daoOrHistory(photoId)
            val latestHistory = historyList.firstOrNull()
            val startParams = latestHistory?.let {
                EnhancementParameters.fromJsonString(it.enhancementParameters)
            } ?: localAnalysis.recommendedParameters
            val startProfile = latestHistory?.profileName ?: "Natural Pro (${localAnalysis.detectedScene.displayName})"
            val startIntensity = entity.appliedIntensity

            val enhancementResult = repository.enhancementEngine.enhanceBitmap(
                source = origBitmap,
                parameters = startParams,
                intensity = startIntensity,
                faceRegions = localAnalysis.faceRegions
            )

            _editorState.update {
                it.copy(
                    photoEntity = entity,
                    originalBitmap = origBitmap,
                    enhancedBitmap = enhancementResult.enhancedBitmap,
                    activeProfileName = startProfile,
                    activeParameters = startParams,
                    intensity = startIntensity,
                    detectedFaces = localAnalysis.faceRegions,
                    detectedSkinPercent = (enhancementResult.detectedSkinPixelRatio * 100).toInt(),
                    processingTimeMs = enhancementResult.processingTimeMs,
                    undoStack = emptyList(),
                    redoStack = emptyList(),
                    persistedHistory = historyList,
                    isProcessing = false,
                    pipelineProgress = null
                )
            }

            // Also keep AI Studio target synced with the active photo
            _studioTargetBitmap.value = origBitmap
            _studioEnhancedPreview.value = enhancementResult.enhancedBitmap
            _studioSceneState.value = StudioSceneUiState.Success(
                sourceLabel = "On-Device Local Analyzer",
                parameters = startParams,
                localReport = localAnalysis
            )
        }
    }

    private suspend fun LumoraRepository.daoOrHistory(photoId: Long) =
        LumoraDatabase.getInstance(appContext).lumoraDao().getEditHistoryForPhoto(photoId)

    fun updateSplitSlider(fraction: Float) {
        _editorState.update { it.copy(splitSliderFraction = fraction.coerceIn(0.02f, 0.98f)) }
    }

    fun setHoldOriginalOnly(holding: Boolean) {
        _editorState.update { it.copy(showOriginalHold = holding) }
    }

    fun updateEditorIntensity(newIntensity: Int, commitToUndoStack: Boolean = true) {
        val current = _editorState.value
        val orig = current.originalBitmap ?: return
        val clamped = newIntensity.coerceIn(0, 100)
        if (clamped == current.intensity && current.enhancedBitmap != null) return

        val previousSnapshot = EditorSnapshot(
            profileName = current.activeProfileName,
            parameters = current.activeParameters,
            intensity = current.intensity
        )

        activeEditorJob?.cancel()
        activeEditorJob = viewModelScope.launch {
            _editorState.update {
                it.copy(
                    intensity = clamped,
                    isProcessing = true,
                    undoStack = if (commitToUndoStack) (it.undoStack + previousSnapshot).takeLast(15) else it.undoStack,
                    redoStack = if (commitToUndoStack) emptyList() else it.redoStack
                )
            }

            val result = repository.enhancementEngine.enhanceBitmap(
                source = orig,
                parameters = current.activeParameters,
                intensity = clamped,
                faceRegions = current.detectedFaces
            )

            _editorState.update {
                it.copy(
                    enhancedBitmap = result.enhancedBitmap,
                    processingTimeMs = result.processingTimeMs,
                    detectedSkinPercent = (result.detectedSkinPixelRatio * 100).toInt(),
                    isProcessing = false
                )
            }
        }
    }

    fun applyEditorProfilePreset(profileName: String, parameters: EnhancementParameters, targetIntensity: Int = 85) {
        val current = _editorState.value
        val orig = current.originalBitmap ?: return
        val prevSnapshot = EditorSnapshot(
            profileName = current.activeProfileName,
            parameters = current.activeParameters,
            intensity = current.intensity
        )

        activeEditorJob?.cancel()
        activeEditorJob = viewModelScope.launch {
            _editorState.update {
                it.copy(
                    activeProfileName = profileName,
                    activeParameters = parameters,
                    intensity = targetIntensity,
                    isProcessing = true,
                    undoStack = (it.undoStack + prevSnapshot).takeLast(15),
                    redoStack = emptyList(),
                    statusMessage = null
                )
            }

            val result = repository.enhancementEngine.enhanceBitmap(
                source = orig,
                parameters = parameters,
                intensity = targetIntensity,
                faceRegions = current.detectedFaces
            )

            _editorState.update {
                it.copy(
                    enhancedBitmap = result.enhancedBitmap,
                    processingTimeMs = result.processingTimeMs,
                    detectedSkinPercent = (result.detectedSkinPixelRatio * 100).toInt(),
                    isProcessing = false,
                    statusMessage = "Applied $profileName (${result.processingTimeMs}ms)"
                )
            }
        }
    }

    fun resetEditorToOriginal() {
        val current = _editorState.value
        val orig = current.originalBitmap ?: return
        val prevSnapshot = EditorSnapshot(
            profileName = current.activeProfileName,
            parameters = current.activeParameters,
            intensity = current.intensity
        )
        activeEditorJob?.cancel()
        activeEditorJob = viewModelScope.launch {
            val result = repository.enhancementEngine.enhanceBitmap(
                source = orig,
                parameters = EnhancementParameters.naturalProDefault(),
                intensity = 0,
                faceRegions = current.detectedFaces
            )
            _editorState.update {
                it.copy(
                    activeProfileName = "Original Unedited (0%)",
                    intensity = 0,
                    enhancedBitmap = result.enhancedBitmap,
                    processingTimeMs = result.processingTimeMs,
                    undoStack = (it.undoStack + prevSnapshot).takeLast(15),
                    redoStack = emptyList(),
                    statusMessage = "Restored untouched original photograph."
                )
            }
        }
    }

    fun undoEdit() {
        val current = _editorState.value
        val orig = current.originalBitmap ?: return
        val lastSnapshot = current.undoStack.lastOrNull() ?: return
        val currentSnapshot = EditorSnapshot(
            profileName = current.activeProfileName,
            parameters = current.activeParameters,
            intensity = current.intensity
        )

        activeEditorJob?.cancel()
        activeEditorJob = viewModelScope.launch {
            _editorState.update {
                it.copy(
                    activeProfileName = lastSnapshot.profileName,
                    activeParameters = lastSnapshot.parameters,
                    intensity = lastSnapshot.intensity,
                    undoStack = it.undoStack.dropLast(1),
                    redoStack = it.redoStack + currentSnapshot,
                    isProcessing = true
                )
            }
            val result = repository.enhancementEngine.enhanceBitmap(
                source = orig,
                parameters = lastSnapshot.parameters,
                intensity = lastSnapshot.intensity,
                faceRegions = current.detectedFaces
            )
            _editorState.update {
                it.copy(
                    enhancedBitmap = result.enhancedBitmap,
                    processingTimeMs = result.processingTimeMs,
                    isProcessing = false,
                    statusMessage = "Undid to ${lastSnapshot.profileName} (${lastSnapshot.intensity}%)"
                )
            }
        }
    }

    fun redoEdit() {
        val current = _editorState.value
        val orig = current.originalBitmap ?: return
        val nextSnapshot = current.redoStack.lastOrNull() ?: return
        val currentSnapshot = EditorSnapshot(
            profileName = current.activeProfileName,
            parameters = current.activeParameters,
            intensity = current.intensity
        )

        activeEditorJob?.cancel()
        activeEditorJob = viewModelScope.launch {
            _editorState.update {
                it.copy(
                    activeProfileName = nextSnapshot.profileName,
                    activeParameters = nextSnapshot.parameters,
                    intensity = nextSnapshot.intensity,
                    undoStack = it.undoStack + currentSnapshot,
                    redoStack = it.redoStack.dropLast(1),
                    isProcessing = true
                )
            }
            val result = repository.enhancementEngine.enhanceBitmap(
                source = orig,
                parameters = nextSnapshot.parameters,
                intensity = nextSnapshot.intensity,
                faceRegions = current.detectedFaces
            )
            _editorState.update {
                it.copy(
                    enhancedBitmap = result.enhancedBitmap,
                    processingTimeMs = result.processingTimeMs,
                    isProcessing = false,
                    statusMessage = "Redid to ${nextSnapshot.profileName} (${nextSnapshot.intensity}%)"
                )
            }
        }
    }

    fun saveAndExportEditorPhoto(exportToPublicMediaStore: Boolean) {
        val current = _editorState.value
        val entity = current.photoEntity ?: return
        val enhBitmap = current.enhancedBitmap ?: return

        viewModelScope.launch {
            _editorState.update { it.copy(isProcessing = true, statusMessage = "Exporting full-resolution image...") }
            val saveRes = repository.saveNonDestructiveEdit(
                photoId = entity.id,
                enhancedBitmap = enhBitmap,
                profileName = current.activeProfileName,
                parameters = current.activeParameters,
                intensity = current.intensity,
                exportToPublicGallery = exportToPublicMediaStore
            )
            saveRes.onSuccess { updatedEntity ->
                val historyList = repository.daoOrHistory(entity.id)
                _editorState.update {
                    it.copy(
                        photoEntity = updatedEntity,
                        persistedHistory = historyList,
                        isProcessing = false,
                        statusMessage = if (exportToPublicMediaStore) {
                            "Exported to MediaStore (Pictures/Lumora AI Camera) • Original preserved separately"
                        } else {
                            "Saved non-destructive edit • Original preserved separately"
                        }
                    )
                }
            }.onFailure { err ->
                _editorState.update {
                    it.copy(
                        isProcessing = false,
                        errorMessage = err.localizedMessage ?: "Export failed"
                    )
                }
            }
        }
    }

    fun shareActivePhotograph(context: Context) {
        val entity = _editorState.value.photoEntity ?: return
        try {
            val file = File(entity.enhancedUri)
            if (!file.exists()) return
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_TEXT, "Captured & enhanced with Lumora AI Camera (Natural Pro).")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share Lumora Photograph"))
        } catch (_: Exception) {
        }
    }

    // --- Gallery Operations ---
    fun togglePhotoFavourite(photo: PhotoEntity) {
        viewModelScope.launch {
            repository.toggleFavourite(photo.id, !photo.isFavourite)
        }
    }

    fun deletePhoto(photoId: Long) {
        viewModelScope.launch {
            repository.deletePhotoAndFiles(photoId)
        }
    }

    // --- Hybrid AI Studio Operations ---
    fun importExternalPhotoUriForStudio(uri: Uri) {
        viewModelScope.launch {
            try {
                val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val source = ImageDecoder.createSource(appContext.contentResolver, uri)
                    ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                        decoder.isMutableRequired = true
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Images.Media.getBitmap(appContext.contentResolver, uri)
                }
                if (bitmap != null) {
                    _studioTargetBitmap.value = bitmap
                    runLocalSceneAnalysisInStudio(bitmap)
                }
            } catch (e: Exception) {
                _studioSceneState.value = StudioSceneUiState.Error(
                    e.localizedMessage ?: "Failed to load selected photograph."
                )
            }
        }
    }

    fun runLocalSceneAnalysisInStudio(bitmap: Bitmap? = _studioTargetBitmap.value) {
        val target = bitmap ?: return
        viewModelScope.launch {
            _studioSceneState.value = StudioSceneUiState.AnalyzingLocal
            val localReport = repository.localSceneAnalyzer.analyzeBitmapLocally(target)
            val enh = repository.enhancementEngine.enhanceBitmap(
                source = target,
                parameters = localReport.recommendedParameters,
                intensity = aiSettings.value.enhancementIntensity,
                faceRegions = localReport.faceRegions
            )
            _studioEnhancedPreview.value = enh.enhancedBitmap
            _studioSceneState.value = StudioSceneUiState.Success(
                sourceLabel = "On-Device Local Analyzer (Offline Ready)",
                parameters = localReport.recommendedParameters,
                localReport = localReport
            )
        }
    }

    fun runCloudGeminiSceneAnalysisInStudio() {
        val target = _studioTargetBitmap.value ?: _editorState.value.originalBitmap ?: return
        viewModelScope.launch {
            _studioSceneState.value = StudioSceneUiState.AnalyzingCloudGemini
            val consent = aiSettings.value.cloudAnalysisEnabled
            val result = repository.geminiSceneService.analyzeSceneForEnhancementParameters(
                bitmap = target,
                userCloudConsentGranted = consent
            )
            result.onSuccess { validatedParams ->
                val localReport = repository.localSceneAnalyzer.analyzeBitmapLocally(target)
                val enh = repository.enhancementEngine.enhanceBitmap(
                    source = target,
                    parameters = validatedParams,
                    intensity = aiSettings.value.enhancementIntensity,
                    faceRegions = localReport.faceRegions
                )
                _studioEnhancedPreview.value = enh.enhancedBitmap
                _studioSceneState.value = StudioSceneUiState.Success(
                    sourceLabel = "Cloud Gemini Scene Intelligence (Validated Schema)",
                    parameters = validatedParams,
                    localReport = localReport
                )
                // Also apply to active editor if matching
                if (_editorState.value.originalBitmap != null) {
                    applyEditorProfilePreset(
                        profileName = "Gemini AI (${validatedParams.sceneType.displayName})",
                        parameters = validatedParams,
                        targetIntensity = aiSettings.value.enhancementIntensity
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _studioSceneState.value = StudioSceneUiState.Error(
                    err.localizedMessage ?: "Cloud Gemini analysis failed."
                )
            }
        }
    }

    fun runHighThinkingPhotographicCritique(customQuestion: String) {
        val target = _studioTargetBitmap.value ?: _editorState.value.originalBitmap ?: return
        viewModelScope.launch {
            _studioCritiqueState.value = StudioCritiqueUiState.Thinking
            val consent = aiSettings.value.cloudAnalysisEnabled
            val res = repository.geminiSceneService.streamDeepPhotographicCritique(
                bitmap = target,
                customFocusQuestion = customQuestion,
                userCloudConsentGranted = consent
            ) { partial ->
                _studioCritiqueState.value = StudioCritiqueUiState.Streaming(partial)
            }
            res.onSuccess { full ->
                _studioCritiqueState.value = StudioCritiqueUiState.Success(full)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _studioCritiqueState.value = StudioCritiqueUiState.Error(
                    err.localizedMessage ?: "Photographic critique failed."
                )
            }
        }
    }

    fun generateOrRemixInCreativeLab(
        promptText: String,
        useCurrentPhotoAsReference: Boolean,
        selectedModel: CreativeImageModel,
        selectedSize: CreativeImageSize,
        selectedAspectRatio: CreativeAspectRatio
    ) {
        viewModelScope.launch {
            _creativeLabState.value = CreativeLabUiState.Generating
            val consent = aiSettings.value.cloudAnalysisEnabled
            val refBitmap = if (useCurrentPhotoAsReference) {
                _studioTargetBitmap.value ?: _editorState.value.originalBitmap
            } else null

            val res = repository.geminiSceneService.generateOrEditCreativeImage(
                promptText = promptText,
                referenceBitmap = refBitmap,
                selectedModel = selectedModel,
                selectedSize = selectedSize,
                selectedAspectRatio = selectedAspectRatio,
                userCloudConsentGranted = consent
            )

            res.onSuccess { generatedBmp ->
                _creativeLabState.value = CreativeLabUiState.Success(
                    bitmap = generatedBmp,
                    promptUsed = promptText
                )
            }.onFailure { err ->
                if (err is CancellationException) throw err
                _creativeLabState.value = CreativeLabUiState.Error(
                    err.localizedMessage ?: "Creative AI Lab image generation failed."
                )
            }
        }
    }

    fun saveCreativeLabResultToGallery() {
        val state = _creativeLabState.value as? CreativeLabUiState.Success ?: return
        viewModelScope.launch {
            repository.saveCreativeLabImageToGallery(state.bitmap, state.promptUsed)
        }
    }

    // --- Settings Updates ---
    fun updateCameraSetting(transform: (CameraSettingsEntity) -> CameraSettingsEntity) {
        viewModelScope.launch {
            val current = repository.getCameraSettings()
            repository.saveCameraSettings(transform(current))
        }
    }

    fun updateAISetting(transform: (AISettingsEntity) -> AISettingsEntity) {
        viewModelScope.launch {
            val current = repository.getAISettings()
            repository.saveAISettings(transform(current))
        }
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val repo = LumoraRepository.getInstance(appContext)
                LumoraViewModel(appContext, repo)
            }
        }
    }
}
