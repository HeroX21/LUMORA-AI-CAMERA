package com.example.domain.entity

import org.json.JSONObject

enum class SceneType(val displayName: String) {
    OUTDOOR_PORTRAIT("Outdoor Portrait"),
    LANDSCAPE("Landscape & Nature"),
    SUNSET("Golden Hour & Sunset"),
    NIGHT_PHOTOGRAPHY("Night & Low-Light"),
    INDOOR_PORTRAIT("Indoor Portrait"),
    ARCHITECTURE("Architecture & Urban"),
    FOOD_PHOTOGRAPHY("Food & Culinary"),
    STREET_PHOTOGRAPHY("Street Photography"),
    LOW_LIGHT_SCENE("Ambient Low-Light"),
    GENERAL("Natural Pro Balanced");

    companion object {
        fun fromString(raw: String?): SceneType {
            if (raw.isNullOrBlank()) return GENERAL
            val normalized = raw.trim().uppercase().replace(" ", "_").replace("-", "_")
            return entries.firstOrNull {
                it.name == normalized || it.displayName.equals(raw.trim(), ignoreCase = true)
            } ?: when {
                "PORTRAIT" in normalized && "INDOOR" in normalized -> INDOOR_PORTRAIT
                "PORTRAIT" in normalized -> OUTDOOR_PORTRAIT
                "LANDSCAPE" in normalized || "FOLIAGE" in normalized || "NATURE" in normalized -> LANDSCAPE
                "SUNSET" in normalized || "GOLDEN" in normalized -> SUNSET
                "NIGHT" in normalized -> NIGHT_PHOTOGRAPHY
                "LOW" in normalized -> LOW_LIGHT_SCENE
                "ARCH" in normalized -> ARCHITECTURE
                "FOOD" in normalized -> FOOD_PHOTOGRAPHY
                "STREET" in normalized -> STREET_PHOTOGRAPHY
                else -> GENERAL
            }
        }
    }
}

enum class LightingType(val displayName: String) {
    GOLDEN_HOUR("Golden Hour Warm"),
    DAYLIGHT_CLEAR("Clear Daylight"),
    OVERCAST_SOFT("Overcast Soft"),
    HIGH_CONTRAST("High Dynamic Range"),
    INDOOR_WARM("Indoor Tungsten/Warm"),
    LOW_LIGHT("Low-Light Ambient"),
    BACKLIT("Backlit / Silhouette"),
    NEUTRAL("Balanced Neutral");

    companion object {
        fun fromString(raw: String?): LightingType {
            if (raw.isNullOrBlank()) return NEUTRAL
            val normalized = raw.trim().uppercase().replace(" ", "_").replace("-", "_")
            return entries.firstOrNull {
                it.name == normalized || it.displayName.equals(raw.trim(), ignoreCase = true)
            } ?: when {
                "GOLDEN" in normalized || "SUNSET" in normalized -> GOLDEN_HOUR
                "DAY" in normalized || "CLEAR" in normalized -> DAYLIGHT_CLEAR
                "OVERCAST" in normalized || "CLOUD" in normalized -> OVERCAST_SOFT
                "HIGH" in normalized || "HARSH" in normalized -> HIGH_CONTRAST
                "INDOOR" in normalized || "WARM" in normalized -> INDOOR_WARM
                "LOW" in normalized || "NIGHT" in normalized -> LOW_LIGHT
                "BACK" in normalized -> BACKLIT
                else -> NEUTRAL
            }
        }
    }
}

/**
 * Validated, non-generative color and tone processing parameters for the Lumora Natural Pro Engine.
 * Default values match the prompt's flagship Smart HDR-inspired tuning targets:
 * Contrast: +8% (0.08f)
 * Vibrance: +10% (0.10f)
 * Saturation: +3% (0.03f)
 * Sharpening: +12% (0.12f)
 * Highlights: -25% (-0.25f)
 * Shadows: +18% (0.18f)
 * Noise reduction: +8% (0.08f)
 */
