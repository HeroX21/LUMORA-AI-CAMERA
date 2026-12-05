package com.example.core.processing

import android.graphics.Bitmap
import com.example.domain.entity.EnhancementParameters
import com.example.domain.entity.EnhancementParametersValidator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Progress callback emitted during the 17-step Lumora Natural Pro processing pipeline.
 */
data class PipelineProgress(
    val stepIndex: Int,
    val totalSteps: Int = 17,
    val stageName: String,
    val executionTimeMs: Long = 0L
)

/**
 * Result of the Natural Pro enhancement pipeline containing the enhanced Bitmap and telemetry.
 */
data class EnhancementResult(
    val enhancedBitmap: Bitmap,
    val appliedParameters: EnhancementParameters,
    val appliedIntensity: Int,
    val detectedSkinPixelRatio: Float,
    val highlightClippingRatio: Float,
    val processingTimeMs: Long
)

/**
 * LUMORA NATURAL PRO ENGINE (17-Stage Deterministic Non-Generative Pipeline)
 *
 * Guarantees:
 * - At intensity == 0, output visually matches the original image pixel-for-pixel.
 * - At intensity == 100, applies the calibrated adaptive Natural Pro profile.
 * - Processes high-resolution photographs in horizontal memory-safe tiles so multiple full-res copies
 *   are not allocated simultaneously.
 * - Never invents objects, alters facial identity/geometry, or generates artificial textures.
 */
class ImageEnhancementEngine {

    /**
     * Synchronous / direct pixel transformation for a single RGB pixel [0..1],
     * exposed for fast unit testing and pixel-level verification.
     */
    fun processSinglePixelRgb(
        r: Float,
        g: Float,
        b: Float,
        parameters: EnhancementParameters,
        intensity: Int,
        normX: Float = 0.5f,
        normY: Float = 0.5f,
        faceRegions: List<classNormalizedFaceRegion> = emptyList()
    ): FloatArray {
        val clampedIntensity = intensity.coerceIn(0, 100)
        if (clampedIntensity == 0) {
            return floatArrayOf(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f))
        }
        val safeParams = EnhancementParametersValidator.validateAndClamp(parameters)
        val scale = clampedIntensity / 100.0f

        // Stage 5: White Balance
        val wb = WhiteBalanceProcessor.applyWhiteBalance(
            r = r,
            g = g,
            b = b,
            temperature = safeParams.temperatureAdjustment,
            tint = safeParams.tintAdjustment,
            intensityScale = scale
        )

        // Stage 6 & 7: Exposure, Highlight Recovery & Shadow Detail
        val exp = ExposureProcessor.applyExposureAndDynamicRange(
            r = wb[0],
            g = wb[1],
            b = wb[2],
            exposureAdj = safeParams.exposureAdjustment,
            highlightAdj = safeParams.highlightAdjustment,
            shadowAdj = safeParams.shadowAdjustment,
            intensityScale = scale
        )

        // Stage 8: Adaptive Filmic Tone Mapping
        val tone = ToneMappingProcessor.applyAdaptiveToneMapping(
            r = exp[0],
            g = exp[1],
            b = exp[2],
            contrastAdj = safeParams.contrastAdjustment,
            intensityScale = scale
        )

        // Stage 10 (Mask computation): Skin-Tone Detection
        val skinMask = SkinProtectionProcessor.computeSkinMask(
            r = r,
            g = g,
            b = b,
            normX = normX,
            normY = normY,
            faceRegions = faceRegions
        )

        // Stage 9: Selective Color Grading (Deep Greens, Clean Sky Blues, Vibrance & Saturation)
        val graded = ColorGradingProcessor.applySelectiveColorGrading(
            r = tone[0],
            g = tone[1],
            b = tone[2],
            vibranceAdj = safeParams.vibranceAdjustment,
            saturationAdj = safeParams.saturationAdjustment,
            greenAdj = safeParams.greenAdjustment,
            blueAdj = safeParams.blueAdjustment,
            skinMask = skinMask,
            intensityScale = scale
        )

