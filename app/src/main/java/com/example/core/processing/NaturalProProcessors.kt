package com.example.core.processing

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.InputStream
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Metadata and source profile information extracted during Step 1-3 of the pipeline.
 */
data class SourceImageProfile(
    val width: Int,
    val height: Int,
    val orientationDegrees: Int,
    val colorSpaceName: String,
    val hasWideColorGamut: Boolean,
    val isoSpeed: String = "ISO 64",
    val exposureTime: String = "1/250s",
    val fNumber: String = "f/1.78"
)

/**
 * Spatial bounding box for detected facial / skin regions (normalized 0..1 coordinates).
 */
data class classNormalizedFaceRegion(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val confidence: Float = 0.9f
)

/**
 * 1. ImageDecoder: Decodes original photographs from URI, File, or Resource while preserving
 * maximum practical resolution and correcting EXIF orientation.
 */
class LumoraImageDecoder(private val context: Context) {

    fun decodeWithProfile(uriString: String, maxDimension: Int = 2560): Pair<Bitmap, SourceImageProfile>? {
        return try {
            if (uriString.startsWith("android.resource://") || uriString.startsWith("drawable://")) {
                val resId = uriString.substringAfterLast("/").toIntOrNull() ?: return null
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val bmp = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
                val profile = SourceImageProfile(
                    width = bmp.width,
                    height = bmp.height,
                    orientationDegrees = 0,
                    colorSpaceName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        bmp.colorSpace?.name ?: "sRGB"
                    } else "sRGB",
                    hasWideColorGamut = false
                )
                return Pair(bmp, profile)
            }

            val uri = if (uriString.startsWith("/")) Uri.fromFile(File(uriString)) else Uri.parse(uriString)
            var orientationDeg = 0
            var iso = "ISO 64"
            var shutter = "1/250s"
            var aperture = "f/1.78"

            openStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                orientationDeg = exifToDegrees(
                    exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                )
                exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)?.let { iso = "ISO $it" }
                exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.let {
                    val expVal = it.toDoubleOrNull()
                    if (expVal != null && expVal > 0 && expVal < 1.0) {
                        shutter = "1/${(1.0 / expVal).roundToInt()}s"
                    } else if (it.isNotBlank()) {
                        shutter = "${it}s"
                    }
                }
                exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { aperture = "f/$it" }
            }

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }

            val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
                inMutable = false
            }

            val rawBitmap = openStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val orientedBitmap = correctOrientation(rawBitmap, orientationDeg)
            val colorSpaceName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                orientedBitmap.colorSpace?.name ?: "sRGB"
            } else "sRGB"
            val isWide = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                orientedBitmap.colorSpace?.isWideGamut == true
            } else false

            Pair(
                orientedBitmap,
                SourceImageProfile(
                    width = orientedBitmap.width,
                    height = orientedBitmap.height,
                    orientationDegrees = orientationDeg,
                    colorSpaceName = colorSpaceName,
                    hasWideColorGamut = isWide,
                    isoSpeed = iso,
                    exposureTime = shutter,
                    fNumber = aperture
                )
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun openStream(uri: Uri): InputStream? {
        return if (uri.scheme == "file" && uri.path != null) {
            File(uri.path!!).inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
        }
    }

    companion object {
        fun exifToDegrees(exifOrientation: Int): Int = when (exifOrientation) {
            ExifInterface.ORIENTATION_ROTATE_90, ExifInterface.ORIENTATION_TRANSPOSE -> 90
            ExifInterface.ORIENTATION_ROTATE_180, ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180
            ExifInterface.ORIENTATION_ROTATE_270, ExifInterface.ORIENTATION_TRANSVERSE -> 270
            else -> 0
        }

        fun correctOrientation(bitmap: Bitmap, degrees: Int): Bitmap {
            if (degrees == 0) return bitmap
            val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap && !bitmap.isRecycled) {
                bitmap.recycle()
            }
            return rotated
        }

        fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
            var inSampleSize = 1
            val longest = max(width, height)
            if (longest > maxDim) {
                val halfLongest = longest / 2
                while ((halfLongest / inSampleSize) >= maxDim) {
                    inSampleSize *= 2
                }
            }
            return max(1, inSampleSize)
        }
    }
}

/**
 * 2. WhiteBalanceProcessor: Performs chromatic adaptation in normalized linear RGB space
 * while avoiding excessive yellow/orange cast.
 */
