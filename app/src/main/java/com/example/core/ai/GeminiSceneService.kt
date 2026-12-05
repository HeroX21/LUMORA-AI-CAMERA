package com.example.core.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.entity.EnhancementParameters
import com.example.domain.entity.EnhancementParametersValidator
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import kotlin.math.max

private const val TAG = "GeminiSceneService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_GEN_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

enum class CreativeImageModel(val modelId: String, val displayName: String) {
    NANO_BANANA("gemini-nano-banana-2.1", "Nano Banana 2.1 (Fast)"),
    PRO_STUDIO("gemini-3-pro-image", "Gemini 3 Pro Image (Studio)")
}

enum class CreativeImageSize(val label: String, val sdkSize: ImageSize) {
    SIZE_1K("1K (1024px)", ImageSize.SIZE_1K),
    SIZE_2K("2K (2048px)", ImageSize.SIZE_2K),
    SIZE_4K("4K (4096px)", ImageSize.SIZE_4K)
}

enum class CreativeAspectRatio(val label: String, val sdkRatio: AspectRatio?) {
    RATIO_1_1("1:1", AspectRatio.SQUARE_1x1),
    RATIO_2_3("2:3", null),
    RATIO_3_2("3:2", null),
    RATIO_3_4("3:4", AspectRatio.PORTRAIT_3x4),
    RATIO_4_3("4:3", AspectRatio.LANDSCAPE_4x3),
    RATIO_9_16("9:16", AspectRatio.PORTRAIT_9x16),
    RATIO_16_9("16:9", AspectRatio.LANDSCAPE_16x9),
    RATIO_21_9("21:9", null)
}

/**
 * Cloud AI Intelligence boundary using Firebase AI Logic (`Firebase.ai`) and App Check.
 *
 * Strictly enforces:
 * 1. Explicit user consent check before any photograph leaves the device.
 * 2. Structured JSON `responseSchema` via `Schema.obj(...)` for `EnhancementParameters` so Gemini
 *    recommends deterministic grading parameters rather than rewriting the Natural Pro photograph.
 * 3. Deep Photographic Critique with `ThinkingLevel.HIGH` for complex optical/composition queries.
 * 4. Separate Creative AI Lab for text-to-image and image-to-image synthesis with selectable
 *    resolutions (`1K`, `2K`, `4K`) and aspect ratios (`1:1`, `2:3`, `3:2`, `3:4`, `4:3`, `9:16`, `16:9`, `21:9`).
 */
class GeminiSceneService {

    private val enhancementSchema = Schema.obj(
        properties = mapOf(
            "sceneType" to Schema.enumeration(
                values = listOf(
                    "OUTDOOR_PORTRAIT",
                    "LANDSCAPE",
                    "SUNSET",
                    "NIGHT_PHOTOGRAPHY",
                    "INDOOR_PORTRAIT",
                    "ARCHITECTURE",
                    "FOOD_PHOTOGRAPHY",
                    "STREET_PHOTOGRAPHY",
                    "LOW_LIGHT_SCENE",
                    "GENERAL"
                ),
                description = "Detected photographic scene category"
            ),
            "lightingType" to Schema.enumeration(
                values = listOf(
                    "GOLDEN_HOUR",
                    "DAYLIGHT_CLEAR",
                    "OVERCAST_SOFT",
                    "HIGH_CONTRAST",
                    "INDOOR_WARM",
                    "LOW_LIGHT",
                    "BACKLIT",
                    "NEUTRAL"
                ),
                description = "Detected lighting condition"
            ),
            "exposureAdjustment" to Schema.double(description = "Exposure EV adjustment in [-0.40, 0.40]"),
            "temperatureAdjustment" to Schema.double(description = "White balance warmth in [-0.30, 0.30]"),
            "tintAdjustment" to Schema.double(description = "Green-magenta tint in [-0.25, 0.25]"),
            "highlightAdjustment" to Schema.double(description = "Highlight recovery in [-0.50, 0.15] (negative recovers highlights, e.g. -0.25)"),
            "shadowAdjustment" to Schema.double(description = "Shadow detail lift in [-0.15, 0.45] (positive lifts shadows, e.g. 0.18)"),
            "contrastAdjustment" to Schema.double(description = "Filmic S-curve contrast in [-0.20, 0.25] (default 0.08)"),
            "vibranceAdjustment" to Schema.double(description = "Selective vibrance in [-0.20, 0.30] (default 0.10)"),
            "saturationAdjustment" to Schema.double(description = "Global saturation in [-0.20, 0.20] (default 0.03)"),
            "greenAdjustment" to Schema.double(description = "Deep natural foliage green richness in [-0.15, 0.35] (default 0.12)"),
            "blueAdjustment" to Schema.double(description = "Clean sky blue depth in [-0.15, 0.30] (default 0.08)"),
            "sharpeningAmount" to Schema.double(description = "Detail-preserving sharpening in [0.00, 0.35] (default 0.12)"),
            "noiseReductionAmount" to Schema.double(description = "Luminance noise reduction in [0.00, 0.35] (default 0.08)"),
            "skinProtectionEnabled" to Schema.boolean(description = "Whether facial skin tone protection must be active"),
            "recommendationSummary" to Schema.string(description = "Concise computational photography rationale for these parameters")
        )
    )

