# Architecture Overview — LUMORA AI CAMERA

Lumora AI Camera follows **Clean Architecture** combined with reactive **MVVM** (`ViewModel` + Kotlin `StateFlow`).

## Module & Package Separation

- **`com.example.core.camera`**:
  - `CameraCapabilitiesRepository`: Queries `CameraManager` and `CameraCharacteristics` for sensor resolutions, hardware support level (`LEVEL_3`, `FULL`, `LIMITED`), RAW (`REQUEST_AVAILABLE_CAPABILITIES_RAW`), Ultra HDR (`ImageFormat.JPEG_R`), flash availability, zoom bounds, and AE compensation ranges.
  - `CameraXCaptureManager`: Manages `Preview`, `ImageCapture` (`CAPTURE_MODE_MAXIMIZE_QUALITY` with `ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY`), tap-to-focus (`FocusMeteringAction`), EV compensation, and lens switching.
- **`com.example.core.processing`**:
  - `LumoraImageDecoder`: Decodes high-resolution bitmaps while normalizing EXIF orientation and extracting source color space and exposure metadata.
  - `WhiteBalanceProcessor`, `ExposureProcessor`, `ToneMappingProcessor`, `ColorGradingProcessor`, `SkinProtectionProcessor`, `SpatialDetailProcessor`.
  - `ImageEnhancementEngine`: Orchestrates the 17-stage tiled enhancement pipeline with intensity scaling (`0..100`).
- **`com.example.core.ai`**:
  - `LocalSceneAnalyzer`: 100% offline histogram, chromaticity, and on-device `FaceDetector` skin-region analyzer.
  - `GeminiSceneService`: Protected Firebase AI Logic integration with structured JSON `Schema.obj(...)` output, `EnhancementParametersValidator` bounds clamping, high-thinking optical critique (`ThinkingLevel.HIGH`), and the separated Creative AI Lab.
- **`com.example.core.storage` & `com.example.data`**:
  - `ImageStorageExporter`: Dual-file non-destructive file writer (`lumora_originals` + `lumora_enhanced`) and public `MediaStore` exporter with EXIF preservation.
  - `LumoraDatabase` & `LumoraRepository`: Reactive Room SQLite persistence and single source of truth.
- **`com.example.feature.*`**:
  - `onboarding`, `camera`, `editor`, `gallery`, `studio`, `settings` Jetpack Compose screens.