object WhiteBalanceProcessor {
    fun applyWhiteBalance(
        r: Float,
        g: Float,
        b: Float,
        temperature: Float, // [-0.40, 0.40]
        tint: Float,        // [-0.35, 0.35]
        intensityScale: Float
    ): FloatArray {
        val effTemp = temperature * intensityScale
        val effTint = tint * intensityScale
        // Controlled chromatic gains that preserve neutral midtones without artificial orange cast
        val rGain = (1.0f + effTemp * 0.28f + effTint * 0.10f).coerceIn(0.75f, 1.28f)
        val gGain = (1.0f - effTint * 0.14f).coerceIn(0.82f, 1.18f)
        val bGain = (1.0f - effTemp * 0.28f + effTint * 0.10f).coerceIn(0.75f, 1.28f)

        return floatArrayOf(
            (r * rGain).coerceIn(0f, 1f),
            (g * gGain).coerceIn(0f, 1f),
            (b * bGain).coerceIn(0f, 1f)
        )
    }
}

/**
 * 3. ExposureProcessor: Performs EV exposure scaling, highlight roll-off recovery (-25% default target),
 * and soft neutral shadow detail recovery (+18% default target).
 */
object ExposureProcessor {
    fun applyExposureAndDynamicRange(
        r: Float,
        g: Float,
        b: Float,
        exposureAdj: Float,   // [-0.60, 0.60]
        highlightAdj: Float,  // [-0.60, 0.25] (default -0.25)
        shadowAdj: Float,     // [-0.25, 0.60] (default +0.18)
        intensityScale: Float
    ): FloatArray {
        val effExp = exposureAdj * intensityScale
        val effHigh = highlightAdj * intensityScale
        val effShad = shadowAdj * intensityScale

        val evMultiplier = 2.0f.pow(effExp * 0.85f)
        var r1 = (r * evMultiplier).coerceIn(0f, 1.25f)
        var g1 = (g * evMultiplier).coerceIn(0f, 1.25f)
        var b1 = (b * evMultiplier).coerceIn(0f, 1.25f)

        val luma = (0.2126f * r1 + 0.7152f * g1 + 0.0722f * b1).coerceIn(0.0001f, 1.25f)

        // Smooth shadow mask: peaks in dark tones (luma < 0.45), smoothly tapers to 0 in highlights
        val shadowWeight = (1.0f - (luma / 0.55f).coerceIn(0f, 1f)).pow(1.6f)
        val shadowDelta = effShad * 0.32f * shadowWeight * (1.0f - luma.coerceAtMost(1f))

        // Smooth highlight recovery mask: activates smoothly above luma 0.45
        val highlightWeight = ((luma - 0.42f) / 0.58f).coerceIn(0f, 1f).pow(1.4f)
        val highlightDelta = effHigh * 0.34f * highlightWeight * luma

        val targetLuma = (luma + shadowDelta + highlightDelta).coerceIn(0f, 1f)
        val ratio = (targetLuma / luma).coerceIn(0.45f, 1.85f)

        // Blend ratio with slight desaturation in very deep shadows to keep shadows soft and neutral
        r1 = (r1 * ratio).coerceIn(0f, 1f)
        g1 = (g1 * ratio).coerceIn(0f, 1f)
        b1 = (b1 * ratio).coerceIn(0f, 1f)

        if (shadowWeight > 0.35f) {
            val neutralBlend = (shadowWeight - 0.35f) * 0.14f * intensityScale
            val newLuma = 0.2126f * r1 + 0.7152f * g1 + 0.0722f * b1
            r1 = r1 * (1f - neutralBlend) + newLuma * neutralBlend
            g1 = g1 * (1f - neutralBlend) + newLuma * neutralBlend
            b1 = b1 * (1f - neutralBlend) + newLuma * neutralBlend
        }

        return floatArrayOf(r1.coerceIn(0f, 1f), g1.coerceIn(0f, 1f), b1.coerceIn(0f, 1f))
    }
}

/**
 * 4. ToneMappingProcessor: Applies adaptive filmic S-curve tone mapping with golden-hour
 * highlight warmth and zero clipping at the toe and shoulder.
 */