data class EnhancementParameters(
    val sceneType: SceneType = SceneType.GENERAL,
    val lightingType: LightingType = LightingType.NEUTRAL,
    val exposureAdjustment: Float = 0.04f,
    val temperatureAdjustment: Float = 0.03f,
    val tintAdjustment: Float = 0.00f,
    val highlightAdjustment: Float = -0.25f,
    val shadowAdjustment: Float = 0.18f,
    val contrastAdjustment: Float = 0.08f,
    val vibranceAdjustment: Float = 0.10f,
    val saturationAdjustment: Float = 0.03f,
    val greenAdjustment: Float = 0.12f,
    val blueAdjustment: Float = 0.08f,
    val sharpeningAmount: Float = 0.12f,
    val noiseReductionAmount: Float = 0.08f,
    val skinProtectionEnabled: Boolean = true,
    val recommendationSummary: String = "Natural Pro flagship calibration: deep greens, controlled highlights, lifted neutral shadows, and skin-tone protection."
) {
    fun toJsonString(): String {
        val obj = JSONObject()
        obj.put("sceneType", sceneType.name)
        obj.put("lightingType", lightingType.name)
        obj.put("exposureAdjustment", exposureAdjustment.toDouble())
        obj.put("temperatureAdjustment", temperatureAdjustment.toDouble())
        obj.put("tintAdjustment", tintAdjustment.toDouble())
        obj.put("highlightAdjustment", highlightAdjustment.toDouble())
        obj.put("shadowAdjustment", shadowAdjustment.toDouble())
        obj.put("contrastAdjustment", contrastAdjustment.toDouble())
        obj.put("vibranceAdjustment", vibranceAdjustment.toDouble())
        obj.put("saturationAdjustment", saturationAdjustment.toDouble())
        obj.put("greenAdjustment", greenAdjustment.toDouble())
        obj.put("blueAdjustment", blueAdjustment.toDouble())
        obj.put("sharpeningAmount", sharpeningAmount.toDouble())
        obj.put("noiseReductionAmount", noiseReductionAmount.toDouble())
        obj.put("skinProtectionEnabled", skinProtectionEnabled)
        obj.put("recommendationSummary", recommendationSummary)
        return obj.toString()
    }

    companion object {
        fun naturalProDefault(): EnhancementParameters = EnhancementParameters()

        fun goldenHourPreset(): EnhancementParameters = EnhancementParameters(
            sceneType = SceneType.SUNSET,
            lightingType = LightingType.GOLDEN_HOUR,
            exposureAdjustment = 0.05f,
            temperatureAdjustment = 0.09f,
            tintAdjustment = 0.02f,
            highlightAdjustment = -0.30f,
            shadowAdjustment = 0.22f,
            contrastAdjustment = 0.09f,
            vibranceAdjustment = 0.14f,
            saturationAdjustment = 0.04f,
            greenAdjustment = 0.10f,
            blueAdjustment = 0.06f,
            sharpeningAmount = 0.11f,
            noiseReductionAmount = 0.07f,
            skinProtectionEnabled = true,
            recommendationSummary = "Warm golden-hour highlight roll-off with protected skin luminance and rich microcontrast."
        )

        fun deepFoliageLandscapePreset(): EnhancementParameters = EnhancementParameters(
            sceneType = SceneType.LANDSCAPE,
            lightingType = LightingType.DAYLIGHT_CLEAR,
            exposureAdjustment = 0.03f,
            temperatureAdjustment = 0.02f,
            tintAdjustment = -0.01f,
            highlightAdjustment = -0.28f,
            shadowAdjustment = 0.20f,
            contrastAdjustment = 0.11f,
            vibranceAdjustment = 0.15f,
            saturationAdjustment = 0.05f,
            greenAdjustment = 0.22f,
            blueAdjustment = 0.16f,
            sharpeningAmount = 0.16f,
            noiseReductionAmount = 0.06f,
            skinProtectionEnabled = true,
            recommendationSummary = "Deep emerald foliage enhancement and crisp azure skies without artificial HDR halos."
        )

        fun portraitSkinSafePreset(): EnhancementParameters = EnhancementParameters(
            sceneType = SceneType.OUTDOOR_PORTRAIT,
            lightingType = LightingType.GOLDEN_HOUR,
            exposureAdjustment = 0.06f,
            temperatureAdjustment = 0.04f,
            tintAdjustment = 0.01f,
            highlightAdjustment = -0.22f,
            shadowAdjustment = 0.19f,
            contrastAdjustment = 0.06f,
            vibranceAdjustment = 0.08f,
            saturationAdjustment = 0.01f,
            greenAdjustment = 0.12f,
            blueAdjustment = 0.08f,
            sharpeningAmount = 0.09f,
            noiseReductionAmount = 0.10f,
            skinProtectionEnabled = true,
            recommendationSummary = "Dedicated facial skin protection preventing orange casts and oversharpening while lifting background depth."
        )

        fun lowLightNightPreset(): EnhancementParameters = EnhancementParameters(
            sceneType = SceneType.NIGHT_PHOTOGRAPHY,
            lightingType = LightingType.LOW_LIGHT,
            exposureAdjustment = 0.14f,
            temperatureAdjustment = -0.02f,
            tintAdjustment = 0.00f,
            highlightAdjustment = -0.32f,
            shadowAdjustment = 0.28f,
            contrastAdjustment = 0.07f,
            vibranceAdjustment = 0.09f,
            saturationAdjustment = 0.02f,
            greenAdjustment = 0.06f,
            blueAdjustment = 0.10f,
            sharpeningAmount = 0.10f,
            noiseReductionAmount = 0.22f,
            skinProtectionEnabled = true,
            recommendationSummary = "Low-light shadow recovery with controlled luminance chroma noise reduction and lantern highlight protection."
        )

        fun fromJsonString(jsonStr: String): EnhancementParameters {
            return try {
                val obj = JSONObject(jsonStr)
                val raw = EnhancementParameters(
                    sceneType = SceneType.fromString(obj.optString("sceneType", "GENERAL")),
                    lightingType = LightingType.fromString(obj.optString("lightingType", "NEUTRAL")),
                    exposureAdjustment = obj.optDouble("exposureAdjustment", 0.04).toFloat(),
                    temperatureAdjustment = obj.optDouble("temperatureAdjustment", 0.03).toFloat(),
                    tintAdjustment = obj.optDouble("tintAdjustment", 0.0).toFloat(),
                    highlightAdjustment = obj.optDouble("highlightAdjustment", -0.25).toFloat(),
                    shadowAdjustment = obj.optDouble("shadowAdjustment", 0.18).toFloat(),
                    contrastAdjustment = obj.optDouble("contrastAdjustment", 0.08).toFloat(),
                    vibranceAdjustment = obj.optDouble("vibranceAdjustment", 0.10).toFloat(),
                    saturationAdjustment = obj.optDouble("saturationAdjustment", 0.03).toFloat(),
                    greenAdjustment = obj.optDouble("greenAdjustment", 0.12).toFloat(),
                    blueAdjustment = obj.optDouble("blueAdjustment", 0.08).toFloat(),
                    sharpeningAmount = obj.optDouble("sharpeningAmount", 0.12).toFloat(),
                    noiseReductionAmount = obj.optDouble("noiseReductionAmount", 0.08).toFloat(),
                    skinProtectionEnabled = obj.optBoolean("skinProtectionEnabled", true),
                    recommendationSummary = obj.optString(
                        "recommendationSummary",
                        "Natural Pro adaptive calibration."
                    )
                )
                EnhancementParametersValidator.validateAndClamp(raw)
            } catch (e: Exception) {
                naturalProDefault()
            }
        }
    }
}

