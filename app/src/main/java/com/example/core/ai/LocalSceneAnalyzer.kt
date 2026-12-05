package com.example.core.ai

import android.graphics.Bitmap
import android.media.FaceDetector
import com.example.core.processing.SkinProtectionProcessor
import com.example.core.processing.classNormalizedFaceRegion
import com.example.domain.entity.EnhancementParameters
import com.example.domain.entity.EnhancementParametersValidator
import com.example.domain.entity.LightingType
import com.example.domain.entity.SceneType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

data class LocalSceneAnalysisReport(
    val detectedScene: SceneType,
    val detectedLighting: LightingType,
    val meanLuminance: Float,
    val dynamicRangeSpread: Float,
    val foliageRatio: Float,
    val skyRatio: Float,
    val skinPixelRatio: Float,
    val warmRatio: Float,
    val faceRegions: List<classNormalizedFaceRegion>,
    val recommendedParameters: EnhancementParameters
)

/**
 * On-device local photography analyzer.
 * Works 100% offline using Android FaceDetector and chromaticity/luminance histogram clustering
 * to classify scenes, locate facial skin regions, and generate safe EnhancementParameters.
 */
class LocalSceneAnalyzer {

    suspend fun analyzeBitmapLocally(source: Bitmap): LocalSceneAnalysisReport = withContext(Dispatchers.Default) {
        val faceRegions = detectFacesSafely(source)

        val stepX = max(1, source.width / 64)
        val stepY = max(1, source.height / 64)

        var totalSamples = 0
        var lumaSum = 0f
        var darkCount = 0
        var brightCount = 0
        var foliageCount = 0
        var skyCount = 0
        var skinCount = 0
        var warmGoldenCount = 0

        for (y in 0 until source.height step stepY) {
            val normY = y.toFloat() / source.height.toFloat()
            for (x in 0 until source.width step stepX) {
                val normX = x.toFloat() / source.width.toFloat()
                val pixel = source.getPixel(x, y)
                val r = ((pixel shr 16) and 0xFF) / 255.0f
                val g = ((pixel shr 8) and 0xFF) / 255.0f
                val b = (pixel and 0xFF) / 255.0f

                val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                lumaSum += luma
                totalSamples++

                if (luma < 0.22f) darkCount++
                if (luma > 0.78f) brightCount++

                val skinScore = SkinProtectionProcessor.computeSkinMask(r, g, b, normX, normY, faceRegions)
                if (skinScore > 0.38f) skinCount++

                if (g > r * 1.06f && g > b * 1.12f && luma in 0.10f..0.82f) {
                    foliageCount++
                }
                if (b > r * 1.15f && b > g * 1.04f && normY < 0.55f && luma > 0.28f) {
                    skyCount++
                }
                if (r > g * 1.12f && g > b * 1.12f && luma > 0.35f) {
                    warmGoldenCount++
                }
            }
        }

        val denom = totalSamples.coerceAtLeast(1).toFloat()
        val meanLuma = lumaSum / denom
        val darkRatio = darkCount / denom
        val brightRatio = brightCount / denom
        val dynamicSpread = (darkRatio + brightRatio).coerceIn(0f, 1f)
        val foliageRatio = foliageCount / denom
        val skyRatio = skyCount / denom
        val skinRatio = skinCount / denom
        val warmRatio = warmGoldenCount / denom

        // Determine SceneType
        val sceneType = when {
            meanLuma < 0.26f || darkRatio > 0.52f -> SceneType.NIGHT_PHOTOGRAPHY
            faceRegions.isNotEmpty() || skinRatio > 0.14f -> {
                if (foliageRatio > 0.12f || skyRatio > 0.10f) SceneType.OUTDOOR_PORTRAIT else SceneType.INDOOR_PORTRAIT
            }
            foliageRatio > 0.18f || (foliageRatio > 0.10f && skyRatio > 0.12f) -> SceneType.LANDSCAPE
            warmRatio > 0.24f && brightRatio > 0.12f -> SceneType.SUNSET
            dynamicSpread > 0.42f -> SceneType.ARCHITECTURE
            else -> SceneType.GENERAL
        }

        // Determine LightingType
        val lightingType = when {
            meanLuma < 0.28f -> LightingType.LOW_LIGHT
            warmRatio > 0.20f -> LightingType.GOLDEN_HOUR
            darkRatio > 0.22f && brightRatio > 0.18f -> LightingType.HIGH_CONTRAST
            skyRatio > 0.15f && meanLuma > 0.48f -> LightingType.DAYLIGHT_CLEAR
            else -> LightingType.NEUTRAL
        }

        val basePreset = when (sceneType) {
            SceneType.OUTDOOR_PORTRAIT, SceneType.INDOOR_PORTRAIT -> EnhancementParameters.portraitSkinSafePreset()
            SceneType.LANDSCAPE -> EnhancementParameters.deepFoliageLandscapePreset()
            SceneType.SUNSET -> EnhancementParameters.goldenHourPreset()
            SceneType.NIGHT_PHOTOGRAPHY, SceneType.LOW_LIGHT_SCENE -> EnhancementParameters.lowLightNightPreset()
            else -> EnhancementParameters.naturalProDefault()
        }

        // Adapt exposure, shadows, and highlights based on actual image histogram
        val adaptiveExposure = when {
            meanLuma < 0.30f -> 0.14f
            meanLuma < 0.42f -> 0.07f
            meanLuma > 0.68f -> -0.05f
            else -> basePreset.exposureAdjustment
        }

        val adaptiveHighlight = if (brightRatio > 0.15f) -0.32f else basePreset.highlightAdjustment
        val adaptiveShadow = if (darkRatio > 0.25f) 0.24f else basePreset.shadowAdjustment

        val tailored = EnhancementParametersValidator.validateAndClamp(
            basePreset.copy(
                sceneType = sceneType,
                lightingType = lightingType,
                exposureAdjustment = adaptiveExposure,
                highlightAdjustment = adaptiveHighlight,
                shadowAdjustment = adaptiveShadow,
                skinProtectionEnabled = true,
                recommendationSummary = "On-device analysis: ${sceneType.displayName} (${lightingType.displayName}). " +
                    "Mean luma ${(meanLuma * 100).toInt()}%, skin mask ${(skinRatio * 100).toInt()}%, foliage ${(foliageRatio * 100).toInt()}%."
            )
        )

        LocalSceneAnalysisReport(
            detectedScene = sceneType,
            detectedLighting = lightingType,
            meanLuminance = meanLuma,
            dynamicRangeSpread = dynamicSpread,
            foliageRatio = foliageRatio,
            skyRatio = skyRatio,
            skinPixelRatio = skinRatio,
            warmRatio = warmRatio,
            faceRegions = faceRegions,
            recommendedParameters = tailored
        )
    }