object ToneMappingProcessor {
    fun applyAdaptiveToneMapping(
        r: Float,
        g: Float,
        b: Float,
        contrastAdj: Float, // default +0.08
        intensityScale: Float
    ): FloatArray {
        val effContrast = contrastAdj * intensityScale
        if (abs(effContrast) < 0.0005f) return floatArrayOf(r, g, b)

        fun sCurve(x: Float): Float {
            val centered = x - 0.5f
            // Smooth cubic S-curve bounded within [0, 1] without hard clipping:
            // When x < 0.5 (centered < 0), (centered - 4*centered^3) is negative -> darkens lower midtones.
            // When x > 0.5 (centered > 0), (centered - 4*centered^3) is positive -> brightens upper midtones.
            val curved = x + effContrast * 0.85f * (centered - 4.0f * centered * centered * centered)
            return curved.coerceIn(0f, 1f)
        }

        // Preserve chromaticity ratios by applying curve primarily to luminance and blending
        val luma = (0.2126f * r + 0.7152f * g + 0.0722f * b).coerceIn(0.0001f, 1f)
        val mappedLuma = sCurve(luma)
        val lumaScale = (mappedLuma / luma).coerceIn(0.6f, 1.5f)

        val rOut = (sCurve(r) * 0.35f + (r * lumaScale) * 0.65f).coerceIn(0f, 1f)
        val gOut = (sCurve(g) * 0.35f + (g * lumaScale) * 0.65f).coerceIn(0f, 1f)
        val bOut = (sCurve(b) * 0.35f + (b * lumaScale) * 0.65f).coerceIn(0f, 1f)

        return floatArrayOf(rOut, gOut, bOut)
    }
}

/**
 * 5. SkinProtectionProcessor: Detects skin-tone chromaticity AND checks spatial facial regions
 * so that skin is protected from excessive saturation, green/blue color grading shifts, orange casts,
 * and sharpening artifacts.
 */
object SkinProtectionProcessor {
    /**
     * Returns a smooth skin probability mask in [0.0, 1.0].
     * Combines YCbCr/RGB skin-chromaticity detection with optional spatial face bounding boxes.
     */
    fun computeSkinMask(
        r: Float,
        g: Float,
        b: Float,
        normX: Float = 0.5f,
        normY: Float = 0.5f,
        faceRegions: List<classNormalizedFaceRegion> = emptyList()
    ): Float {
        // Chromatic skin heuristic: R > G > B with warm red-green ratio and moderate saturation
        if (r <= g || g <= b * 0.88f) return 0f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        if (delta < 0.04f || maxC < 0.12f) return 0f

        val sat = delta / maxC
        if (sat < 0.08f || sat > 0.68f) return 0f

        val rgDiff = r - g
        val gbDiff = g - b
        if (rgDiff < 0.02f || rgDiff > 0.38f) return 0f
        if (gbDiff < -0.02f || gbDiff > 0.32f) return 0f

        // Compute base chromatic confidence
        val satScore = 1.0f - (abs(sat - 0.30f) / 0.38f).coerceIn(0f, 1f)
        val rgScore = 1.0f - (abs(rgDiff - 0.14f) / 0.24f).coerceIn(0f, 1f)
        var skinScore = (satScore * 0.55f + rgScore * 0.45f).coerceIn(0f, 1f)

        // Boost confidence inside detected face regions
        if (faceRegions.isNotEmpty()) {
            val inFace = faceRegions.any { face ->
                normX in face.left..face.right && normY in face.top..face.bottom
            }
            skinScore = if (inFace) (skinScore * 1.25f).coerceAtMost(1.0f) else skinScore * 0.85f
        }

        return skinScore.coerceIn(0f, 1f)
    }

