# Database Schema & Storage — LUMORA AI CAMERA

Lumora uses **Room** (`LumoraDatabase`, version 2 with `MIGRATION_1_2`) to store URIs, metadata, edit history, and user preferences without storing binary image blobs in SQLite.

## Entities

1. **`PhotoEntity` (`tableName = "photos"`)**
   - `id`, `title`, `originalUri`, `enhancedUri`, `thumbnailUri`, `createdAt`, `width`, `height`, `fileSize`, `mimeType`, `isFavourite`, `sceneType`, `appliedIntensity`, `isoInfo`, `shutterInfo`, `apertureInfo`, `isSample`.
2. **`EditHistoryEntity` (`tableName = "edit_history"`)**
   - `id`, `photoId`, `profileName`, `enhancementParameters` (JSON), `intensity`, `createdAt`.
3. **`CameraSettingsEntity` (`tableName = "camera_settings"`)**
   - `id`, `resolution`, `aspectRatio`, `flashMode`, `zoom`, `gridEnabled`, `rawEnabled`, `hdrPreference`, `timerSeconds`, `shutterSoundEnabled`, `jpegQuality`.
4. **`AISettingsEntity` (`tableName = "ai_settings"`)**
   - `id`, `localAnalysisEnabled`, `cloudAnalysisEnabled`, `autoEnhancementEnabled`, `enhancementIntensity`, `onboardingCompleted`.