/**
 * Strictly validates and clamps AI or user-provided EnhancementParameters against safe physical bounds
 * to guarantee non-destructive rendering free of clipping, halos, or extreme color shifts.
 */
object EnhancementParametersValidator {
    const val MIN_EXPOSURE = -0.60f
    const val MAX_EXPOSURE = 0.60f
    const val MIN_TEMP = -0.40f
    const val MAX_TEMP = 0.40f
    const val MIN_TINT = -0.35f
    const val MAX_TINT = 0.35f
    const val MIN_HIGHLIGHT = -0.60f
    const val MAX_HIGHLIGHT = 0.25f
    const val MIN_SHADOW = -0.25f
    const val MAX_SHADOW = 0.60f
    const val MIN_CONTRAST = -0.30f
    const val MAX_CONTRAST = 0.35f
    const val MIN_VIBRANCE = -0.35f
    const val MAX_VIBRANCE = 0.40f
    const val MIN_SATURATION = -0.30f
    const val MAX_SATURATION = 0.30f
    const val MIN_GREEN = -0.25f
    const val MAX_GREEN = 0.40f
    const val MIN_BLUE = -0.25f
    const val MAX_BLUE = 0.40f
    const val MIN_SHARPENING = 0.00f
    const val MAX_SHARPENING = 0.45f
    const val MIN_NOISE_REDUCTION = 0.00f
    const val MAX_NOISE_REDUCTION = 0.45f