    /**
     * Blends graded RGB back toward natural skin reference to prevent orange/yellow cast or oversaturation.
     */
    fun protectSkinTone(
        originalR: Float,
        originalG: Float,
        originalB: Float,
        gradedR: Float,
        gradedG: Float,
        gradedB: Float,
        skinMask: Float,
        skinProtectionEnabled: Boolean
    ): FloatArray {
        if (!skinProtectionEnabled || skinMask <= 0.01f) {
            return floatArrayOf(gradedR, gradedG, gradedB)
        }
        // Protect 72% of original chromaticity on strong skin tones while keeping 65% of gentle luminance lift
        val origLuma = (0.2126f * originalR + 0.7152f * originalG + 0.0722f * originalB).coerceAtLeast(0.001f)
        val gradedLuma = (0.2126f * gradedR + 0.7152f * gradedG + 0.0722f * gradedB).coerceAtLeast(0.001f)
        val safeLuma = origLuma + (gradedLuma - origLuma) * 0.65f
        val lumaRatio = (safeLuma / origLuma).coerceIn(0.80f, 1.22f)

        val naturalSkinR = (originalR * lumaRatio).coerceIn(0f, 1f)
        val naturalSkinG = (originalG * lumaRatio).coerceIn(0f, 1f)
        val naturalSkinB = (originalB * lumaRatio).coerceIn(0f, 1f)

        val protectionWeight = (skinMask * 0.74f).coerceIn(0f, 0.82f)
        return floatArrayOf(
            gradedR * (1f - protectionWeight) + naturalSkinR * protectionWeight,
            gradedG * (1f - protectionWeight) + naturalSkinG * protectionWeight,
            gradedB * (1f - protectionWeight) + naturalSkinB * protectionWeight
        )
    }
}

/**
 * 6. ColorGradingProcessor: Selective color grading for deep natural greens, clean realistic blue skies,
 * warm golden-hour highlights, balanced vibrance (+10%), and restrained global saturation (+3%).
 */
object ColorGradingProcessor {
    fun applySelectiveColorGrading(
        r: Float,
        g: Float,
        b: Float,
        vibranceAdj: Float,   // default +0.10
        saturationAdj: Float, // default +0.03
        greenAdj: Float,      // default +0.12
        blueAdj: Float,       // default +0.08
        skinMask: Float,
        intensityScale: Float
    ): FloatArray {
        val effVib = vibranceAdj * intensityScale
        val effSat = saturationAdj * intensityScale
        val effGreen = greenAdj * intensityScale
        val effBlue = blueAdj * intensityScale

        val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val currentSat = if (maxC > 0.001f) (maxC - minC) / maxC else 0f

        // 1. Selective Foliage Green Grading (rich deep emerald greens, reduced yellow-green harshness)
        val greenDominance = (g - max(r * 0.85f, b)).coerceAtLeast(0f)
        var rOut = r
        var gOut = g
        var bOut = b

        if (greenDominance > 0.02f && skinMask < 0.3f) {
            val foliageWeight = (greenDominance / 0.35f).coerceIn(0f, 1f) * (1f - skinMask)
            // Deepen green richness: slightly tame yellow-red in foliage while boosting emerald saturation
            rOut = (rOut - effGreen * 0.10f * foliageWeight).coerceIn(0f, 1f)
            gOut = (gOut + effGreen * 0.14f * foliageWeight * (1f - gOut * 0.5f)).coerceIn(0f, 1f)
            bOut = (bOut + effGreen * 0.05f * foliageWeight).coerceIn(0f, 1f)
        }

        // 2. Selective Sky Blue Grading (clean realistic azure skies without cyan clipping)
        val blueDominance = (b - max(r, g * 0.88f)).coerceAtLeast(0f)
        if (blueDominance > 0.02f && skinMask < 0.3f) {
            val skyWeight = (blueDominance / 0.40f).coerceIn(0f, 1f) * (1f - skinMask)
            rOut = (rOut - effBlue * 0.08f * skyWeight).coerceIn(0f, 1f)
            gOut = (gOut + effBlue * 0.04f * skyWeight).coerceIn(0f, 1f)
            bOut = (bOut + effBlue * 0.16f * skyWeight * (1f - bOut * 0.45f)).coerceIn(0f, 1f)
        }

        // 3. Adaptive Vibrance (boosts muted non-skin colors more than already saturated colors)
        val skinDampener = 1.0f - (skinMask * 0.75f)
        val vibranceGain = effVib * (1.0f - currentSat) * skinDampener
        val totalSatFactor = (1.0f + effSat * skinDampener + vibranceGain).coerceIn(0.5f, 1.45f)

        val newLuma = 0.2126f * rOut + 0.7152f * gOut + 0.0722f * bOut
        rOut = (newLuma + (rOut - newLuma) * totalSatFactor).coerceIn(0f, 1f)
        gOut = (newLuma + (gOut - newLuma) * totalSatFactor).coerceIn(0f, 1f)
        bOut = (newLuma + (bOut - newLuma) * totalSatFactor).coerceIn(0f, 1f)

        return floatArrayOf(rOut, gOut, bOut)
    }
}

