package com.example

import android.media.ExifInterface
import com.example.core.processing.ColorGradingProcessor
import com.example.core.processing.ExposureProcessor
import com.example.core.processing.ImageEnhancementEngine
import com.example.core.processing.LumoraImageDecoder
import com.example.core.processing.SkinProtectionProcessor
import com.example.core.processing.ToneMappingProcessor
import com.example.core.processing.WhiteBalanceProcessor
import com.example.core.processing.classNormalizedFaceRegion
import com.example.domain.entity.EnhancementParameters
import com.example.domain.entity.EnhancementParametersValidator
import com.example.domain.entity.LightingType
import com.example.domain.entity.SceneType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ExampleUnitTest {

    @Test
    fun `intensity 0 returns exact original RGB values without alteration`() {
        val engine = ImageEnhancementEngine()
        val origR = 0.62f
        val origG = 0.44f
        val origB = 0.31f

        val result = engine.processSinglePixelRgb(
            r = origR,
            g = origG,
            b = origB,
            parameters = EnhancementParameters.naturalProDefault(),
            intensity = 0
        )

        assertEquals(origR, result[0], 0.0001f)
        assertEquals(origG, result[1], 0.0001f)
        assertEquals(origB, result[2], 0.0001f)
    }

    @Test
    fun `white balance processor adjusts warmth and cools blues safely within bounds`() {
        val warmOut = WhiteBalanceProcessor.applyWhiteBalance(
            r = 0.50f,
            g = 0.50f,
            b = 0.50f,
            temperature = 0.25f,
            tint = 0.0f,
            intensityScale = 1.0f
        )
        assertTrue("Warm temperature should boost red channel", warmOut[0] > 0.50f)
        assertTrue("Warm temperature should reduce blue channel", warmOut[2] < 0.50f)
        assertTrue("All channels remain within [0, 1]", warmOut.all { it in 0f..1f })
    }

    @Test
    fun `exposure processor lifts shadows and recovers highlights without clipping`() {
        val shadowPixel = ExposureProcessor.applyExposureAndDynamicRange(
            r = 0.15f,
            g = 0.15f,
            b = 0.15f,
            exposureAdj = 0.0f,
            highlightAdj = -0.25f,
            shadowAdj = 0.25f,
            intensityScale = 1.0f
        )
        assertTrue("Shadow recovery should lift dark tone luminance", shadowPixel[0] > 0.15f)

        val highlightPixel = ExposureProcessor.applyExposureAndDynamicRange(
            r = 0.88f,
            g = 0.88f,
            b = 0.88f,
            exposureAdj = 0.0f,
            highlightAdj = -0.35f,
            shadowAdj = 0.18f,
            intensityScale = 1.0f
        )
        assertTrue("Highlight recovery (-35%) should pull back bright highlights", highlightPixel[0] < 0.88f)
    }

    @Test
    fun `tone mapping processor increases midtone contrast smoothly`() {
        val darkTone = ToneMappingProcessor.applyAdaptiveToneMapping(0.25f, 0.25f, 0.25f, 0.18f, 1.0f)
        val brightTone = ToneMappingProcessor.applyAdaptiveToneMapping(0.75f, 0.75f, 0.75f, 0.18f, 1.0f)
        assertTrue("S-curve contrast deepens lower midtones", darkTone[0] < 0.25f)
        assertTrue("S-curve contrast lifts upper midtones", brightTone[0] > 0.75f)
    }

    @Test
    fun `color grading processor enriches foliage greens and sky blues`() {
        val greenOut = ColorGradingProcessor.applySelectiveColorGrading(
            r = 0.22f,
            g = 0.48f,
            b = 0.20f,
            vibranceAdj = 0.10f,
            saturationAdj = 0.03f,
            greenAdj = 0.20f,
            blueAdj = 0.08f,
            skinMask = 0.0f,
            intensityScale = 1.0f
        )
        assertTrue("Foliage green channel is deepened", greenOut[1] > 0.48f)

        val skyOut = ColorGradingProcessor.applySelectiveColorGrading(
            r = 0.25f,
            g = 0.46f,
            b = 0.72f,
            vibranceAdj = 0.10f,
            saturationAdj = 0.03f,
            greenAdj = 0.12f,
            blueAdj = 0.20f,
            skinMask = 0.0f,
            intensityScale = 1.0f
        )
        assertTrue("Sky blue channel is enriched", skyOut[2] > 0.72f)
    }

    @Test
    fun `skin protection processor detects natural skin chromaticity and prevents excessive shifts`() {
        val skinR = 0.78f
        val skinG = 0.58f
        val skinB = 0.46f
        val faceRegion = listOf(classNormalizedFaceRegion(0.2f, 0.2f, 0.8f, 0.8f, 0.95f))

        val skinMask = SkinProtectionProcessor.computeSkinMask(
            r = skinR,
            g = skinG,
            b = skinB,
            normX = 0.5f,
            normY = 0.5f,
            faceRegions = faceRegion
        )
        assertTrue("Natural skin chromaticity inside face region should yield high skin mask", skinMask > 0.5f)

        val nonSkinMask = SkinProtectionProcessor.computeSkinMask(0.20f, 0.50f, 0.85f)
        assertEquals(0.0f, nonSkinMask, 0.001f)

        val aggressivelyShiftedR = 0.95f
        val aggressivelyShiftedG = 0.42f
        val aggressivelyShiftedB = 0.25f

        val protectedRgb = SkinProtectionProcessor.protectSkinTone(
            originalR = skinR,
            originalG = skinG,
            originalB = skinB,
            gradedR = aggressivelyShiftedR,
            gradedG = aggressivelyShiftedG,
            gradedB = aggressivelyShiftedB,
            skinMask = skinMask,
            skinProtectionEnabled = true
        )

        assertTrue(
            "Protected skin red channel stays much closer to original skinR than aggressive shift",
            abs(protectedRgb[0] - skinR) < abs(aggressivelyShiftedR - skinR)
        )
    }

    @Test
    fun `enhancement parameters validator clamps out-of-range AI values and rejects empty input`() {
        val extremeParams = EnhancementParameters(
            sceneType = SceneType.SUNSET,
            lightingType = LightingType.GOLDEN_HOUR,
            exposureAdjustment = 5.0f,
            highlightAdjustment = -4.0f,
            shadowAdjustment = 9.0f,
            saturationAdjustment = 2.5f,
            sharpeningAmount = -1.0f
        )

        val clamped = EnhancementParametersValidator.validateAndClamp(extremeParams)
        assertEquals(EnhancementParametersValidator.MAX_EXPOSURE, clamped.exposureAdjustment, 0.0001f)
        assertEquals(EnhancementParametersValidator.MIN_HIGHLIGHT, clamped.highlightAdjustment, 0.0001f)
        assertEquals(EnhancementParametersValidator.MAX_SHADOW, clamped.shadowAdjustment, 0.0001f)
        assertEquals(EnhancementParametersValidator.MAX_SATURATION, clamped.saturationAdjustment, 0.0001f)
        assertEquals(EnhancementParametersValidator.MIN_SHARPENING, clamped.sharpeningAmount, 0.0001f)

        val emptyResult = EnhancementParametersValidator.parseAndValidateAiJson("   ")
        assertTrue("Empty JSON string must be rejected", emptyResult.isFailure)
    }

    @Test
    fun `exif orientation degrees conversion maps EXIF constants accurately`() {
        assertEquals(0, LumoraImageDecoder.exifToDegrees(ExifInterface.ORIENTATION_NORMAL))
        assertEquals(90, LumoraImageDecoder.exifToDegrees(ExifInterface.ORIENTATION_ROTATE_90))
        assertEquals(180, LumoraImageDecoder.exifToDegrees(ExifInterface.ORIENTATION_ROTATE_180))
        assertEquals(270, LumoraImageDecoder.exifToDegrees(ExifInterface.ORIENTATION_ROTATE_270))
        assertFalse(LumoraImageDecoder.calculateInSampleSize(4032, 3024, 1024) < 2)
    }
}