    private fun structuredSceneConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = enhancementSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    // Lazy initialization per Firebase AI Logic guidelines
    private val primarySceneModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = structuredSceneConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackSceneModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = structuredSceneConfig(ThinkingLevel.MINIMAL)
        )
    }

    // High-thinking model for Deep Photographic Critique & Optical Reasoning (ThinkingLevel.HIGH, no maxOutputTokens)
    private val highThinkingCritiqueModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            }
        )
    }

    private val fallbackCritiqueModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Downscales bitmap payload safely under 1024px so inline payload is well below 20MB.
     */
    private fun prepareSafePayloadBitmap(source: Bitmap, maxDim: Int = 1024): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxDim) return source
        val scale = maxDim.toFloat() / longest.toFloat()
        val w = (source.width * scale).toInt().coerceAtLeast(64)
        val h = (source.height * scale).toInt().coerceAtLeast(64)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    /**
     * Analyzes a photograph using Gemini multimodal understanding and returns strictly validated
     * EnhancementParameters for the deterministic Natural Pro engine.
     */
    suspend fun analyzeSceneForEnhancementParameters(
        bitmap: Bitmap,
        userCloudConsentGranted: Boolean
    ): Result<EnhancementParameters> {
        if (!userCloudConsentGranted) {
            return Result.failure(
                IllegalStateException("Cloud AI consent is disabled. Enable Cloud Gemini Analysis in AI Studio or Settings.")
            )
        }

        return try {
            val payloadBitmap = prepareSafePayloadBitmap(bitmap)
            val prompt = content {
                image(payloadBitmap)
                text(
                    "You are Lumora AI Camera's computational photography colorist. " +
                        "Analyze this photograph's scene, dynamic range, lighting, foliage, sky, and skin tones. " +
                        "Recommend deterministic Natural Pro grading adjustments following an iPhone 18 Pro Smart HDR-inspired aesthetic: " +
                        "rich deep natural greens, warm golden-hour highlights, realistic blue skies, accurate skin tones, soft neutral shadows, " +
                        "and zero artificial HDR halos or orange skin casts."
                )
            }

            val jsonString = runWithFallback(
                primary = primarySceneModel,
                fallback = fallbackSceneModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            EnhancementParametersValidator.parseAndValidateAiJson(jsonString)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini scene parameter analysis failed", e)
            Result.failure(e)
        }
    }

    /**
     * Performs deep high-thinking photographic critique and lighting diagnostics on a photograph
     * with real-time streaming callbacks.
     */
    suspend fun streamDeepPhotographicCritique(
        bitmap: Bitmap,
        customFocusQuestion: String,
        userCloudConsentGranted: Boolean,
        onStreamingChunk: (String) -> Unit
    ): Result<String> {
        if (!userCloudConsentGranted) {
            return Result.failure(
                IllegalStateException("Cloud AI consent is required before sending images to Gemini.")
            )
        }

        return try {
            val payloadBitmap = prepareSafePayloadBitmap(bitmap)
            val question = customFocusQuestion.ifBlank {
                "Provide a deep computational photography critique covering dynamic range, highlight roll-off, chromatic balance, composition geometry, and Natural Pro grading recommendations."
            }
            val prompt = content {
                image(payloadBitmap)
                text(
                    "Act as a Principal Computational Photography & Optical Engineer for Lumora AI Camera. " +
                        "Analyze this photograph in depth and answer: $question"
                )
            }

            val fullText = runWithFallback(
                primary = highThinkingCritiqueModel,
                fallback = fallbackCritiqueModel
            ) { model ->
                val accumulated = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onStreamingChunk(accumulated.toString())
                    }
                }
                accumulated.toString()
            }

            if (fullText.isNotBlank()) {
                Result.success(fullText)
            } else {
                Result.failure(IllegalStateException("Gemini returned an empty critique response."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Deep photographic critique failed", e)
            Result.failure(e)
        }
    }

    /**
     * Separate Creative AI Lab: Generates or edits an image using `gemini-nano-banana-2.1` or `gemini-3-pro-image`
     * with user-selected output size (1K, 2K, 4K) and aspect ratio (1:1, 2:3, 3:2, 3:4, 4:3, 9:16, 16:9, 21:9).
     */
    suspend fun generateOrEditCreativeImage(
        promptText: String,
        referenceBitmap: Bitmap?,
        selectedModel: CreativeImageModel,
        selectedSize: CreativeImageSize,
        selectedAspectRatio: CreativeAspectRatio,
        userCloudConsentGranted: Boolean
    ): Result<Bitmap> {
        if (!userCloudConsentGranted) {
            return Result.failure(
                IllegalStateException("Cloud AI consent is required to use the Creative AI Lab.")
            )
        }
        if (promptText.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a creative prompt."))
        }

        return try {
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                val imgBuilder = ImageConfig.builder()
                    .setImageSize(selectedSize.sdkSize)
                selectedAspectRatio.sdkRatio?.let { ratio ->
                    imgBuilder.setAspectRatio(ratio)
                }
                imageConfig = imgBuilder.build()
            }

            val imageModel = Firebase.ai.generativeModel(
                modelName = selectedModel.modelId,
                generationConfig = config
            )

            val fullPromptText = buildString {
                append(promptText.trim())
                append(". Render with flagship natural photography aesthetics, realistic lighting, and balanced dynamic range.")
                if (selectedAspectRatio.sdkRatio == null) {
                    append(" Compose strictly for a ${selectedAspectRatio.label} aspect ratio frame.")
                }
            }

            val generatedBitmap = withTimeout(IMAGE_GEN_TIMEOUT_MS) {
                val response = if (referenceBitmap != null) {
                    val safeRef = prepareSafePayloadBitmap(referenceBitmap, 1024)
                    imageModel.generateContent(
                        content {
                            image(safeRef)
                            text(fullPromptText)
                        }
                    )
                } else {
                    imageModel.generateContent(fullPromptText)
                }

                response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
            }

            if (generatedBitmap != null) {
                val finalBitmap = cropToTargetAspectRatioIfNeeded(generatedBitmap, selectedAspectRatio)
                Result.success(finalBitmap)
            } else {
                Result.failure(IllegalStateException("No image was returned by ${selectedModel.displayName}."))
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Creative image generation timed out after 60s", e)
            Result.failure(IllegalStateException("Image generation timed out after 60 seconds. Please try again."))
        } catch (e: QuotaExceededException) {
            Log.e(TAG, "Creative image generation quota exceeded", e)
            Result.failure(IllegalStateException("Rate limit or quota exceeded. Please try again shortly."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Creative image generation failed", e)
            Result.failure(e)
        }
    }

    /**
     * For aspect ratios not natively enumerated in the SDK enum (such as 2:3, 3:2, 21:9),
     * performs a clean center-crop to match the exact requested aspect ratio without distortion.
     */
    private fun cropToTargetAspectRatioIfNeeded(source: Bitmap, ratio: CreativeAspectRatio): Bitmap {
        val targetRatio: Float = when (ratio) {
            CreativeAspectRatio.RATIO_2_3 -> 2f / 3f
            CreativeAspectRatio.RATIO_3_2 -> 3f / 2f
            CreativeAspectRatio.RATIO_21_9 -> 21f / 9f
            else -> return source
        }
        val currentRatio = source.width.toFloat() / source.height.toFloat()
        if (kotlin.math.abs(currentRatio - targetRatio) < 0.03f) return source

        val cropW: Int
        val cropH: Int
        if (currentRatio > targetRatio) {
            cropH = source.height
            cropW = (cropH * targetRatio).toInt().coerceIn(1, source.width)
        } else {
            cropW = source.width
            cropH = (cropW / targetRatio).toInt().coerceIn(1, source.height)
        }
        val offsetX = (source.width - cropW) / 2
        val offsetY = (source.height - cropH) / 2
        return Bitmap.createBitmap(source, offsetX, offsetY, cropW, cropH)
    }
}
