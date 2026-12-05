# Build & Release Guide — LUMORA AI CAMERA

## 1. Building Debug & Release APKs
- **Debug Build**:
  ```bash
  gradle assembleDebug
  ```
- **Unit & Robolectric Test Verification**:
  ```bash
  gradle :app:testDebugUnitTest
  ```

## 2. Signing & App Check Configuration
- `app/build.gradle.kts` preserves the AI Studio `debugConfig` and `release` signing configurations.
- `MainActivity.onCreate()` calls `configureAppCheck(this, intent)` before `setContent` so `FIREBASE_APPCHECK_DEBUG_TOKEN` is persisted synchronously via `.commit()` in debug/emulator environments and `recaptcha_site_key` is used in release builds.