    /**
     * Uses Android's built-in on-device FaceDetector on an RGB_565 downsampled copy
     * to identify facial bounding boxes without network access. Degrades gracefully if detection fails.
     */
    private fun detectFacesSafely(source: Bitmap): List<classNormalizedFaceRegion> {
        return try {
            val targetW = min(source.width, 480).let { if (it % 2 != 0) it - 1 else it }
            if (targetW < 32) return emptyList()
            val scale = targetW.toFloat() / source.width.toFloat()
            val targetH = max(32, (source.height * scale).toInt())

            val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
            val rgb565 = scaled.copy(Bitmap.Config.RGB_565, false)
            if (scaled != source && !scaled.isRecycled) scaled.recycle()

            val maxFaces = 5
            val faces = arrayOfNulls<FaceDetector.Face>(maxFaces)
            val detector = FaceDetector(rgb565.width, rgb565.height, maxFaces)
            val foundCount = detector.findFaces(rgb565, faces)

            val regions = mutableListOf<classNormalizedFaceRegion>()
            val midPoint = android.graphics.PointF()
            for (i in 0 until foundCount) {
                val face = faces[i] ?: continue
                face.getMidPoint(midPoint)
                val eyesDist = face.eyesDistance()
                val radiusX = eyesDist * 1.45f
                val radiusY = eyesDist * 1.85f

                val left = ((midPoint.x - radiusX) / rgb565.width).coerceIn(0f, 1f)
                val top = ((midPoint.y - radiusY) / rgb565.height).coerceIn(0f, 1f)
                val right = ((midPoint.x + radiusX) / rgb565.width).coerceIn(0f, 1f)
                val bottom = ((midPoint.y + radiusY) / rgb565.height).coerceIn(0f, 1f)
                regions.add(
                    classNormalizedFaceRegion(
                        left = left,
                        top = top,
                        right = right,
                        bottom = bottom,
                        confidence = face.confidence()
                    )
                )
            }
            if (!rgb565.isRecycled) rgb565.recycle()
            regions
        } catch (e: Exception) {
            emptyList()
        }
    }
}
