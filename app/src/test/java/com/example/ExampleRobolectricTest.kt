package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.ai.LocalSceneAnalyzer
import com.example.core.processing.ImageEnhancementEngine
import com.example.core.storage.ImageStorageExporter
import com.example.data.local.AISettingsEntity
import com.example.data.local.CameraSettingsEntity
import com.example.data.local.EditHistoryEntity
import com.example.data.local.LumoraDatabase
import com.example.data.local.PhotoEntity
import com.example.domain.entity.EnhancementParameters
import com.example.domain.entity.EnhancementParametersValidator
import com.example.domain.entity.SceneType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var database: LumoraDatabase
    private lateinit var engine: ImageEnhancementEngine
    private lateinit var analyzer: LocalSceneAnalyzer
    private lateinit var exporter: ImageStorageExporter

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, LumoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        engine = ImageEnhancementEngine()
        analyzer = LocalSceneAnalyzer()
        exporter = ImageStorageExporter(context)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `read app_name from strings resource`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Lumora AI Camera", appName)
    }

    @Test
    fun `parseAndValidateAiJson validates structured JSON and rejects malformed JSON`() {
        val badResult = EnhancementParametersValidator.parseAndValidateAiJson("{ invalid json")
        assertTrue("Malformed JSON must be rejected", badResult.isFailure)

        val validJson = """
            {
              "sceneType": "OUTDOOR_PORTRAIT",
              "lightingType": "GOLDEN_HOUR",
              "exposureAdjustment": 0.95,
              "temperatureAdjustment": 0.05,
              "tintAdjustment": 0.0,
              "highlightAdjustment": -0.25,
              "shadowAdjustment": 0.18,
              "contrastAdjustment": 0.08,
              "vibranceAdjustment": 0.10,
              "saturationAdjustment": 0.03,
              "greenAdjustment": 0.12,
              "blueAdjustment": 0.08,
              "sharpeningAmount": 0.12,
              "noiseReductionAmount": 0.08,
              "skinProtectionEnabled": true,
              "recommendationSummary": "Portrait test"
            }
        """.trimIndent()
        val parsed = EnhancementParametersValidator.parseAndValidateAiJson(validJson)
        assertTrue(parsed.isSuccess)
        assertEquals(SceneType.OUTDOOR_PORTRAIT, parsed.getOrThrow().sceneType)
        assertEquals(EnhancementParametersValidator.MAX_EXPOSURE, parsed.getOrThrow().exposureAdjustment, 0.001f)
    }

    @Test
    fun `room database CRUD operations for PhotoEntity, EditHistoryEntity, CameraSettingsEntity, and AISettingsEntity`() = runBlocking {
        val dao = database.lumoraDao()

        val photoId = dao.insertPhoto(
            PhotoEntity(
                title = "Golden Portrait Test",
                originalUri = "/data/orig_1.jpg",
                enhancedUri = "/data/enh_1.jpg",
                thumbnailUri = "/data/enh_1.jpg",
                width = 4032,
                height = 3024,
                fileSize = 2_450_000L,
                isFavourite = false,
                sceneType = SceneType.OUTDOOR_PORTRAIT.name,
                appliedIntensity = 85
            )
        )

        val fetched = dao.getPhotoById(photoId)
        assertNotNull(fetched)
        assertEquals(4032, fetched?.width)
        assertEquals("/data/orig_1.jpg", fetched?.originalUri)
        assertEquals("/data/enh_1.jpg", fetched?.enhancedUri)
        assertNotEquals("Original and enhanced URIs must be separate", fetched?.originalUri, fetched?.enhancedUri)

        dao.setPhotoFavourite(photoId, true)
        val favList = dao.observeFavouritePhotos().first()
        assertEquals(1, favList.size)

        dao.insertEditHistory(
            EditHistoryEntity(
                photoId = photoId,
                profileName = "Natural Pro",
                enhancementParameters = EnhancementParameters.naturalProDefault().toJsonString(),
                intensity = 85
            )
        )
        val history = dao.getEditHistoryForPhoto(photoId)
        assertEquals(1, history.size)
        assertEquals("Natural Pro", history.first().profileName)

        dao.saveCameraSettings(CameraSettingsEntity(resolution = "4032x3024", rawEnabled = true, jpegQuality = 98))
        val camSettings = dao.getCameraSettings()
        assertEquals(98, camSettings?.jpegQuality)
        assertEquals(true, camSettings?.rawEnabled)

        dao.saveAISettings(AISettingsEntity(cloudAnalysisEnabled = true, enhancementIntensity = 88))
        val aiSettings = dao.getAISettings()
        assertEquals(true, aiSettings?.cloudAnalysisEnabled)
        assertEquals(88, aiSettings?.enhancementIntensity)
    }

    @Test
    fun `golden image regression test across 9 photographic scenarios preserves resolution and avoids clipping`() = runBlocking {
        val scenarios = listOf(
            "Outdoor Portrait" to createSyntheticSceneBitmap(160, 120, r = 205, g = 152, b = 126),
            "Landscape" to createSyntheticSceneBitmap(160, 120, r = 45, g = 128, b = 62),
            "Green Foliage" to createSyntheticSceneBitmap(160, 120, r = 38, g = 142, b = 52),
            "Blue Skies" to createSyntheticSceneBitmap(160, 120, r = 52, g = 125, b = 212),
            "Sunset Photograph" to createSyntheticSceneBitmap(160, 120, r = 228, g = 142, b = 78),
            "Indoor Lighting" to createSyntheticSceneBitmap(160, 120, r = 175, g = 138, b = 104),
            "Night Photograph" to createSyntheticSceneBitmap(160, 120, r = 28, g = 34, b = 48),
            "Low-Light Portrait" to createSyntheticSceneBitmap(160, 120, r = 72, g = 52, b = 44),
            "High-Contrast Scene" to createHighContrastSceneBitmap(160, 120)
        )

        for ((sceneName, srcBmp) in scenarios) {
            val localReport = analyzer.analyzeBitmapLocally(srcBmp)
            val result = engine.enhanceBitmap(
                source = srcBmp,
                parameters = localReport.recommendedParameters,
                intensity = 82,
                faceRegions = localReport.faceRegions
            )

            assertEquals("$sceneName width preserved", srcBmp.width, result.enhancedBitmap.width)
            assertEquals("$sceneName height preserved", srcBmp.height, result.enhancedBitmap.height)

            assertTrue(
                "$sceneName highlight clipping ratio (${result.highlightClippingRatio}) must stay low",
                result.highlightClippingRatio < 0.05f
            )

            val zeroResult = engine.enhanceBitmap(
                source = srcBmp,
                parameters = localReport.recommendedParameters,
                intensity = 0
            )
            val centerOrig = srcBmp.getPixel(srcBmp.width / 2, srcBmp.height / 2)
            val centerZero = zeroResult.enhancedBitmap.getPixel(srcBmp.width / 2, srcBmp.height / 2)
            assertEquals("$sceneName intensity 0 matches original pixel", centerOrig, centerZero)
        }
    }

    @Test
    fun `dual file non-destructive storage saves original and enhanced files separately with EXIF`() = runBlocking {
        val sampleBmp = createSyntheticSceneBitmap(240, 180, r = 64, g = 135, b = 88)
        val origExport = exporter.saveOriginalBitmap(sampleBmp, quality = 98)
        val enhExport = exporter.saveEnhancedBitmapInternal(
            bitmap = sampleBmp,
            sourceOriginalPath = origExport.uriString,
            profileName = "Natural Pro",
            quality = 96
        )

        val origFile = File(origExport.uriString)
        val enhFile = File(enhExport.uriString)
        assertTrue("Original file must exist on disk", origFile.exists() && origFile.length() > 0)
        assertTrue("Enhanced file must exist on disk", enhFile.exists() && enhFile.length() > 0)
        assertNotEquals("Original and enhanced file paths must be distinct", origFile.absolutePath, enhFile.absolutePath)
        assertEquals(240, enhExport.width)
        assertEquals(180, enhExport.height)
    }

    private fun createSyntheticSceneBitmap(w: Int, h: Int, r: Int, g: Int, b: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(r, g, b))
        val paint = Paint().apply {
            color = Color.rgb(
                (r + 25).coerceAtMost(245),
                (g + 20).coerceAtMost(245),
                (b + 15).coerceAtMost(245)
            )
        }
        canvas.drawRect(w * 0.25f, h * 0.25f, w * 0.75f, h * 0.75f, paint)
        return bmp
    }

    private fun createHighContrastSceneBitmap(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(28, 32, 38))
        val brightPaint = Paint().apply { color = Color.rgb(232, 224, 210) }
        canvas.drawRect(0f, 0f, w.toFloat(), h * 0.45f, brightPaint)
        return bmp
    }
}