    fun validateAndClamp(params: EnhancementParameters): EnhancementParameters {
        fun Float.safeClamp(min: Float, max: Float, fallback: Float): Float {
            if (this.isNaN() || this.isInfinite()) return fallback
            return this.coerceIn(min, max)
        }

        return params.copy(
            exposureAdjustment = params.exposureAdjustment.safeClamp(MIN_EXPOSURE, MAX_EXPOSURE, 0.04f),
            temperatureAdjustment = params.temperatureAdjustment.safeClamp(MIN_TEMP, MAX_TEMP, 0.03f),
            tintAdjustment = params.tintAdjustment.safeClamp(MIN_TINT, MAX_TINT, 0.0f),
            highlightAdjustment = params.highlightAdjustment.safeClamp(MIN_HIGHLIGHT, MAX_HIGHLIGHT, -0.25f),
            shadowAdjustment = params.shadowAdjustment.safeClamp(MIN_SHADOW, MAX_SHADOW, 0.18f),
            contrastAdjustment = params.contrastAdjustment.safeClamp(MIN_CONTRAST, MAX_CONTRAST, 0.08f),
            vibranceAdjustment = params.vibranceAdjustment.safeClamp(MIN_VIBRANCE, MAX_VIBRANCE, 0.10f),
            saturationAdjustment = params.saturationAdjustment.safeClamp(MIN_SATURATION, MAX_SATURATION, 0.03f),
            greenAdjustment = params.greenAdjustment.safeClamp(MIN_GREEN, MAX_GREEN, 0.12f),
            blueAdjustment = params.blueAdjustment.safeClamp(MIN_BLUE, MAX_BLUE, 0.08f),
            sharpeningAmount = params.sharpeningAmount.safeClamp(MIN_SHARPENING, MAX_SHARPENING, 0.12f),
            noiseReductionAmount = params.noiseReductionAmount.safeClamp(MIN_NOISE_REDUCTION, MAX_NOISE_REDUCTION, 0.08f),
            recommendationSummary = params.recommendationSummary.take(400).ifBlank {
                "Validated Natural Pro scene calibration."
            }
        )
    }

    /**
     * Parses and validates a raw JSON response from Gemini AI.
     * Rejects malformed or missing required structures by returning a Result.
     */
    fun parseAndValidateAiJson(jsonString: String): Result<EnhancementParameters> {
        return try {
            if (jsonString.isBlank()) {
                return Result.failure(IllegalArgumentException("Empty AI JSON response"))
            }
            val obj = JSONObject(jsonString)
            if (!obj.has("sceneType") || !obj.has("lightingType")) {
                return Result.failure(IllegalArgumentException("Missing required sceneType or lightingType fields"))
            }
            val raw = EnhancementParameters.fromJsonString(jsonString)
            Result.success(validateAndClamp(raw))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