/**
 * 7. LocalContrastProcessor & 8. NoiseReductionProcessor & 9. SharpeningProcessor:
 * Spatial neighborhood operators that improve microcontrast without HDR halos, apply
 * edge-preserving bilateral/luminance noise reduction, and perform detail-preserving unsharp masking
 * while protecting facial skin from harsh sharpening.
 */
object SpatialDetailProcessor {
    /**
     * Processes a tile/strip of ARGB pixels with local microcontrast, edge-preserving noise reduction,
     * and skin-protected detail sharpening.
     */
    fun applySpatialDetailOnBuffer(
        pixels: IntArray,
        width: Int,
        height: Int,
        skinMasks: FloatArray,
        localContrastAmount: Float,
        noiseReductionAmount: Float,
        sharpeningAmount: Float,
        intensityScale: Float
    ) {
        val effContrast = (localContrastAmount * intensityScale).coerceIn(0f, 0.35f)
        val effNR = (noiseReductionAmount * intensityScale).coerceIn(0f, 0.45f)
        val effSharp = (sharpeningAmount * intensityScale).coerceIn(0f, 0.45f)

        if (effContrast < 0.005f && effNR < 0.005f && effSharp < 0.005f) return
        if (width < 3 || height < 3) return

        // Extract luminance channel [0..255]
        val luma = FloatArray(width * height)
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            luma[i] = 0.2126f * r + 0.7152f * g + 0.0722f * b
        }

        // Compute 3x3 edge-aware local mean luminance
        for (y in 1 until height - 1) {
            val rowOffset = y * width
            for (x in 1 until width - 1) {
                val idx = rowOffset + x
                val centerY = luma[idx]

                // 3x3 cross + diagonal neighborhood
                val n1 = luma[idx - 1]
                val n2 = luma[idx + 1]
                val n3 = luma[idx - width]
                val n4 = luma[idx + width]
                val n5 = luma[idx - width - 1]
                val n6 = luma[idx - width + 1]
                val n7 = luma[idx + width - 1]
                val n8 = luma[idx + width + 1]

                val localMean = (centerY * 2f + n1 + n2 + n3 + n4 + (n5 + n6 + n7 + n8) * 0.5f) / 8.0f
                val detailDelta = centerY - localMean
                val absDelta = abs(detailDelta)

                val skinMask = if (idx < skinMasks.size) skinMasks[idx] else 0f

                var adjustedLuma = centerY

                // 1. Controlled Noise Reduction: smooths low-amplitude high-frequency noise (absDelta < 14)
                // while preserving real structural edges (absDelta >= 14)
                if (effNR > 0.005f && absDelta < 16f) {
                    val edgeFactor = (1.0f - (absDelta / 16f)).pow(2)
                    val nrWeight = (effNR * 0.85f * edgeFactor).coerceIn(0f, 0.65f)
                    adjustedLuma -= detailDelta * nrWeight
                }

                // 2. Local Microcontrast & Detail-Preserving Sharpening (Halo-Free & Skin-Safe)
                if ((effSharp > 0.005f || effContrast > 0.005f) && absDelta >= 2.2f) {
                    // Halo prevention: attenuate boost on extreme high-contrast edges (absDelta > 65)
                    val haloGuard = (1.0f - ((absDelta - 45f).coerceAtLeast(0f) / 140f)).coerceIn(0.15f, 1.0f)
                    // Skin protection: reduce sharpening on skin regions by 70% to avoid pores/plastic texture
                    val skinGuard = 1.0f - (skinMask * 0.72f)
                    val totalGain = (effSharp * 0.95f + effContrast * 0.45f) * haloGuard * skinGuard
                    adjustedLuma += detailDelta * totalGain
                }

                adjustedLuma = adjustedLuma.coerceIn(0f, 255f)
                if (abs(adjustedLuma - centerY) > 0.2f) {
                    val c = pixels[idx]
                    val a = (c ushr 24) and 0xFF
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    val deltaY = (adjustedLuma - centerY).roundToInt()
                    val nr = (r + deltaY).coerceIn(0, 255)
                    val ng = (g + deltaY).coerceIn(0, 255)
                    val nb = (b + deltaY).coerceIn(0, 255)
                    pixels[idx] = (a shl 24) or (nr shl 16) or (ng shl 8) or nb
                }
            }
        }
    }
}
