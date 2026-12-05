package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import com.example.R
import com.example.core.ai.GeminiSceneService
import com.example.core.ai.LocalSceneAnalysisReport
import com.example.core.ai.LocalSceneAnalyzer
import com.example.core.camera.CameraCapabilitiesRepository
import com.example.core.camera.CameraHardwareProfile
import com.example.core.processing.EnhancementResult
import com.example.core.processing.ImageEnhancementEngine
import com.example.core.processing.LumoraImageDecoder
import com.example.core.processing.PipelineProgress
import com.example.core.storage.ExportResult
import com.example.core.storage.ImageStorageExporter
import com.example.data.local.AISettingsEntity
import com.example.data.local.CameraSettingsEntity
import com.example.data.local.EditHistoryEntity
import com.example.data.local.LumoraDao
import com.example.data.local.LumoraDatabase
import com.example.data.local.PhotoEntity
import com.example.domain.entity.EnhancementParameters
import com.example.domain.entity.SceneType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Central Repository coordinating Room persistence, Dual-File Original/Enhanced storage,
 * the 17-stage Natural Pro Engine, Local Scene Analysis, and Firebase AI Logic Gemini Scene Service.
 */
class LumoraRepository(
    private val context: Context,
    private val dao: LumoraDao,
    val imageDecoder: LumoraImageDecoder,
    val enhancementEngine: ImageEnhancementEngine,
    val storageExporter: ImageStorageExporter,
    val localSceneAnalyzer: LocalSceneAnalyzer,
    val geminiSceneService: GeminiSceneService,
    val cameraCapabilitiesRepository: CameraCapabilitiesRepository
) {

    val allPhotosFlow: Flow<List<PhotoEntity>> = dao.observeAllPhotos()
    val favouritePhotosFlow: Flow<List<PhotoEntity>> = dao.observeFavouritePhotos()

    val cameraSettingsFlow: Flow<CameraSettingsEntity> = dao.observeCameraSettings().map {
        it ?: CameraSettingsEntity()
    }

    val aiSettingsFlow: Flow<AISettingsEntity> = dao.observeAISettings().map {
        it ?: AISettingsEntity()
    }

    fun observePhotoById(photoId: Long): Flow<PhotoEntity?> = dao.observePhotoById(photoId)

    fun observeEditHistory(photoId: Long): Flow<List<EditHistoryEntity>> =
        dao.observeEditHistoryForPhoto(photoId)

    suspend fun getPhotoById(photoId: Long): PhotoEntity? = dao.getPhotoById(photoId)

    suspend fun getCameraSettings(): CameraSettingsEntity =
        dao.getCameraSettings() ?: CameraSettingsEntity().also { dao.saveCameraSettings(it) }

    suspend fun saveCameraSettings(settings: CameraSettingsEntity) =
        dao.saveCameraSettings(settings)

    suspend fun getAISettings(): AISettingsEntity =
        dao.getAISettings() ?: AISettingsEntity().also { dao.saveAISettings(it) }

    suspend fun saveAISettings(settings: AISettingsEntity) =
        dao.saveAISettings(settings)

    fun queryHardwareCapabilities(): List<CameraHardwareProfile> =
        cameraCapabilitiesRepository.queryDeviceCameraCapabilities()

    suspend fun toggleFavourite(photoId: Long, isFav: Boolean) {
        dao.setPhotoFavourite(photoId, isFav)
    }

    suspend fun deletePhotoAndFiles(photoId: Long) = withContext(Dispatchers.IO) {
        val entity = dao.getPhotoById(photoId)
        if (entity != null && !entity.isSample) {
            listOf(entity.originalUri, entity.enhancedUri).distinct().forEach { path ->
                if (path.startsWith("/")) {
                    runCatching { File(path).delete() }
                }
            }
        }
        dao.deleteEditHistoryForPhoto(photoId)
        dao.deletePhotoById(photoId)
    }

    /**
     * Seeds the 4 curated flagship reference photographs on first launch so users can immediately
     * test the Natural Pro engine, Before/After comparison slider, and AI Studio on any device or emulator.
     */
    suspend fun ensureSeededSamplePhotos() = withContext(Dispatchers.IO) {
        if (dao.getPhotoCount() > 0) return@withContext

        data class SampleSeed(
            val title: String,
            val resId: Int,
            val scene: SceneType,
            val preset: EnhancementParameters,
            val iso: String,
            val shutter: String,
            val aperture: String
        )

        val seeds = listOf(
            SampleSeed(
                title = "Golden Hour Meadow Portrait",
                resId = R.drawable.img_sample_golden_portrait_1796456883117,
                scene = SceneType.OUTDOOR_PORTRAIT,
                preset = EnhancementParameters.portraitSkinSafePreset(),
                iso = "ISO 50",
                shutter = "1/640s",
                aperture = "f/1.78"
            ),
            SampleSeed(
                title = "Alpine Emerald Lake & Peaks",
                resId = R.drawable.img_sample_alpine_landscape_1796456883766,
                scene = SceneType.LANDSCAPE,
                preset = EnhancementParameters.deepFoliageLandscapePreset(),
                iso = "ISO 64",
                shutter = "1/1200s",
                aperture = "f/2.2"
            ),
            SampleSeed(
                title = "Sandstone Pavilion at Sunset",
                resId = R.drawable.img_sample_sunset_arch_1796456885208,
                scene = SceneType.SUNSET,
                preset = EnhancementParameters.goldenHourPreset(),
                iso = "ISO 100",
                shutter = "1/320s",
                aperture = "f/1.78"
            ),
            SampleSeed(
                title = "Rainy Evening Cobblestone Street",
                resId = R.drawable.img_sample_night_street_1796456884821,
                scene = SceneType.NIGHT_PHOTOGRAPHY,
                preset = EnhancementParameters.lowLightNightPreset(),
                iso = "ISO 640",
                shutter = "1/45s",
                aperture = "f/1.78"
            )
        )

        val now = System.currentTimeMillis()
        seeds.forEachIndexed { index, seed ->
            val resUri = "drawable://${seed.resId}"
            val decoded = imageDecoder.decodeWithProfile(resUri, maxDimension = 1400)
            if (decoded != null) {
                val (origBmp, _) = decoded
                val origSaved = storageExporter.saveOriginalBitmap(origBmp, quality = 98)
                val enhancedResult = enhancementEngine.enhanceBitmap(
                    source = origBmp,
                    parameters = seed.preset,
                    intensity = 82
                )
                val enhSaved = storageExporter.saveEnhancedBitmapInternal(
                    bitmap = enhancedResult.enhancedBitmap,
                    sourceOriginalPath = origSaved.uriString,
                    profileName = "Natural Pro (${seed.scene.displayName})",
                    quality = 96
                )

                val photoId = dao.insertPhoto(
                    PhotoEntity(
                        title = seed.title,
                        originalUri = origSaved.uriString,
                        enhancedUri = enhSaved.uriString,
                        thumbnailUri = enhSaved.uriString,
                        createdAt = now - (index * 3_600_000L),
                        width = origSaved.width,
                        height = origSaved.height,
                        fileSize = enhSaved.fileSize,
                        mimeType = "image/jpeg",
                        isFavourite = index < 2,
                        sceneType = seed.scene.name,
                        appliedIntensity = 82,
                        isoInfo = seed.iso,
                        shutterInfo = seed.shutter,
                        apertureInfo = seed.aperture,
                        isSample = true
                    )
                )

                dao.insertEditHistory(
                    EditHistoryEntity(
                        photoId = photoId,
                        profileName = "Natural Pro (${seed.scene.displayName})",
                        enhancementParameters = seed.preset.toJsonString(),
                        intensity = 82,
                        createdAt = now - (index * 3_600_000L)
                    )
                )

                if (!origBmp.isRecycled) origBmp.recycle()
                if (!enhancedResult.enhancedBitmap.isRecycled) enhancedResult.enhancedBitmap.recycle()
            }
        }
    }

    /**
     * Full Post-Capture Pipeline:
     * 1. Decodes original capture with EXIF orientation correction.
     * 2. Preserves the untouched original file.
     * 3. Runs fast on-device LocalSceneAnalyzer (luminance, foliage/sky, facial skin regions).
     * 4. Runs deterministic 17-stage Natural Pro enhancement if autoEnhancementEnabled is true.
     * 5. Saves separate enhanced file and records PhotoEntity + EditHistoryEntity in Room.
     */
    suspend fun processAndStoreCapturedPhoto(
        capturedOriginalFile: File,
        title: String = "Lumora Pro Capture",
        onProgress: ((PipelineProgress) -> Unit)? = null
    ): Result<PhotoEntity> = withContext(Dispatchers.IO) {
        try {
            val aiSettings = getAISettings()
            val camSettings = getCameraSettings()

            val decoded = imageDecoder.decodeWithProfile(capturedOriginalFile.absolutePath, maxDimension = 2560)
                ?: return@withContext Result.failure(IllegalStateException("Unable to decode captured photograph."))

            val (originalBitmap, profile) = decoded

            // Ensure oriented original is saved cleanly
            val savedOrig = storageExporter.saveOriginalBitmap(originalBitmap, quality = 100)

            val localReport: LocalSceneAnalysisReport = if (aiSettings.localAnalysisEnabled) {
                localSceneAnalyzer.analyzeBitmapLocally(originalBitmap)
            } else {
                LocalSceneAnalysisReport(
                    detectedScene = SceneType.GENERAL,
                    detectedLighting = com.example.domain.entity.LightingType.NEUTRAL,
                    meanLuminance = 0.5f,
                    dynamicRangeSpread = 0.3f,
                    foliageRatio = 0f,
                    skyRatio = 0f,
                    skinPixelRatio = 0f,
                    warmRatio = 0f,
                    faceRegions = emptyList(),
                    recommendedParameters = EnhancementParameters.naturalProDefault()
                )
            }

            val targetIntensity = if (aiSettings.autoEnhancementEnabled) {
                aiSettings.enhancementIntensity.coerceIn(0, 100)
            } else {
                0
            }

            val enhancementResult: EnhancementResult = enhancementEngine.enhanceBitmap(
                source = originalBitmap,
                parameters = localReport.recommendedParameters,
                intensity = targetIntensity,
                faceRegions = localReport.faceRegions,
                onProgress = onProgress
            )

            val savedEnhanced: ExportResult = storageExporter.saveEnhancedBitmapInternal(
                bitmap = enhancementResult.enhancedBitmap,
                sourceOriginalPath = savedOrig.uriString,
                profileName = "Natural Pro (${localReport.detectedScene.displayName})",
                quality = camSettings.jpegQuality
            )

            val entity = PhotoEntity(
                title = title,
                originalUri = savedOrig.uriString,
                enhancedUri = savedEnhanced.uriString,
                thumbnailUri = savedEnhanced.uriString,
                createdAt = System.currentTimeMillis(),
                width = savedEnhanced.width,
                height = savedEnhanced.height,
                fileSize = savedEnhanced.fileSize,
                mimeType = "image/jpeg",
                isFavourite = false,
                sceneType = localReport.detectedScene.name,
                appliedIntensity = targetIntensity,
                isoInfo = profile.isoSpeed,
                shutterInfo = profile.exposureTime,
                apertureInfo = profile.fNumber,
                isSample = false
            )

            val photoId = dao.insertPhoto(entity)
            dao.insertEditHistory(
                EditHistoryEntity(
                    photoId = photoId,
                    profileName = if (targetIntensity > 0) {
                        "Natural Pro (${localReport.detectedScene.displayName})"
                    } else {
                        "Original Unedited"
                    },
                    enhancementParameters = localReport.recommendedParameters.toJsonString(),
                    intensity = targetIntensity
                )
            )

            Result.success(entity.copy(id = photoId))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Saves an updated non-destructive edit for an existing photo, keeping originalUri untouched
     * while writing a new enhancedUri and appending an EditHistoryEntity record.
     */
    suspend fun saveNonDestructiveEdit(
        photoId: Long,
        enhancedBitmap: Bitmap,
        profileName: String,
        parameters: EnhancementParameters,
        intensity: Int,
        exportToPublicGallery: Boolean
    ): Result<PhotoEntity> = withContext(Dispatchers.IO) {
        try {
            val existing = dao.getPhotoById(photoId)
                ?: return@withContext Result.failure(IllegalArgumentException("Photo not found"))
            val camSettings = getCameraSettings()

            val exportResult = if (exportToPublicGallery) {
                storageExporter.exportToPublicMediaStore(
                    bitmap = enhancedBitmap,
                    displayNamePrefix = "LUMORA_NATPRO",
                    jpegQuality = camSettings.jpegQuality,
                    profileName = profileName
                ).getOrThrow()
            } else {
                storageExporter.saveEnhancedBitmapInternal(
                    bitmap = enhancedBitmap,
                    sourceOriginalPath = existing.originalUri,
                    profileName = profileName,
                    quality = camSettings.jpegQuality
                )
            }

            val updated = existing.copy(
                enhancedUri = exportResult.uriString,
                thumbnailUri = exportResult.uriString,
                fileSize = exportResult.fileSize,
                sceneType = parameters.sceneType.name,
                appliedIntensity = intensity.coerceIn(0, 100)
            )
            dao.updatePhoto(updated)

            dao.insertEditHistory(
                EditHistoryEntity(
                    photoId = photoId,
                    profileName = profileName,
                    enhancementParameters = parameters.toJsonString(),
                    intensity = intensity.coerceIn(0, 100)
                )
            )

            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Saves a newly generated or remixed Creative AI Lab image into the Lumora Gallery
     * clearly badged as a Creative AI Lab synthesis.
     */
    suspend fun saveCreativeLabImageToGallery(
        bitmap: Bitmap,
        promptTitle: String
    ): Result<PhotoEntity> = withContext(Dispatchers.IO) {
        try {
            val savedOrig = storageExporter.saveOriginalBitmap(bitmap, quality = 98)
            val exported = storageExporter.exportToPublicMediaStore(
                bitmap = bitmap,
                displayNamePrefix = "LUMORA_AILAB",
                jpegQuality = 96,
                profileName = "Creative AI Lab"
            ).getOrDefault(savedOrig)

            val entity = PhotoEntity(
                title = "AI Lab: ${promptTitle.take(36)}",
                originalUri = savedOrig.uriString,
                enhancedUri = exported.uriString,
                thumbnailUri = exported.uriString,
                createdAt = System.currentTimeMillis(),
                width = bitmap.width,
                height = bitmap.height,
                fileSize = exported.fileSize,
                mimeType = "image/jpeg",
                isFavourite = true,
                sceneType = "CREATIVE_AI_LAB",
                appliedIntensity = 100,
                isoInfo = "AI Synth",
                shutterInfo = "Gemini Pro",
                apertureInfo = "Virtual",
                isSample = false
            )
            val id = dao.insertPhoto(entity)
            Result.success(entity.copy(id = id))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: LumoraRepository? = null

        fun getInstance(context: Context): LumoraRepository {
            return INSTANCE ?: synchronized(this) {
                val appContext = context.applicationContext
                val db = LumoraDatabase.getInstance(appContext)
                LumoraRepository(
                    context = appContext,
                    dao = db.lumoraDao(),
                    imageDecoder = LumoraImageDecoder(appContext),
                    enhancementEngine = ImageEnhancementEngine(),
                    storageExporter = ImageStorageExporter(appContext),
                    localSceneAnalyzer = LocalSceneAnalyzer(),
                    geminiSceneService = GeminiSceneService(),
                    cameraCapabilitiesRepository = CameraCapabilitiesRepository(appContext)
                ).also { INSTANCE = it }
            }
        }
    }
}
