# Hybrid AI & Gemini Integration — LUMORA AI CAMERA

## 1. Offline-First On-Device Analysis (`LocalSceneAnalyzer`)
- Works 100% without internet access.
- Computes luminance histograms, dynamic range spread, foliage green ratios, sky blue ratios, and warm golden ratios.
- Runs Android's on-device `FaceDetector` to extract normalized facial bounding boxes (`classNormalizedFaceRegion`) for skin protection.

## 2. Cloud Gemini Scene Intelligence (`GeminiSceneService`)
- Uses **Firebase AI Logic** (`Firebase.ai`) and **Firebase App Check** (`configureAppCheck(this, intent)` in `MainActivity.onCreate()`).
- Enforces explicit user cloud consent (`aiSettings.cloudAnalysisEnabled`) before transmitting any image data.
- Configures `responseMimeType = "application/json"` and `responseSchema = Schema.obj(...)` to receive structured `EnhancementParameters`.
- Validates and clamps every field via `EnhancementParametersValidator.validateAndClamp(...)` against strict physical bounds before passing parameters to the deterministic `ImageEnhancementEngine`.
- Uses `gemini-4-hydrogen` (`ThinkingLevel.LOW`) paired with automatic split-timeout failover (`25s` primary / `35s` fallback) to `gemini-3.5-flash-lite` (`ThinkingLevel.MINIMAL`).

## 3. High-Thinking Photographic Critique
- Uses `ThinkingLevel.HIGH` (without `maxOutputTokens`) to stream deep optical and compositional critiques of user photographs.

## 4. Separated Creative AI Lab
- Housed in a dedicated **Creative AI Lab** tab inside AI Studio so generative outputs never mix with or replace Natural Pro photographs.
- Supports `gemini-nano-banana-2.1` (Fast) and `gemini-3-pro-image` (Studio Pro) with selectable sizes (`1K`, `2K`, `4K`) and aspect ratios (`1:1`, `2:3`, `3:2`, `3:4`, `4:3`, `9:16`, `16:9`, `21:9`).