        // Stage 10 (Protection application): Protect Natural Skin Tones
        return SkinProtectionProcessor.protectSkinTone(
            originalR = tone[0],
            originalG = tone[1],
            originalB = tone[2],
            gradedR = graded[0],
            gradedG = graded[1],
            gradedB = graded[2],
            skinMask = skinMask,
            skinProtectionEnabled = safeParams.skinProtectionEnabled
        )
    }

    /**
     * Executes the complete 17-stage tiled Natural Pro enhancement pipeline on a source Bitmap.
     */
    suspend fun enhanceBitmap(
        source: Bitmap,
        parameters: EnhancementParameters = EnhancementParameters.naturalProDefault(),
        intensity: Int = 80,
        faceRegions: List<classNormalizedFaceRegion> = emptyList(),
        onProgress: ((PipelineProgress) -> Unit)? = null
    ): EnhancementResult = withContext(Dispatchers.Default) {
        val startTime = System.currentTimeMillis()
        val clampedIntensity = intensity.coerceIn(0, 100)
        val safeParams = EnhancementParametersValidator.validateAndClamp(parameters)
        val width = source.width
        val height = source.height

        onProgress?.invoke(PipelineProgress(1, 17, "Reading source profile & working space"))

        // Rule: At intensity 0, output must visually match the original
        if (clampedIntensity == 0) {
            val copy = source.copy(Bitmap.Config.ARGB_8888, false)
            val elapsed = System.currentTimeMillis() - startTime
            onProgress?.invoke(PipelineProgress(17, 17, "Original preserved (Intensity 0)", elapsed))
            return@withContext EnhancementResult(
                enhancedBitmap = copy,
                appliedParameters = safeParams,
                appliedIntensity = 0,
                detectedSkinPixelRatio = 0f,
                highlightClippingRatio = 0f,
                processingTimeMs = elapsed
            )
        }

        val scale = clampedIntensity / 100.0f
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        // Tiled processing in horizontal strips (e.g., 256 rows per tile with 1-row overlap)
        val tileHeight = min(height, 256)
        var skinPixelCount = 0L
        var clippedHighlightCount = 0L
        val totalPixels = (width.toLong() * height.toLong()).coerceAtLeast(1L)

        var currentY = 0
        var tileIdx = 0
        val totalTiles = max(1, (height + tileHeight - 1) / tileHeight)

        while (currentY < height) {
            coroutineContext.ensureActive()
            val actualRows = min(tileHeight, height - currentY)
            // Include 1 row padding top and bottom for seamless 3x3 spatial sharpening/NR across tiles
            val padTop = if (currentY > 0) 1 else 0
            val padBottom = if (currentY + actualRows < height) 1 else 0
            val readY = currentY - padTop
            val readRows = actualRows + padTop + padBottom

            val tilePixels = IntArray(width * readRows)
            val skinMasks = FloatArray(width * readRows)
            source.getPixels(tilePixels, 0, width, 0, readY, width, readRows)

            // Execute Stages 4–10 per pixel within the current tile
            for (row in 0 until readRows) {
                val absY = readY + row
                val normY = absY.toFloat() / height.toFloat()
                val rowStart = row * width

                for (x in 0 until width) {
                    val idx = rowStart + x
                    val argb = tilePixels[idx]
                    val a = (argb ushr 24) and 0xFF
                    val r = ((argb shr 16) and 0xFF) / 255.0f
                    val g = ((argb shr 8) and 0xFF) / 255.0f
                    val b = (argb and 0xFF) / 255.0f
                    val normX = x.toFloat() / width.toFloat()

                    val sMask = SkinProtectionProcessor.computeSkinMask(r, g, b, normX, normY, faceRegions)
                    skinMasks[idx] = sMask
                    if (sMask > 0.35f && row >= padTop && row < padTop + actualRows) {
                        skinPixelCount++
                    }

                    val rgbOut = processSinglePixelRgb(
                        r = r,
                        g = g,
                        b = b,
                        parameters = safeParams,
                        intensity = clampedIntensity,
                        normX = normX,
                        normY = normY,
                        faceRegions = faceRegions
                    )

                    val rInt = (rgbOut[0] * 255.0f).roundToInt().coerceIn(0, 255)
                    val gInt = (rgbOut[1] * 255.0f).roundToInt().coerceIn(0, 255)
                    val bInt = (rgbOut[2] * 255.0f).roundToInt().coerceIn(0, 255)

                    if (rInt >= 254 && gInt >= 254 && bInt >= 254 && row >= padTop && row < padTop + actualRows) {
                        clippedHighlightCount++
                    }

                    tilePixels[idx] = (a shl 24) or (rInt shl 16) or (gInt shl 8) or bInt
                }
            }

            // Stages 11, 12, 13: Local Microcontrast, Controlled Noise Reduction & Detail-Preserving Sharpening
            SpatialDetailProcessor.applySpatialDetailOnBuffer(
                pixels = tilePixels,
                width = width,
                height = readRows,
                skinMasks = skinMasks,
                localContrastAmount = safeParams.contrastAdjustment,
                noiseReductionAmount = safeParams.noiseReductionAmount,
                sharpeningAmount = safeParams.sharpeningAmount,
                intensityScale = scale
            )

            // Write non-padded rows to output Bitmap
            val writeOffset = padTop * width
            output.setPixels(tilePixels, writeOffset, width, 0, currentY, width, actualRows)

            currentY += actualRows
            tileIdx++
            val stageNum = (4 + ((tileIdx * 10) / totalTiles)).coerceIn(4, 15)
            onProgress?.invoke(
                PipelineProgress(
                    stepIndex = stageNum,
                    totalSteps = 17,
                    stageName = "Natural Pro Grading & Detail (Tile $tileIdx/$totalTiles)"
                )
            )
        }

        val elapsed = System.currentTimeMillis() - startTime
        onProgress?.invoke(PipelineProgress(17, 17, "Natural Pro Enhancement Complete", elapsed))

        EnhancementResult(
            enhancedBitmap = output,
            appliedParameters = safeParams,
            appliedIntensity = clampedIntensity,
            detectedSkinPixelRatio = skinPixelCount.toFloat() / totalPixels.toFloat(),
            highlightClippingRatio = clippedHighlightCount.toFloat() / totalPixels.toFloat(),
            processingTimeMs = elapsed
        )
    }
}
